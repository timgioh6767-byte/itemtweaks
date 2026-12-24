package dev.itemtweaks.client;

import dev.itemtweaks.config.Config;
import dev.itemtweaks.config.Config.SortPreset;
import dev.itemtweaks.config.LayoutStore;
import dev.itemtweaks.config.LayoutStore.LayoutSlot;
import dev.itemtweaks.config.LayoutStore.Snapshot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Sortiert das Spieler-Inventar nach einem Preset, ausschließlich über normale Inventar-Klicks
 * (genau das, was ein Spieler mit der Maus tut). Dadurch gilt:
 *  - Die Items werden nie erzeugt oder gelöscht, nur verschoben/zusammengeführt (keine Duplikate, kein Verlust).
 *  - Funktioniert auf Servern ohne Mod und bleibt mit dem Server synchron.
 *  - Jeder Schritt (Zusammenführen bzw. Tauschen) läuft komplett innerhalb eines Ticks ab,
 *    der Cursor ist also zwischen den Ticks immer leer.
 * Die Arbeit wird auf mehrere Ticks verteilt (wenige Schritte pro Tick), um den Server nicht zu fluten.
 */
public final class InventorySorter {
	public enum Category {
		WEAPONS("$waffen", "Waffen"), TOOLS("$werkzeuge", "Werkzeuge"), ARMOR("$ruestung", "Rüstung"),
		FOOD("$essen", "Essen"), BLOCKS("$bloecke", "Blöcke"), OTHER("$sonstiges", "Sonstiges");

		public final String key;
		public final String label;
		Category(String key, String label) { this.key = key; this.label = label; }

		public static Category byKey(String key) {
			for (Category c : values()) if (c.key.equals(key)) return c;
			return null;
		}
	}

	private static final int STEPS_PER_TICK = 4;
	private static final int MAX_STEPS = 600;
	private static final Map<String, TagKey<Item>> TAGS = new HashMap<>();

	private static Task task;
	private static String message = "";
	private static long messageUntil = 0;

	private InventorySorter() {}

	private record Key(int rule, int cat, String id) {}

	/** Ein Slot des gespeicherten Layouts: dort soll ein Item passend zur Vorlage liegen. */
	private record Target(int menuIdx, ItemStack template) {}

	private static final class Task {
		AbstractContainerMenu menu;
		SortPreset preset;                         // null im Layout-Modus
		boolean layout;                            // true = nach gespeichertem Layout sortieren
		List<Integer> region = new ArrayList<>(); // Menü-Slot-Indizes (Preset: in Zielreihenfolge)
		List<Target> targets = new ArrayList<>();
		int unreadable;                            // Snapshot-Einträge, deren Item nicht (mehr) existiert
		int steps;
	}

	// ------------------------------------------------------------------ Status (für Toast)
	public static void say(String s) {
		message = s;
		messageUntil = Theme.ms() + 2600;
	}

	/** Aktuelle Statusmeldung oder null, wenn keine (mehr) angezeigt werden soll. */
	public static String status() {
		return Theme.ms() < messageUntil ? message : null;
	}

	public static boolean running() { return task != null; }

	// ------------------------------------------------------------------ Start
	public static void start() {
		Minecraft mc = Minecraft.getInstance();
		Config c = Config.get();
		LocalPlayer p = mc.player;
		if (p == null || mc.gameMode == null) return;
		if (!c.modEnabled) { say("Mod ist ausgeschaltet"); return; }
		if (task != null) return;

		AbstractContainerMenu menu = p.inventoryMenu;
		if (p.containerMenu != menu) { say("Erst alle Fenster schließen"); return; }
		if (!menu.getCarried().isEmpty()) { say("Cursor muss leer sein"); return; }

		Task t = new Task();
		t.menu = menu;
		t.preset = c.currentSortPreset();
		t.region = region(menu, p.getInventory(), t.preset.includeHotbar);
		if (t.region.size() < 2) { say("Nichts zu sortieren"); return; }
		task = t;
	}

	/** Slots des Sortierbereichs: Hauptinventar (9-35), optional danach Hotbar (0-8). Rüstung/Offhand bleiben unberührt. */
	private static List<Integer> region(AbstractContainerMenu menu, Inventory inv, boolean includeHotbar) {
		List<Integer> out = new ArrayList<>();
		for (int cs = 9; cs <= 35; cs++) addSlot(out, menu, inv, cs);
		if (includeHotbar) for (int cs = 0; cs <= 8; cs++) addSlot(out, menu, inv, cs);
		return out;
	}

	private static void addSlot(List<Integer> out, AbstractContainerMenu menu, Inventory inv, int containerSlot) {
		for (int i = 0; i < menu.slots.size(); i++) {
			Slot s = menu.slots.get(i);
			if (s.container == inv && s.getContainerSlot() == containerSlot) { out.add(i); return; }
		}
	}

