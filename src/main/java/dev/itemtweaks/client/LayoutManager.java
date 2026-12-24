package dev.itemtweaks.client;

import dev.itemtweaks.config.Config;
import dev.itemtweaks.config.LayoutStore;
import dev.itemtweaks.config.LayoutStore.LayoutSlot;
import dev.itemtweaks.config.LayoutStore.Snapshot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Speichern, Beschreiben und Löschen des Inventar-Layouts (Snapshot) des aktuellen Spielers. */
public final class LayoutManager {
	public static final int OFFHAND_SLOT = 40;
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.systemDefault());

	private LayoutManager() {}

	/** Schlüssel für die Persistenz: UUID des Spielers (stabil pro Account). */
	public static String profileKey() {
		LocalPlayer p = Minecraft.getInstance().player;
		return p != null ? p.getUUID().toString() : "local";
	}

	/** Speichert das aktuelle Inventar als Layout. Gibt die Statusmeldung zurück. */
	public static String capture() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null) return "Kein Spieler im Spiel";
		Config c = Config.get();
		Inventory inv = p.getInventory();

		Snapshot snap = new Snapshot();
		snap.savedAt = System.currentTimeMillis();
		snap.includeHotbar = c.layoutIncludeHotbar;
		snap.includeOffhand = c.layoutIncludeOffhand;

		for (int cs = 9; cs <= 35; cs++) addSlot(snap, cs, inv.getItem(cs));
		if (snap.includeHotbar) for (int cs = 0; cs <= 8; cs++) addSlot(snap, cs, inv.getItem(cs));
		if (snap.includeOffhand) addSlot(snap, OFFHAND_SLOT, p.getOffhandItem());

		if (snap.slots.isEmpty()) return "Inventar ist leer - nichts gespeichert";
		LayoutStore.put(profileKey(), snap);
		LayoutStore.save();
		return "Layout gespeichert (" + snap.slots.size() + " Slots)";
	}

	private static void addSlot(Snapshot snap, int containerSlot, ItemStack s) {
		if (s == null || s.isEmpty()) return;
		LayoutSlot e = new LayoutSlot();
		e.slot = containerSlot;
		e.item = DropBlocker.idOf(s);
		e.count = s.getCount();
		e.data = LayoutCodec.encode(s);
		snap.slots.add(e);
	}

	public static boolean exists() {
		Snapshot s = LayoutStore.get(profileKey());
		return s != null && !s.slots.isEmpty();
	}

	/** Kurzbeschreibung für die Oberfläche, z. B. "Layout gespeichert (27 Slots) - 20.12.2026 14:05". */
	public static String describe() {
		Snapshot s = LayoutStore.get(profileKey());
		if (s == null || s.slots.isEmpty()) return "Kein Layout gespeichert";
		return "Layout gespeichert (" + s.slots.size() + " Slots) - " + TIME.format(Instant.ofEpochMilli(s.savedAt));
	}

	public static String clear() {
		if (!exists()) return "Kein Layout vorhanden";
		LayoutStore.remove(profileKey());
		LayoutStore.save();
		return "Layout gelöscht";
	}
}