	/** Sortiert nach dem gespeicherten Layout. Fehlende Items sind kein Fehler: ihre Slots bleiben einfach unbelegt. */
	public static void startLayout() {
		Minecraft mc = Minecraft.getInstance();
		Config c = Config.get();
		LocalPlayer p = mc.player;
		if (p == null || mc.gameMode == null) return;
		if (!c.modEnabled) { say("Mod ist ausgeschaltet"); return; }
		if (task != null) return;

		Snapshot snap = LayoutStore.get(LayoutManager.profileKey());
		if (snap == null || snap.slots.isEmpty()) { say("Kein Layout gespeichert"); return; }

		AbstractContainerMenu menu = p.inventoryMenu;
		if (p.containerMenu != menu) { say("Erst alle Fenster schließen"); return; }
		if (!menu.getCarried().isEmpty()) { say("Cursor muss leer sein"); return; }

		Task t = new Task();
		t.menu = menu;
		t.layout = true;
		Inventory inv = p.getInventory();
		for (int cs = 9; cs <= 35; cs++) addSlot(t.region, menu, inv, cs);
		if (snap.includeHotbar) for (int cs = 0; cs <= 8; cs++) addSlot(t.region, menu, inv, cs);
		if (snap.includeOffhand) addSlot(t.region, menu, inv, LayoutManager.OFFHAND_SLOT);

		for (LayoutSlot ls : snap.slots) {
			List<Integer> one = new ArrayList<>();
			addSlot(one, menu, inv, ls.slot);
			if (one.isEmpty() || !t.region.contains(one.get(0))) continue;   // Slot existiert nicht / nicht im Layout-Bereich
			ItemStack tpl = LayoutCodec.decode(ls.data, ls.item);
			if (tpl == null) { t.unreadable++; continue; }                    // unbekanntes Item -> überspringen
			t.targets.add(new Target(one.get(0), tpl));
		}
		if (t.targets.isEmpty()) { say("Layout enthält keine bekannten Items"); return; }
		task = t;
	}

	// ------------------------------------------------------------------ Tick
	public static void tick() {
		Task t = task;
		if (t == null) return;
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.gameMode == null || p.containerMenu != t.menu || !t.menu.getCarried().isEmpty()) {
			task = null;
			say("Sortierung abgebrochen");
			return;
		}
		for (int i = 0; i < STEPS_PER_TICK; i++) {
			if (t.steps++ > MAX_STEPS) { task = null; say("Sortierung abgebrochen"); return; }
			if (t.layout) {
				if (layoutStep(mc, t)) continue;
				task = null;
				int missing = 0;
				for (Target tg : t.targets) if (!matches(stack(t, tg.menuIdx()), tg.template())) missing++;
				missing += t.unreadable;
				say(missing == 0 ? "Layout angewendet" : "Layout angewendet (" + missing + " Items fehlen)");
				return;
			}
			if (t.preset.mergeStacks && mergeStep(mc, t)) continue;
			if (sortStep(mc, t)) continue;
			task = null;
			say("Sortiert: " + t.preset.name);
			return;
		}
	}

	private static ItemStack stack(Task t, int idx) { return t.menu.getSlot(idx).getItem(); }

	private static void click(Minecraft mc, Task t, int slotIdx) {
		mc.gameMode.handleContainerInput(t.menu.containerId, slotIdx, 0, ContainerInput.PICKUP, mc.player);
	}

	// ------------------------------------------------------------------ Layout: Items auf ihre gespeicherten Slots tauschen
	private static boolean matches(ItemStack have, ItemStack template) {
		return !have.isEmpty() && ItemStack.isSameItemSameComponents(have, template);
	}

	/**
	 * Führt höchstens einen Tausch aus. Für jeden Zielslot, der noch nicht passt, wird ein passendes Item aus einem
	 * Slot geholt, der selbst noch nicht richtig belegt ist (so wird nie ein bereits korrekter Slot "geplündert").
	 * Jeder Tausch macht mindestens einen weiteren Slot korrekt und keinen falsch, daher terminiert das Verfahren.
	 * Es wird nur getauscht (Klicks), also nichts dupliziert oder gelöscht; fehlende Items werden übersprungen.
	 */
	private static boolean layoutStep(Minecraft mc, Task t) {
		for (Target tg : t.targets) {
			ItemStack cur = stack(t, tg.menuIdx());
			if (matches(cur, tg.template())) continue;
			for (int s : t.region) {
				if (s == tg.menuIdx()) continue;
				ItemStack src = stack(t, s);
				if (!matches(src, tg.template())) continue;
				if (isSatisfied(t, s)) continue;
				swap(mc, t, tg.menuIdx(), s, cur.isEmpty());
				return true;
			}
		}
		return false;
	}

	/** Liegt in Slot s bereits das Item, das das Layout dort haben möchte? */
	private static boolean isSatisfied(Task t, int slotIdx) {
		for (Target tg : t.targets) {
			if (tg.menuIdx() == slotIdx) return matches(stack(t, slotIdx), tg.template());
		}
		return false;
	}

	// ------------------------------------------------------------------ Schritt 1: Zusammenführen
	/** Führt zwei Stacks gleicher Sorte zusammen (Aufnehmen, auf den früheren Stack legen, Rest zurücklegen). */
	private static boolean mergeStep(Minecraft mc, Task t) {
		List<Integer> r = t.region;
		for (int i = 0; i < r.size(); i++) {
			ItemStack a = stack(t, r.get(i));
			if (a.isEmpty() || !a.isStackable() || a.getCount() >= a.getMaxStackSize()) continue;
			for (int j = i + 1; j < r.size(); j++) {
				ItemStack b = stack(t, r.get(j));
				if (b.isEmpty() || !ItemStack.isSameItemSameComponents(a, b)) continue;
				click(mc, t, r.get(j));                       // b aufnehmen
				click(mc, t, r.get(i));                       // auf a ablegen (füllt bis zum Maximum)
				if (!t.menu.getCarried().isEmpty()) click(mc, t, r.get(j)); // Rest zurück auf den leeren Slot j
				return true;
			}
		}
		return false;
	}

	// ------------------------------------------------------------------ Schritt 2: Sortieren (Auswahl-Sortierung mit Tauschen)
	/** Führt genau einen Tausch aus; false, wenn bereits alles sortiert ist. Liest immer den echten Zustand. */
	private static boolean sortStep(Minecraft mc, Task t) {
		List<Integer> r = t.region;
		int n = r.size();
		Key[] keys = new Key[n];
		for (int i = 0; i < n; i++) keys[i] = keyFor(stack(t, r.get(i)), t.preset);

		for (int p = 0; p < n; p++) {
			int best = p;
			for (int q = p + 1; q < n; q++) if (less(keys[q], keys[best])) best = q;
			if (best != p) {
				swap(mc, t, r.get(p), r.get(best), keys[p] == null);
				return true;
			}
		}
		return false;
	}

	/** Tauscht zwei Slots über Klicks. Zielslot leer: 2 Klicks, sonst 3 Klicks (Aufnehmen, Tauschen, Ablegen). */
	private static void swap(Minecraft mc, Task t, int slotP, int slotQ, boolean pEmpty) {
		click(mc, t, slotQ);   // Q aufnehmen
		click(mc, t, slotP);   // auf P ablegen (tauscht, falls P belegt)
		if (!pEmpty) click(mc, t, slotQ); // das vorherige P-Item auf Q ablegen
	}

	/** Leere Slots zählen als "größter" Wert (landen ganz hinten); gleiche Schlüssel werden nie getauscht. */
	private static boolean less(Key a, Key b) {
		if (a == null) return false;
		if (b == null) return true;
		return KEY_ORDER.compare(a, b) < 0;
	}

	private static final Comparator<Key> KEY_ORDER =
			Comparator.comparingInt(Key::rule).thenComparingInt(Key::cat).thenComparing(Key::id);

	// ------------------------------------------------------------------ Schlüssel / Kategorien
	private static Key keyFor(ItemStack stack, SortPreset preset) {
		if (stack.isEmpty()) return null;
		String id = DropBlocker.idOf(stack);
		Category cat = categoryOf(stack, id);
		int rule = Integer.MAX_VALUE;
		List<String> order = preset.order;
		for (int k = 0; k < order.size(); k++) {
			if (matches(stack, id, cat, order.get(k))) { rule = k; break; }
		}
		return new Key(rule, cat.ordinal(), id);
	}

	private static boolean matches(ItemStack stack, String id, Category cat, String entry) {
		if (entry.startsWith("#")) return isTag(stack, entry.substring(1));
		if (entry.startsWith("$")) return cat.key.equals(entry);
		return entry.equals(id);
	}

	public static Category categoryOf(ItemStack s, String id) {
		if (isTag(s, "minecraft:swords") || idIn(id, "minecraft:bow", "minecraft:crossbow", "minecraft:trident", "minecraft:mace"))
			return Category.WEAPONS;
		if (isTag(s, "minecraft:pickaxes") || isTag(s, "minecraft:axes") || isTag(s, "minecraft:shovels") || isTag(s, "minecraft:hoes")
				|| idIn(id, "minecraft:shears", "minecraft:fishing_rod", "minecraft:flint_and_steel", "minecraft:brush"))
			return Category.TOOLS;
		if (isTag(s, "minecraft:head_armor") || isTag(s, "minecraft:chest_armor") || isTag(s, "minecraft:leg_armor")
				|| isTag(s, "minecraft:foot_armor") || idIn(id, "minecraft:shield", "minecraft:elytra"))
			return Category.ARMOR;
		if (s.has(DataComponents.FOOD)) return Category.FOOD;
		if (s.getItem() instanceof BlockItem) return Category.BLOCKS;
		return Category.OTHER;
	}

	private static boolean idIn(String id, String... ids) {
		for (String s : ids) if (s.equals(id)) return true;
		return false;
	}

	private static boolean isTag(ItemStack stack, String tagId) {
		TagKey<Item> tag = TAGS.computeIfAbsent(tagId, k -> {
			Identifier ident = Identifier.tryParse(k);
			return ident == null ? null : TagKey.create(Registries.ITEM, ident);
		});
		return tag != null && stack.is(tag);
	}
}
