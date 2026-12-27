package dev.itemtweaks.client;

import dev.itemtweaks.client.InventorySorter.Category;
import dev.itemtweaks.config.Config;
import dev.itemtweaks.config.Config.HighlightEntry;
import dev.itemtweaks.config.Config.ItemOverride;
import dev.itemtweaks.config.Config.SortPreset;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * Einstellungsseite für genau eine Funktion. Jede Seite hat denselben Aufbau:
 * Kopfzeile (Zurück, Titel) / Karten mit klaren Titeln / Fußzeile (Zurücksetzen, Status, Fertig).
 * Tooltips erklären die wichtigsten Controls, Schalter tragen eine Aktiv-Markierung.
 * ESC bzw. "Zurück"/"Fertig" öffnet die übergeordnete Seite.
 */
public class SettingsScreen extends Screen {
	private static final int ROW = 24;
	private static final int[][] PALETTE_ACCENT = {
			{79, 195, 247}, {102, 187, 106}, {255, 112, 67}, {171, 71, 188}, {255, 213, 79}, {236, 64, 122}, {255, 255, 255}
	};
	private static final int[][] PALETTE_HL = {
			{255, 215, 0}, {255, 85, 85}, {255, 170, 0}, {85, 255, 85}, {85, 255, 255},
			{85, 120, 255}, {170, 85, 255}, {255, 85, 200}, {255, 255, 255}, {0, 0, 0}
	};
	private static final String[] HUD_LABELS = {"Aus", "Oben links", "Oben rechts", "Unten links", "Unten rechts"};
	private static final int LIST_PER_PAGE = 4;  // Blocker, Angepinnt, Filter, Einzelne Größen
	private static final int HL_PER_PAGE = 2;    // Highlighter
	private static final int RULE_PER_PAGE = 2;  // Preset-Reihenfolge
	private static final Function<Float, String> SCALE = v -> String.format(Locale.ROOT, "x%.2f", v);
	private static final Function<Float, String> PERCENT = v -> Math.round(v * 100f) + " %";
	private static final Function<Float, String> INT = v -> String.valueOf(Math.round(v));

	private final Screen parent;
	private final Page page;

	private int listPage = 0;
	private int selectedHl = -1;
	private int catIdx = 0;
	private boolean showRgb = false;
	private String status = "";
	private String lastStatus = "";
	private long statusAt = 0;
	private long resetArmedAt = 0;
	private long delArmedAt = 0;
	private long layoutDelArmedAt = 0;
	private String itemFieldText = "";
	private String hlFieldText = "";
	private String ruleFieldText = "";
	private Button resetBtn;
	private IntSupplier swatchCurrent = () -> 0;
	private final List<int[]> swatchRects = new ArrayList<>();   // x, y, size, rgb
	private final List<Object[]> tips = new ArrayList<>();         // x, y, w, h, text
	private final List<Object[]> toggles = new ArrayList<>();      // x, y, Supplier<Boolean> (Aktiv-Markierung)
	private final Map<String, ItemStack> iconCache = new HashMap<>();

	private int px, py, pw, ph, cx, cw, colW, y0;

	public SettingsScreen(Screen parent, Page page) {
		super(Component.literal("Item Tweaks - " + page.flatTitle()));
		this.parent = parent;
		this.page = page;
	}

	@Override
	public boolean isPauseScreen() { return false; }

	/** ESC, "Zurück" und "Fertig": speichern und zur übergeordneten Seite zurück. */
	@Override
	public void onClose() {
		Config.save();
		if (parent != null) ScreenCompat.open(parent);
		else super.onClose();
	}

	@Override
	public void removed() {
		Config.save();
		super.removed();
	}

	@Override
	protected void init() {
		pw = Math.min(this.width - 16, 400);
		ph = Math.min(this.height - 16, 276);
		px = (this.width - pw) / 2;
		py = (this.height - ph) / 2;
		cx = px + 10;
		cw = pw - 20;
		colW = (cw - 8) / 2;
		y0 = py + 46;
		iconCache.clear();
		swatchRects.clear();
		tips.clear();
		toggles.clear();

		this.addRenderableOnly((g, mx, my, dt) -> drawPanel(g, mx, my));

		addRenderableWidget(Button.builder(Component.literal("<  Zurück"), b -> onClose())
				.bounds(cx, py + 5, 70, 20).build());

		Config c = Config.get();
		switch (page) {
			case GROUND -> buildGround(c);
			case HANDS -> buildHands(c);
			case OVERRIDES -> buildOverrides(c);
			case FILTER -> buildFilter(c);
			case BLOCKER -> buildBlocker(c);
			case HIGHLIGHT -> buildHighlight(c);
			case INVENTORY -> buildInventory(c);
			case SORT -> buildSort(c);
			case SORT_EDIT -> buildSortEdit(c);
			case INVSEE -> buildInvsee(c);
			case LOOK -> buildLook(c);
		}

		// Fußzeile: Zurücksetzen (nur diese Seite, mit Bestätigung) und Fertig
		resetBtn = Button.builder(Component.literal("Zurücksetzen"), b -> {
			long now = Theme.ms();
			if (resetArmedAt != 0 && now - resetArmedAt < 3000) {
				resetPage();
				resetArmedAt = 0;
				selectedHl = -1;
				listPage = 0;
				Config.save();
				status = "Zurückgesetzt";
				rebuildWidgets();
			} else {
				resetArmedAt = now;
				b.setMessage(Component.literal("Sicher?"));
			}
		}).bounds(cx, py + ph - 26, 100, 20).build();
		addRenderableWidget(resetBtn);
		tip(cx, py + ph - 26, 100, 20, "Setzt nur die Einstellungen dieser Seite auf die Standardwerte zurück (zweimal klicken).");
		addRenderableWidget(Button.builder(Component.literal("Fertig"), b -> onClose())
				.bounds(cx + cw - 100, py + ph - 26, 100, 20).build());

		// Aktiv-Markierung an Schaltern (liegt über den Buttons), danach Tooltips ganz oben
		this.addRenderableOnly((g, mx, my, dt) -> drawToggleMarks(g));
		this.addRenderableOnly((g, mx, my, dt) -> drawTip(g, mx, my));
	}

	/** Setzt nur die Werte dieser Seite zurück. */
	private void resetPage() {
		Config c = Config.get();
		Config d = new Config();
		switch (page) {
			case GROUND -> {
				c.groundEnabled = d.groundEnabled; c.spinSpeed = d.spinSpeed; c.bobSpeed = d.bobSpeed;
				c.tiltDegrees = d.tiltDegrees; c.droppedItemScale = d.droppedItemScale;
				c.faceMode = d.faceMode; c.faceRange = d.faceRange;
			}
			case HANDS -> { c.mainHandScale = d.mainHandScale; c.offHandScale = d.offHandScale; }
			case OVERRIDES -> c.itemOverrides.clear();
			case FILTER -> { c.groundFilter = d.groundFilter; c.groundFilterItems.clear(); }
			case BLOCKER -> { c.blockerEnabled = d.blockerEnabled; c.blockMode = d.blockMode; c.blockedItems.clear(); }
			case HIGHLIGHT -> { c.highlighterEnabled = d.highlighterEnabled; c.highlights.clear(); }
			case INVENTORY -> { c.summaryEnabled = d.summaryEnabled; c.pinnedPanelEnabled = d.pinnedPanelEnabled; c.pinnedItems.clear(); }
			case SORT -> {
				c.sortButtonEnabled = d.sortButtonEnabled;
				c.layoutIncludeHotbar = d.layoutIncludeHotbar; c.layoutIncludeOffhand = d.layoutIncludeOffhand;
				c.sortPresets = Config.defaultPresets(); c.activeSortPreset = 0;
			}
			case SORT_EDIT -> {
				SortPreset cur = c.currentSortPreset();
				SortPreset def = new SortPreset();
				cur.name = def.name; cur.includeHotbar = def.includeHotbar; cur.mergeStacks = def.mergeStacks;
				cur.order = new ArrayList<>(def.order);
			}
			case INVSEE -> {
				c.invseeEnabled = d.invseeEnabled; c.invseeRadius = d.invseeRadius; c.invseePriority = d.invseePriority;
				c.invseeLineOfSight = d.invseeLineOfSight; c.invseeIgnoreInvisible = d.invseeIgnoreInvisible;
				c.invseeHud = d.invseeHud; c.invseeShowWhenNone = d.invseeShowWhenNone; c.invseeCommand = d.invseeCommand;
			}
			case LOOK -> {
				c.accentR = d.accentR; c.accentG = d.accentG; c.accentB = d.accentB;
				c.style = d.style; c.guiOpacity = d.guiOpacity;
				c.hudEnabled = d.hudEnabled; c.hudCorner = d.hudCorner; c.hudOpacity = d.hudOpacity;
			}
		}
	}

	// ================================================================== GEDROPPTE ITEMS
	private void buildGround(Config c) {
		int lx = cx, rx = cx + colW + 8;
		// Abschnitt ANIMATION
		toggle(lx, y0, colW, "Boden-Tweaks", () -> c.groundEnabled, v -> c.groundEnabled = v,
				"Schaltet Drehen, Schweben und Liegen für Items am Boden ein oder aus.");
		slider(lx, y0 + ROW, colW, "Drehen", 0f, 4f, 0.1f, c.spinSpeed, v -> c.spinSpeed = v,
				v -> v <= 0.01f ? "steht" : String.format(Locale.ROOT, "x%.1f", v), "Dreh-Tempo. 0 = Item steht still, 1 = wie Vanilla.");
		slider(lx, y0 + ROW * 2, colW, "Schweben", 0f, 4f, 0.1f, c.bobSpeed, v -> c.bobSpeed = v,
				v -> v <= 0.01f ? "aus" : String.format(Locale.ROOT, "x%.1f", v), "Auf- und Abbewegen. 0 = schwebt nicht, 1 = wie Vanilla.");

		// Abschnitt AUSRICHTUNG
		cycle(rx, y0, colW, "Schaut mich an", Config.FaceMode.values(), () -> c.faceMode, v -> c.faceMode = v, e -> e.label,
				"Gedroppte Items drehen sich dauerhaft zu dir. Nur Yaw: seitlich. Komplett: zusätzlich nach oben/unten geneigt. Ersetzt Drehen und Liegen.");
		slider(rx, y0 + ROW, colW, "Reichweite", 0f, 64f, 4f, c.faceRange, v -> c.faceRange = v,
				v -> v <= 0.5f ? "unbegrenzt" : Math.round(v) + " Blöcke", "Nur Items innerhalb dieser Entfernung schauen dich an. 0 = unbegrenzt.");
		slider(rx, y0 + ROW * 2, colW, "Liegen", 0f, 90f, 5f, c.tiltDegrees, v -> c.tiltDegrees = v,
				v -> v <= 0.5f ? "stehend" : v >= 89.5f ? "flach" : String.format(Locale.ROOT, "%.0f Grad", v),
				"Neigung der Items. 0 = stehend wie Vanilla, 90 = flach auf dem Boden.");

		// Abschnitt GRÖSSE & FILTER
		slider(lx, y0 + 92, colW, "Größe", 0.25f, 4f, 0.05f, c.droppedItemScale, v -> c.droppedItemScale = v, SCALE,
				"Standard-Größe aller Items am Boden. Nur Optik, Hitbox und Aufheben bleiben gleich.");
		addRenderableWidget(Button.builder(Component.literal("Einzelne Größen (" + c.itemOverrides.size() + ")  >"),
				b -> ScreenCompat.open(new SettingsScreen(this, Page.OVERRIDES))).bounds(rx, y0 + 92, colW, 20).build());
		tip(rx, y0 + 92, colW, 20, "Für bestimmte Items eine eigene Größe festlegen.");
		addRenderableWidget(Button.builder(Component.literal("Filter: " + c.groundFilter.label + "  >"),
				b -> ScreenCompat.open(new SettingsScreen(this, Page.FILTER))).bounds(lx, y0 + 116, colW, 20).build());
		tip(lx, y0 + 116, colW, 20, "Bestimmte Items am Boden ausblenden bzw. nur bestimmte zeigen.");
	}

	// ================================================================== HÄNDE
	private void buildHands(Config c) {
		slider(cx, y0, cw, "Mainhand", 0.25f, 3f, 0.05f, c.mainHandScale, v -> c.mainHandScale = v, SCALE,
				"Größe des Items in deiner Haupthand (Ego-Ansicht). x1.00 = Original.");
		slider(cx, y0 + ROW, cw, "Offhand", 0.25f, 3f, 0.05f, c.offHandScale, v -> c.offHandScale = v, SCALE,
				"Größe des Items in deiner Nebenhand (Ego-Ansicht). x1.00 = Original.");
	}

	// ================================================================== EINZELNE GRÖSSEN (Unterseite)
	private void buildOverrides(Config c) {
		int lx = cx, rx = cx + colW + 8;
		addRenderableWidget(Button.builder(Component.literal("Item in Hand hinzufügen"), b -> {
			ItemStack s = handStack();
			if (s.isEmpty()) { status = "Deine Hand ist leer"; return; }
			addOverride(DropBlocker.idOf(s));
		}).bounds(lx, y0, colW, 20).build());
		idField(rx, y0, colW, id -> addOverride(id));

		List<ItemOverride> list = c.itemOverrides;
		int pages = Math.max(1, (list.size() + LIST_PER_PAGE - 1) / LIST_PER_PAGE);
		listPage = Math.min(listPage, pages - 1);
		int sx = cx + 160, sw = cw - 160 - 26;
		for (int i = 0; i < LIST_PER_PAGE; i++) {
			int idx = listPage * LIST_PER_PAGE + i;
			if (idx >= list.size()) break;
			final int fi = idx;
			ItemOverride o = list.get(idx);
			int ry = y0 + 38 + i * 22;
			slider(sx, ry, sw, "", 0.1f, 4f, 0.05f, o.scale, v -> o.scale = v, SCALE, null);
			addRenderableWidget(Button.builder(Component.literal("X"), b -> { list.remove(fi); Config.save(); rebuildWidgets(); })
					.bounds(cx + cw - 20, ry, 20, 20).build());
		}
		pageButtons(y0 + 38 + LIST_PER_PAGE * 22 + 4, pages, cx);
	}

	private void addOverride(String id) {
		Config c = Config.get();
		if (c.findOverride(id) != null) { status = "Schon vorhanden"; return; }
		ItemOverride o = new ItemOverride();
		o.id = id;
		c.itemOverrides.add(o);
		Config.save();
		listPage = (c.itemOverrides.size() - 1) / LIST_PER_PAGE;
		status = "Hinzugefügt: " + shortId(id);
		rebuildWidgets();
	}

	// ================================================================== BODEN-FILTER (Unterseite)
	private void buildFilter(Config c) {
		cycle(cx, y0, cw, "Anzeige", Config.GroundFilter.values(), () -> c.groundFilter, v -> c.groundFilter = v, e -> e.label,
				"Alle zeigen = aus. Diese ausblenden = gelistete Items werden nicht gezeichnet. Nur diese zeigen = alles außer den gelisteten wird ausgeblendet.");
		buildIdList(c.groundFilterItems, y0 + ROW);
	}

	// ================================================================== BLOCKER / INVENTAR
	private void buildBlocker(Config c) {
		int lx = cx, rx = cx + colW + 8;
		toggle(lx, y0, colW, "Drop-Blocker", () -> c.blockerEnabled, v -> c.blockerEnabled = v,
				"Verhindert, dass die Items der Liste (Taste Q, Strg+Q, Klick außerhalb des Inventars) weggeworfen werden.");
		cycle(rx, y0, colW, "Modus", Config.BlockMode.values(), () -> c.blockMode, v -> c.blockMode = v, e -> e.label,
				"Diese sperren: nur gelistete Items sind geschützt. Nur diese erlauben: alles außer den gelisteten ist geschützt.");
		buildIdList(c.blockedItems, y0 + ROW);
	}

	private void buildInventory(Config c) {
		int lx = cx, rx = cx + colW + 8;
		toggle(lx, y0, colW, "Übersicht (links)", () -> c.summaryEnabled, v -> c.summaryEnabled = v,
				"Zeigt links neben dem Inventar eine Übersicht aller Items nach Anzahl.");
		toggle(rx, y0, colW, "Angepinnt (rechts)", () -> c.pinnedPanelEnabled, v -> c.pinnedPanelEnabled = v,
				"Zeigt rechts neben dem Inventar die Items der Liste mit ihrer Gesamtmenge.");
		buildIdList(c.pinnedItems, y0 + ROW);
	}

	/** Gemeinsame Item-Liste: [Item in Hand] [ID eingeben +] und darunter die Einträge mit X. */
	private void buildIdList(List<String> list, int rowY) {
		int lx = cx, rx = cx + colW + 8;
		addRenderableWidget(Button.builder(Component.literal("Item in Hand hinzufügen"), b -> {
			ItemStack s = handStack();
			if (s.isEmpty()) { status = "Deine Hand ist leer"; return; }
			addId(list, DropBlocker.idOf(s));
		}).bounds(lx, rowY, colW, 20).build());
		idField(rx, rowY, colW, id -> addId(list, id));

		int pages = Math.max(1, (list.size() + LIST_PER_PAGE - 1) / LIST_PER_PAGE);
		listPage = Math.min(listPage, pages - 1);
		for (int i = 0; i < LIST_PER_PAGE; i++) {
			int idx = listPage * LIST_PER_PAGE + i;
			if (idx >= list.size()) break;
			final int fi = idx;
			addRenderableWidget(Button.builder(Component.literal("X"), b -> { list.remove(fi); Config.save(); rebuildWidgets(); })
					.bounds(cx + cw - 20, y0 + 62 + i * 22, 20, 20).build());
		}
		pageButtons(y0 + 62 + LIST_PER_PAGE * 22 + 4, pages, cx);
	}

	private void addId(List<String> list, String id) {
		if (!list.contains(id)) list.add(id);
		Config.save();
		status = "Hinzugefügt: " + shortId(id);
		rebuildWidgets();
	}

	private ItemStack handStack() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player == null ? ItemStack.EMPTY : mc.player.getMainHandItem();
	}

	/** Eingabefeld für eine Item-ID mit "+"-Knopf. */
	private void idField(int x, int y, int w, Consumer<String> onAdd) {
		EditBox box = new EditBox(this.font, x, y, w - 24, 20, Component.literal("Item-ID"));
		box.setMaxLength(100);
		box.setHint(Component.literal("ID, z. B. minecraft:diamond"));
		box.setValue(itemFieldText);
		box.setResponder(s -> itemFieldText = s);
		addRenderableWidget(box);
		addRenderableWidget(Button.builder(Component.literal("+"), b -> {
			Identifier id = Identifier.tryParse(itemFieldText.trim().toLowerCase(Locale.ROOT));
			if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) { status = "Unbekannte Item-ID"; return; }
			itemFieldText = "";
			onAdd.accept(id.toString());
		}).bounds(x + w - 20, y, 20, 20).build());
	}

	// ================================================================== HIGHLIGHT
	private void buildHighlight(Config c) {
		int lx = cx, rx = cx + colW + 8;
		toggle(lx, y0, colW, "Highlighter", () -> c.highlighterEnabled, v -> c.highlighterEnabled = v,
				"Färbt den Hintergrund der gelisteten Items im Inventar ein.");
		addRenderableWidget(Button.builder(Component.literal("Item in Hand"), b -> {
			ItemStack s = handStack();
			if (s.isEmpty()) { status = "Deine Hand ist leer"; return; }
			addHighlight(DropBlocker.idOf(s));
		}).bounds(rx, y0, colW, 20).build());

		EditBox box = new EditBox(this.font, cx, y0 + ROW, cw - 24, 20, Component.literal("Item-ID oder Tag"));
		box.setMaxLength(100);
		box.setHint(Component.literal("ID oder #Tag, z. B. #minecraft:logs"));
		box.setValue(hlFieldText);
		box.setResponder(s -> hlFieldText = s);
		addRenderableWidget(box);
		addRenderableWidget(Button.builder(Component.literal("+"), b -> {
			String t = hlFieldText.trim().toLowerCase(Locale.ROOT);
			if (t.startsWith("#")) {
				Identifier tag = Identifier.tryParse(t.substring(1));
				if (tag == null) { status = "Ungültiger Tag"; return; }
				hlFieldText = "";
				addHighlight("#" + tag);
			} else {
				Identifier id = Identifier.tryParse(t);
				if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) { status = "Unbekannte Item-ID"; return; }
				hlFieldText = "";
				addHighlight(id.toString());
			}
		}).bounds(cx + cw - 20, y0 + ROW, 20, 20).build());
		tip(cx, y0 + ROW, cw - 24, 20, "Ein Tag (#...) färbt alle passenden Items auf einmal, z. B. #minecraft:logs.");

		List<HighlightEntry> list = c.highlights;
		int pages = Math.max(1, (list.size() + HL_PER_PAGE - 1) / HL_PER_PAGE);
		listPage = Math.min(listPage, pages - 1);
		for (int i = 0; i < HL_PER_PAGE; i++) {
			int idx = listPage * HL_PER_PAGE + i;
			if (idx >= list.size()) break;
			final int fi = idx;
			HighlightEntry e = list.get(idx);
			int ry = y0 + 58 + i * 20;
			Button sel = Button.builder(Component.empty(), b -> { selectedHl = fi; rebuildWidgets(); })
					.bounds(cx, ry, cw - 70, 18).build();
			sel.setAlpha(0f);
			addRenderableWidget(sel);
			addRenderableWidget(Button.builder(Component.literal(e.enabled ? "AN" : "AUS"), b -> {
				e.enabled = !e.enabled;
				Config.save();
				b.setMessage(Component.literal(e.enabled ? "AN" : "AUS"));
			}).bounds(cx + cw - 66, ry, 40, 18).build());
			addRenderableWidget(Button.builder(Component.literal("X"), b -> {
				list.remove(fi);
				selectedHl = -1;
				Config.save();
				rebuildWidgets();
			}).bounds(cx + cw - 22, ry, 22, 18).build());
		}
		pageButtons(y0 + 102, pages, cx);

		if (selectedHl >= 0 && selectedHl < list.size()) {
			HighlightEntry e = list.get(selectedHl);
			swatchCurrent = () -> (e.r << 16) | (e.g << 8) | e.b;
			swatches(cx, y0 + 128, 14, 3, PALETTE_HL, p -> { e.r = p[0]; e.g = p[1]; e.b = p[2]; });
			slider(lx, y0 + 150, colW, "Deckkraft", 0, 255, 5f, e.a, v -> e.a = Math.round(v), v -> Math.round(v * 100f / 255f) + " %", null);
			addRenderableWidget(Button.builder(Component.literal("Eigene Farbe: " + (showRgb ? "AN" : "AUS")), b -> {
				showRgb = !showRgb;
				rebuildWidgets();
			}).bounds(rx, y0 + 150, colW, 20).build());
			if (showRgb) {
				int w3 = (cw - 8) / 3;
				slider(cx, y0 + 174, w3, "R", 0, 255, 1f, e.r, v -> e.r = Math.round(v), INT, null);
				slider(cx + w3 + 4, y0 + 174, w3, "G", 0, 255, 1f, e.g, v -> e.g = Math.round(v), INT, null);
				slider(cx + (w3 + 4) * 2, y0 + 174, w3, "B", 0, 255, 1f, e.b, v -> e.b = Math.round(v), INT, null);
			}
		} else {
			selectedHl = -1;
		}
	}

	private void addHighlight(String target) {
		List<HighlightEntry> list = Config.get().highlights;
		for (HighlightEntry e : list) {
			if (e.target.equals(target)) { status = "Schon vorhanden"; selectedHl = list.indexOf(e); rebuildWidgets(); return; }
		}
		HighlightEntry e = new HighlightEntry();
		e.target = target;
		list.add(e);
		Config.save();
		selectedHl = list.size() - 1;
		listPage = selectedHl / HL_PER_PAGE;
		status = "Hinzugefügt: " + shortId(target);
		rebuildWidgets();
	}

	// ================================================================== INVENTAR & SORTIERUNG
	private void buildSort(Config c) {
		int lx = cx, rx = cx + colW + 8;
		SortPreset p = c.currentSortPreset();

		// ---- Abschnitt LAYOUT (Snapshot des Inventars) ----
		addRenderableWidget(Button.builder(Component.literal("Layout speichern"), b -> status = LayoutManager.capture())
				.bounds(lx, y0, colW, 20).build());
		tip(lx, y0, colW, 20, "Speichert dein aktuelles Inventar (Slots, Items, Verzauberungen usw.) dauerhaft als Layout für dieses Konto.");
		addRenderableWidget(Button.builder(Component.literal("Nach Layout sortieren"), b -> {
			if (!LayoutManager.exists()) { status = "Kein Layout gespeichert"; return; }
			InventorySorter.startLayout();
			status = "Sortierung nach Layout gestartet";
		}).bounds(rx, y0, colW, 20).build());
		tip(rx, y0, colW, 20, "Tauscht deine Items auf die gespeicherten Slots. Fehlende Items werden übersprungen, nichts wird dupliziert.");

		toggle(lx, y0 + 24, colW, "Hotbar mitspeichern", () -> c.layoutIncludeHotbar, v -> c.layoutIncludeHotbar = v,
				"AN = auch die Hotbar gehört zum gespeicherten Layout. Gilt für das nächste Speichern.");
		toggle(rx, y0 + 24, colW, "Offhand mitspeichern", () -> c.layoutIncludeOffhand, v -> c.layoutIncludeOffhand = v,
				"AN = auch die Offhand gehört zum gespeicherten Layout. Gilt für das nächste Speichern.");

		addRenderableWidget(Button.builder(Component.literal("Layout löschen"), b -> {
			if (!LayoutManager.exists()) { status = "Kein Layout vorhanden"; return; }
			long now = Theme.ms();
			if (layoutDelArmedAt != 0 && now - layoutDelArmedAt < 3000) {
				status = LayoutManager.clear();
				layoutDelArmedAt = 0;
				rebuildWidgets();
			} else {
				layoutDelArmedAt = now;
				b.setMessage(Component.literal("Sicher?"));
			}
		}).bounds(lx, y0 + 48, colW, 20).build());
		tip(lx, y0 + 48, colW, 20, "Löscht das gespeicherte Layout (zweimal klicken).");

		// ---- Abschnitt PRESET-SORTIERUNG ----
		addRenderableWidget(Button.builder(Component.literal("Preset: " + fit(p.name, colW - 62)), b -> {
			c.activeSortPreset = (c.activeSortPreset + 1) % Math.max(1, c.sortPresets.size());
			Config.save();
			rebuildWidgets();
		}).bounds(lx, y0 + 94, colW, 20).build());
		tip(lx, y0 + 94, colW, 20, "Wechselt das aktive Preset (" + c.sortPresets.size() + " vorhanden).");
		addRenderableWidget(Button.builder(Component.literal("Nach Preset sortieren"), b -> {
			InventorySorter.start();
			status = "Sortierung gestartet";
		}).bounds(rx, y0 + 94, colW, 20).build());
		tip(rx, y0 + 94, colW, 20, "Sortiert dein Inventar sofort nach dem aktiven Preset (nur ohne geöffnete Kiste o. Ä.).");

		addRenderableWidget(Button.builder(Component.literal("Preset bearbeiten  >"),
				b -> ScreenCompat.open(new SettingsScreen(this, Page.SORT_EDIT))).bounds(lx, y0 + 118, colW, 20).build());
		tip(lx, y0 + 118, colW, 20, "Name, Reihenfolge und Hotbar-Schutz des aktiven Presets ändern.");
		addRenderableWidget(Button.builder(Component.literal("Neues Preset"), b -> {
			SortPreset np = p.copy("Preset " + (c.sortPresets.size() + 1));
			c.sortPresets.add(np);
			c.activeSortPreset = c.sortPresets.size() - 1;
			Config.save();
			status = "Neues Preset angelegt";
			rebuildWidgets();
		}).bounds(rx, y0 + 118, colW, 20).build());
		tip(rx, y0 + 118, colW, 20, "Legt eine Kopie des aktiven Presets an.");

		addRenderableWidget(Button.builder(Component.literal("Preset löschen"), b -> {
			if (c.sortPresets.size() <= 1) { status = "Mindestens ein Preset nötig"; return; }
			long now = Theme.ms();
			if (delArmedAt != 0 && now - delArmedAt < 3000) {
				c.sortPresets.remove(c.activeSortPreset);
				c.activeSortPreset = Math.max(0, c.activeSortPreset - 1);
				delArmedAt = 0;
				Config.save();
				status = "Preset gelöscht";
				rebuildWidgets();
			} else {
				delArmedAt = now;
				b.setMessage(Component.literal("Sicher?"));
			}
		}).bounds(lx, y0 + 142, colW, 20).build());
		tip(lx, y0 + 142, colW, 20, "Löscht das aktive Preset (zweimal klicken).");
		toggle(rx, y0 + 142, colW, "Inventar-Buttons", () -> c.sortButtonEnabled, v -> c.sortButtonEnabled = v,
				"Zeigt unter dem Inventar die Knöpfe zum Sortieren und für das Layout.");
	}

	private void buildSortEdit(Config c) {
		int lx = cx, rx = cx + colW + 8;
		SortPreset p = c.currentSortPreset();

		EditBox name = new EditBox(this.font, cx, y0, cw, 20, Component.literal("Preset-Name"));
		name.setMaxLength(24);
		name.setValue(p.name);
		name.setResponder(s -> { if (!s.isBlank()) p.name = s.trim(); });
		addRenderableWidget(name);
		tip(cx, y0, cw, 20, "Name des Presets.");

		toggle(lx, y0 + ROW, colW, "Hotbar sortieren", () -> p.includeHotbar, v -> p.includeHotbar = v,
				"AUS = die Hotbar bleibt unberührt (geschützt). AN = Hotbar wird nach dem Inventar mit einsortiert.");
		toggle(rx, y0 + ROW, colW, "Stacks auffüllen", () -> p.mergeStacks, v -> p.mergeStacks = v,
				"Führt angebrochene Stacks gleicher Items zusammen, bevor sortiert wird.");

		addRenderableWidget(Button.builder(Component.literal("Item in Hand hinzufügen"), b -> {
			ItemStack s = handStack();
			if (s.isEmpty()) { status = "Deine Hand ist leer"; return; }
			addRule(p, DropBlocker.idOf(s));
		}).bounds(lx, y0 + ROW * 2, colW, 20).build());
		ruleField(rx, y0 + ROW * 2, colW, e -> addRule(p, e));

		Category[] cats = Category.values();
		addRenderableWidget(Button.builder(Component.literal("Kategorie: " + cats[catIdx].label), b -> {
			catIdx = (catIdx + 1) % cats.length;
			b.setMessage(Component.literal("Kategorie: " + cats[catIdx].label));
		}).bounds(lx, y0 + ROW * 3, colW, 20).build());
		tip(lx, y0 + ROW * 3, colW, 20, "Kategorie wählen: Waffen, Werkzeuge, Rüstung, Essen, Blöcke oder Sonstiges.");
		addRenderableWidget(Button.builder(Component.literal("Kategorie hinzufügen"), b -> addRule(p, cats[catIdx].key))
				.bounds(rx, y0 + ROW * 3, colW, 20).build());

		List<String> list = p.order;
		int pages = Math.max(1, (list.size() + RULE_PER_PAGE - 1) / RULE_PER_PAGE);
		listPage = Math.min(listPage, pages - 1);
		for (int i = 0; i < RULE_PER_PAGE; i++) {
			int idx = listPage * RULE_PER_PAGE + i;
			if (idx >= list.size()) break;
			final int fi = idx;
			int ry = y0 + 110 + i * 22;
			addRenderableWidget(Button.builder(Component.literal("^"), b -> {
				if (fi > 0) { Collections.swap(list, fi, fi - 1); Config.save(); rebuildWidgets(); }
			}).bounds(cx + cw - 62, ry, 18, 20).build());
			addRenderableWidget(Button.builder(Component.literal("v"), b -> {
				if (fi < list.size() - 1) { Collections.swap(list, fi, fi + 1); Config.save(); rebuildWidgets(); }
			}).bounds(cx + cw - 42, ry, 18, 20).build());
			addRenderableWidget(Button.builder(Component.literal("X"), b -> { list.remove(fi); Config.save(); rebuildWidgets(); })
					.bounds(cx + cw - 22, ry, 20, 20).build());
		}
		pageButtons(y0 + 110 + RULE_PER_PAGE * 22 + 4, pages, cx);
	}

	private void addRule(SortPreset p, String entry) {
		if (p.order.contains(entry)) { status = "Schon vorhanden"; return; }
		p.order.add(entry);
		Config.save();
		listPage = (p.order.size() - 1) / RULE_PER_PAGE;
		status = "Hinzugefügt: " + entryLabel(entry);
		rebuildWidgets();
	}

	/** Eingabefeld für Item-ID, #Tag oder $Kategorie. */
	private void ruleField(int x, int y, int w, Consumer<String> onAdd) {
		EditBox box = new EditBox(this.font, x, y, w - 24, 20, Component.literal("ID oder #Tag"));
		box.setMaxLength(100);
		box.setHint(Component.literal("ID oder #Tag"));
		box.setValue(ruleFieldText);
		box.setResponder(s -> ruleFieldText = s);
		addRenderableWidget(box);
		addRenderableWidget(Button.builder(Component.literal("+"), b -> {
			String t = ruleFieldText.trim().toLowerCase(Locale.ROOT);
			if (t.startsWith("#")) {
				Identifier tag = Identifier.tryParse(t.substring(1));
				if (tag == null) { status = "Ungültiger Tag"; return; }
				ruleFieldText = "";
				onAdd.accept("#" + tag);
			} else if (t.startsWith("$")) {
				if (Category.byKey(t) == null) { status = "Unbekannte Kategorie"; return; }
				ruleFieldText = "";
				onAdd.accept(t);
			} else {
				Identifier id = Identifier.tryParse(t);
				if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) { status = "Unbekannte Item-ID"; return; }
				ruleFieldText = "";
				onAdd.accept(id.toString());
			}
		}).bounds(x + w - 20, y, 20, 20).build());
	}

	private static String entryLabel(String e) {
		if (e.startsWith("$")) {
			Category cat = Category.byKey(e);
			return cat == null ? e : "Kategorie " + cat.label;
		}
		return shortId(e);
	}

	// ================================================================== SPIELER-INVENTAR
	private void buildInvsee(Config c) {
		int lx = cx, rx = cx + colW + 8;

		// Abschnitt ERKENNUNG
		toggle(lx, y0, colW, "Modul", () -> c.invseeEnabled, v -> c.invseeEnabled = v,
				"Schaltet Spielererkennung, Ziel-Anzeige und die Tasten G/V dieses Moduls ein oder aus.");
		slider(lx, y0 + ROW, colW, "Radius", 1f, 64f, 1f, c.invseeRadius, v -> c.invseeRadius = v,
				v -> Math.round(v) + " Blöcke", "Bis zu dieser Entfernung wird ein Spieler als Ziel erkannt.");
		cycle(lx, y0 + ROW * 2, colW, "Bevorzugt", Config.InvseePriority.values(), () -> c.invseePriority, v -> c.invseePriority = v, e -> e.label,
				"Bei mehreren Spielern: der nächste oder der, den du anschaust (sonst der nächste).");
		toggle(lx, y0 + ROW * 3, colW, "Sichtlinie nötig", () -> c.invseeLineOfSight, v -> c.invseeLineOfSight = v,
				"AN = Spieler hinter Blöcken (Wänden) werden nicht erkannt.");

		// Abschnitt ANZEIGE
		cycle(rx, y0, colW, "Anzeige", Config.InvseeHud.values(), () -> c.invseeHud, v -> c.invseeHud = v, e -> e.label,
				"Wo 'Ziel: Name (3.4m)' erscheint: unter dem Fadenkreuz, über der Hotbar oder gar nicht.");
		toggle(rx, y0 + ROW, colW, "Ohne Ziel zeigen", () -> c.invseeShowWhenNone, v -> c.invseeShowWhenNone = v,
				"AN = auch 'Kein Spieler in Reichweite' anzeigen. AUS = die Anzeige erscheint nur mit Ziel.");
		toggle(rx, y0 + ROW * 2, colW, "Unsichtbare ignorieren", () -> c.invseeIgnoreInvisible, v -> c.invseeIgnoreInvisible = v,
				"AN = Spieler mit Unsichtbarkeits-Trank werden nicht als Ziel erkannt.");

		// Abschnitt BEFEHL
		EditBox box = new EditBox(this.font, cx, y0 + 114, cw, 20, Component.literal("Befehl"));
		box.setMaxLength(60);
		box.setHint(Component.literal("invsee {player}"));
		box.setValue(c.invseeCommand);
		box.setResponder(s -> { if (!s.isBlank()) c.invseeCommand = s.trim(); });
		addRenderableWidget(box);
		tip(cx, y0 + 114, cw, 20, "Befehl ohne '/'. {player} wird durch den Namen ersetzt. Für Server mit /inv: inv {player}.");
	}

	// ================================================================== LOOK
	private void buildLook(Config c) {
		int lx = cx, rx = cx + colW + 8;
		int size = Math.max(12, Math.min(20, (colW - 6 * 4) / 7));
		swatchCurrent = () -> (c.accentR << 16) | (c.accentG << 8) | c.accentB;
		swatches(lx, y0, size, 4, PALETTE_ACCENT, p -> { c.accentR = p[0]; c.accentG = p[1]; c.accentB = p[2]; });
		addRenderableWidget(Button.builder(Component.literal("Eigene Farbe: " + (showRgb ? "AN" : "AUS")), b -> {
			showRgb = !showRgb;
			rebuildWidgets();
		}).bounds(lx, y0 + 28, colW, 20).build());
		tip(lx, y0 + 28, colW, 20, "Zeigt Regler für Rot, Grün und Blau zur Feinabstimmung der Akzentfarbe.");
		if (showRgb) {
			slider(lx, y0 + 52, colW, "Rot", 0, 255, 1f, c.accentR, v -> c.accentR = Math.round(v), INT, null);
			slider(lx, y0 + 76, colW, "Grün", 0, 255, 1f, c.accentG, v -> c.accentG = Math.round(v), INT, null);
			slider(lx, y0 + 100, colW, "Blau", 0, 255, 1f, c.accentB, v -> c.accentB = Math.round(v), INT, null);
		}

		cycle(rx, y0, colW, "Stil", Config.Style.values(), () -> c.style, v -> c.style = v, e -> e.label,
				"Aussehen von Menü, Inventar-Panels und HUD.");
		slider(rx, y0 + ROW, colW, "GUI-Deckkraft", 0.05f, 1f, 0.05f, c.guiOpacity, v -> c.guiOpacity = v, PERCENT,
				"Durchsichtigkeit der Menüs. 100 % = komplett deckend.");
		int cur = !c.hudEnabled ? 0 : 1 + c.hudCorner.ordinal();
		addRenderableWidget(Button.builder(Component.literal("HUD: " + HUD_LABELS[cur]), b -> {
			int i = !c.hudEnabled ? 0 : 1 + c.hudCorner.ordinal();
			i = (i + 1) % HUD_LABELS.length;
			c.hudEnabled = i != 0;
			if (i > 0) c.hudCorner = Config.Corner.values()[i - 1];
			Config.save();
			b.setMessage(Component.literal("HUD: " + HUD_LABELS[i]));
		}).bounds(rx, y0 + ROW * 2, colW, 20).build());
		tip(rx, y0 + ROW * 2, colW, 20, "Kleine Statusanzeige im Spiel: aus oder in einer der vier Ecken.");
		slider(rx, y0 + ROW * 3, colW, "HUD-Deckkraft", 0f, 1f, 0.05f, c.hudOpacity, v -> c.hudOpacity = v, PERCENT,
				"Durchsichtigkeit der HUD-Anzeige.");
	}

	/** Reihe anklickbarer Farbfelder (unsichtbare Buttons; gezeichnet wird in drawPanel). */
	private void swatches(int x, int y, int size, int gap, int[][] pal, Consumer<int[]> pick) {
		for (int i = 0; i < pal.length; i++) {
			final int[] col = pal[i];
			int sx = x + i * (size + gap);
			Button b = Button.builder(Component.empty(), bt -> { pick.accept(col); Config.save(); rebuildWidgets(); })
					.bounds(sx, y, size, size).build();
			b.setAlpha(0f);
			addRenderableWidget(b);
			swatchRects.add(new int[] {sx, y, size, (col[0] << 16) | (col[1] << 8) | col[2]});
		}
	}

	// ================================================================== Zeichnen
	private void drawPanel(GuiGraphicsExtractor g, int mx, int my) {
		Config c = Config.get();
		long now = Theme.ms();
		int acc = c.accent();

		Theme.panel(g, px, py, pw, ph, c.guiOpacity);

		// Kopfzeile: Zurück-Button links, Icon + Titel, kleines Logo rechts
		Theme.gradientV(g, px + 2, py + 2, pw - 4, 26, Theme.alpha(acc, 0x24), Theme.alpha(acc, 0x00));
		Theme.icon(g, page.icon(), cx + 80, py + 6, 1, acc);
		g.text(this.font, page.flatTitle(), cx + 102, py + 11, Theme.TXT, true);
		Theme.gem(g, px + pw - 16, py + 15, acc, now);
		g.fill(px + 8, py + 28, px + pw - 8, py + 29, Theme.alpha(acc, 0x50));
		Theme.shimmer(g, px + 8, py + 28, pw - 16, 1);

		drawContent(g, c, mx, my);
		drawSwatches(g, c, mx, my);

		// Fußzeile
		if (resetArmedAt != 0 && now - resetArmedAt >= 3000) {
			resetArmedAt = 0;
			if (resetBtn != null) resetBtn.setMessage(Component.literal("Zurücksetzen"));
		}
		g.fill(px + 8, py + ph - 30, px + pw - 8, py + ph - 29, Theme.alpha(acc, 0x30));
		if (!status.equals(lastStatus)) { lastStatus = status; statusAt = now; }
		long age = now - statusAt;
		int footX = cx + 108;
		int footW = cw - 108 - 108;
		if (!status.isEmpty() && age < 4500) {
			int a = age < 3500 ? 255 : (int) (255 * (4500 - age) / 1000.0);
			g.text(this.font, fit(status, footW), footX, py + ph - 20, Theme.alpha(acc, a), false);
		} else {
			g.text(this.font, fit("Esc = zurück", footW), footX, py + ph - 20, Theme.DIM, false);
		}
	}

	private void drawSwatches(GuiGraphicsExtractor g, Config c, int mx, int my) {
		int acc = c.accent();
		int cur = swatchCurrent.getAsInt();
		for (int[] s : swatchRects) {
			boolean hover = mx >= s[0] && mx < s[0] + s[2] && my >= s[1] && my < s[1] + s[2];
			boolean sel = (s[3] & 0xFFFFFF) == (cur & 0xFFFFFF);
			int border = sel ? acc : (hover ? 0xFFFFFFFF : 0x66FFFFFF);
			g.fill(s[0] - 1, s[1] - 1, s[0] + s[2] + 1, s[1] + s[2] + 1, border);
			g.fill(s[0], s[1], s[0] + s[2], s[1] + s[2], 0xFF000000 | s[3]);
		}
	}

	private void drawContent(GuiGraphicsExtractor g, Config c, int mx, int my) {
		int lx = cx, rx = cx + colW + 8;
		switch (page) {
			case GROUND -> {
				Theme.card(g, lx - 3, y0 - 14, colW + 6, 85, "ANIMATION");
				Theme.card(g, rx - 3, y0 - 14, colW + 6, 85, "AUSRICHTUNG");
				Theme.card(g, cx - 3, y0 + 78, cw + 6, 85, "GRÖSSE & FILTER");
				g.text(this.font, "Nur Optik: Hitbox und Aufheben bleiben unverändert.", rx, y0 + 122, Theme.DIM, false);
				g.text(this.font, "Ausgeblendete Items sind weiter aufhebbar.", rx, y0 + 133, Theme.DIM, false);
			}
			case HANDS -> {
				Theme.card(g, cx - 3, y0 - 14, cw + 6, 61, "HÄNDE (EGO-ANSICHT)");
				g.text(this.font, "x1.00 = Original. Wirkt nur in der Ego-Ansicht.", cx, y0 + 52, Theme.DIM, false);
			}
			case OVERRIDES -> {
				Theme.card(g, cx - 3, y0 + 24, cw + 6, 105, "EINZELNE ITEMS (" + c.itemOverrides.size() + ")");
				drawOverrideRows(g, c);
			}
			case FILTER -> {
				String t = switch (c.groundFilter) {
					case HIDE_LISTED -> "AUSGEBLENDET";
					case SHOW_ONLY_LISTED -> "NUR DIESE WERDEN GEZEIGT";
					case OFF -> "LISTE (FILTER IST AUS)";
				};
				Theme.card(g, cx - 3, y0 + 48, cw + 6, 105, t + " (" + c.groundFilterItems.size() + ")");
				drawIdRows(g, c.groundFilterItems);
				g.text(this.font, "Nur nicht gezeichnet - Aufheben geht weiter.", cx, y0 + 180, Theme.DIM, false);
			}
			case BLOCKER -> {
				Theme.card(g, cx - 3, y0 + 48, cw + 6, 105, (c.blockMode == Config.BlockMode.BLACKLIST ? "GESPERRT" : "ERLAUBT") + " (" + c.blockedItems.size() + ")");
				drawIdRows(g, c.blockedItems);
			}
			case INVENTORY -> {
				Theme.card(g, cx - 3, y0 + 48, cw + 6, 105, "ANGEPINNT (" + c.pinnedItems.size() + ")");
				drawIdRows(g, c.pinnedItems);
			}
			case HIGHLIGHT -> drawHighlightContent(g, c, mx, my);
			case SORT -> {
				SortPreset p = c.currentSortPreset();
				Theme.card(g, lx - 3, y0 - 14, cw + 6, 85, "LAYOUT (SNAPSHOT)");
				Theme.card(g, lx - 3, y0 + 80, cw + 6, 85, "PRESET-SORTIERUNG:  " + fit(p.name, cw - 150));
				// Status: Anzahl und Zeitstempel (zweizeilig, passt in die rechte Spalte)
				boolean has = LayoutManager.exists();
				String[] parts = LayoutManager.describe().split(" - ", 2);
				g.text(this.font, fit(parts[0], colW), rx, y0 + 50, has ? Theme.TXT : Theme.DIM, false);
				if (parts.length > 1) g.text(this.font, fit(parts[1], colW), rx, y0 + 61, Theme.DIM, false);
				g.text(this.font, "Tastenbelegung: Optionen > Steuerung > Tasten > Inventar sortieren.", cx, y0 + 172, Theme.DIM, false);
			}
			case SORT_EDIT -> drawSortEditContent(g, c);
			case INVSEE -> {
				Theme.card(g, lx - 3, y0 - 14, colW + 6, 109, "ERKENNUNG");
				Theme.card(g, rx - 3, y0 - 14, colW + 6, 85, "ANZEIGE");
				Theme.card(g, cx - 3, y0 + 100, cw + 6, 63, "BEFEHL");
				// Live-Rückmeldung: wen die Erkennung gerade als Ziel sieht
				PlayerTracker.Candidate t = PlayerTracker.current();
				String live = t != null ? String.format(Locale.ROOT, "Ziel jetzt: %s (%.1fm)", t.name(), t.distance()) : "Ziel jetzt: niemand in Reichweite";
				g.text(this.font, fit(live, colW), rx, y0 + 77, t != null ? Theme.TXT : Theme.DIM, false);
				g.text(this.font, "{player} wird durch den Namen ersetzt, z. B. inv {player}.", cx, y0 + 140, Theme.DIM, false);
				g.text(this.font, "Tasten: Steuerung > Item Tweaks (G = öffnen, V = Ziel wählen).", cx, y0 + 151, Theme.DIM, false);
			}
			case LOOK -> {
				int leftH = showRgb ? 137 : 65;
				Theme.card(g, lx - 3, y0 - 14, colW + 6, leftH, "AKZENTFARBE");
				Theme.card(g, rx - 3, y0 - 14, colW + 6, 109, "STIL & HUD");
				int prevY = showRgb ? y0 + 128 : y0 + 60;
				Theme.panel(g, lx, prevY, colW, 34, c.hudOpacity);
				g.text(this.font, "Vorschau", lx + 5, prevY + 5, c.accent(), true);
				g.text(this.font, "Gedroppt x1.00 | Hand x1.00", lx + 5, prevY + 17, Theme.TXT, false);
			}
		}
	}

	private void drawOverrideRows(GuiGraphicsExtractor g, Config c) {
		List<ItemOverride> list = c.itemOverrides;
		for (int i = 0; i < LIST_PER_PAGE; i++) {
			int idx = listPage * LIST_PER_PAGE + i;
			if (idx >= list.size()) break;
			String id = list.get(idx).id;
			int ry = y0 + 38 + i * 22;
			if (i % 2 == 0) g.fill(cx, ry - 1, cx + cw, ry + 21, 0x0CFFFFFF);
			drawIcon(g, id, cx + 2, ry + 2);
			g.text(this.font, fit(shortId(id), 160 - 26 - 6), cx + 22, ry + 6, Theme.TXT, false);
		}
		if (list.isEmpty()) g.text(this.font, "Noch leer - Item in die Hand nehmen oder ID eingeben.", cx + 4, y0 + 44, Theme.DIM, false);
	}

	private void drawIdRows(GuiGraphicsExtractor g, List<String> list) {
		for (int i = 0; i < LIST_PER_PAGE; i++) {
			int idx = listPage * LIST_PER_PAGE + i;
			if (idx >= list.size()) break;
			String id = list.get(idx);
			int ry = y0 + 62 + i * 22;
			if (i % 2 == 0) g.fill(cx, ry - 1, cx + cw - 24, ry + 21, 0x0CFFFFFF);
			drawIcon(g, id, cx + 2, ry + 2);
			g.text(this.font, fit(shortId(id), cw - 24 - 26), cx + 22, ry + 6, Theme.TXT, false);
		}
		if (list.isEmpty()) g.text(this.font, "Noch leer - Item in die Hand nehmen oder ID eingeben.", cx + 4, y0 + 66, Theme.DIM, false);
	}

	private void drawSortEditContent(GuiGraphicsExtractor g, Config c) {
		SortPreset p = c.currentSortPreset();
		List<String> list = p.order;
		Theme.card(g, cx - 3, y0 + 96, cw + 6, 66, "REIHENFOLGE (" + list.size() + ")  -  OBEN = ZUERST");
		for (int i = 0; i < RULE_PER_PAGE; i++) {
			int idx = listPage * RULE_PER_PAGE + i;
			if (idx >= list.size()) break;
			String e = list.get(idx);
			int ry = y0 + 110 + i * 22;
			if (i % 2 == 0) g.fill(cx, ry - 1, cx + cw - 66, ry + 21, 0x0CFFFFFF);
			g.text(this.font, String.valueOf(idx + 1), cx + 4, ry + 6, Theme.DIM, false);
			int tx = cx + 22;
			if (!e.startsWith("$") && !e.startsWith("#")) { drawIcon(g, e, cx + 22, ry + 2); tx = cx + 42; }
			g.text(this.font, fit(entryLabel(e), cx + cw - 70 - tx), tx, ry + 6, Theme.TXT, false);
		}
		if (list.isEmpty()) g.text(this.font, "Noch leer - alles wird nach Kategorie und Name sortiert.", cx + 4, y0 + 116, Theme.DIM, false);
		g.text(this.font, "Was nicht in der Liste steht, kommt danach (nach Kategorie, dann A-Z).", cx, y0 + 186, Theme.DIM, false);
	}

	private void drawHighlightContent(GuiGraphicsExtractor g, Config c, int mx, int my) {
		List<HighlightEntry> list = c.highlights;
		int acc = c.accent();
		Theme.card(g, cx - 3, y0 + 46, cw + 6, 53, "EINTRÄGE (" + list.size() + ")");
		for (int i = 0; i < HL_PER_PAGE; i++) {
			int idx = listPage * HL_PER_PAGE + i;
			if (idx >= list.size()) break;
			HighlightEntry e = list.get(idx);
			int ry = y0 + 58 + i * 20;
			boolean hover = mx >= cx && mx < cx + cw - 70 && my >= ry && my < ry + 18;
			if (idx == selectedHl) g.fill(cx, ry, cx + cw - 70, ry + 18, Theme.alpha(acc, 0x28));
			else if (hover) g.fill(cx, ry, cx + cw - 70, ry + 18, 0x14FFFFFF);
			if (idx == selectedHl) g.fill(cx, ry, cx + 2, ry + 18, acc);
			g.fill(cx + 4, ry + 2, cx + 18, ry + 16, 0xFFFFFFFF);
			g.fill(cx + 5, ry + 3, cx + 17, ry + 15, 0xFF000000);
			g.fill(cx + 5, ry + 3, cx + 17, ry + 15, e.argb());
			int tx = cx + 24;
			if (!e.target.startsWith("#")) { drawIcon(g, e.target, cx + 22, ry + 1); tx = cx + 42; }
			g.text(this.font, fit(shortId(e.target), cx + cw - 74 - tx), tx, ry + 5, e.enabled ? Theme.TXT : Theme.OFF, false);
		}
		if (list.isEmpty()) g.text(this.font, "Noch leer - ID oder #Tag eingeben oder Item in die Hand nehmen.", cx + 4, y0 + 66, Theme.DIM, false);

		if (selectedHl >= 0 && selectedHl < list.size()) {
			HighlightEntry e = list.get(selectedHl);
			g.text(this.font, fit("Farbe: " + shortId(e.target) + "  " + e.hex(), cw - 52 - 80), cx + 52, y0 + 108, acc, false);
			int sx = cx + cw - 20, sy = y0 + 102;
			g.text(this.font, "Vorschau", sx - 52, y0 + 108, Theme.DIM, false);
			g.fill(sx, sy, sx + 18, sy + 18, 0xFF373737);
			g.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0xFF8B8B8B);
			g.fill(sx + 1, sy + 1, sx + 17, sy + 17, e.argb());
			if (!e.target.startsWith("#")) drawIcon(g, e.target, sx + 1, sy + 1);
		} else if (!list.isEmpty()) {
			g.text(this.font, "Eintrag anklicken, um die Farbe zu ändern.", cx + 52, y0 + 108, Theme.DIM, false);
		}
	}

	// ------------------------------------------------------------------ Tooltips und Aktiv-Markierungen (zuletzt gezeichnet)
	private void tip(int x, int y, int w, int h, String text) {
		if (text != null) tips.add(new Object[] {x, y, w, h, text});
	}

	/** Kleiner farbiger Balken am linken Rand jedes Schalters: Akzentfarbe = an, grau = aus. */
	private void drawToggleMarks(GuiGraphicsExtractor g) {
		int acc = Config.get().accent();
		for (Object[] t : toggles) {
			@SuppressWarnings("unchecked")
			Supplier<Boolean> sup = (Supplier<Boolean>) t[2];
			boolean on = Boolean.TRUE.equals(sup.get());
			int x = (Integer) t[0], y = (Integer) t[1];
			g.fill(x + 3, y + 4, x + 6, y + 16, on ? acc : Theme.OFF);
		}
	}

	private void drawTip(GuiGraphicsExtractor g, int mx, int my) {
		for (Object[] t : tips) {
			int x = (Integer) t[0], y = (Integer) t[1], w = (Integer) t[2], h = (Integer) t[3];
			if (mx >= x && mx < x + w && my >= y && my < y + h) { drawTipBox(g, mx, my, (String) t[4]); return; }
		}
	}

	private void drawTipBox(GuiGraphicsExtractor g, int mx, int my, String text) {
		int maxW = Math.min(190, this.width - 24);
		List<String> lines = new ArrayList<>();
		StringBuilder cur = new StringBuilder();
		for (String word : text.split(" ")) {
			String test = cur.length() == 0 ? word : cur + " " + word;
			if (this.font.width(test) > maxW && cur.length() > 0) { lines.add(cur.toString()); cur = new StringBuilder(word); }
			else cur = new StringBuilder(test);
		}
		if (cur.length() > 0) lines.add(cur.toString());
		int lh = this.font.lineHeight + 2;
		int w = 0;
		for (String l : lines) w = Math.max(w, this.font.width(l));
		w += 14;
		int h = lines.size() * lh + 8;
		int x = mx + 12, y = my + 14;
		if (x + w > this.width - 4) x = mx - w - 8;
		if (x < 4) x = 4;
		if (y + h > this.height - 4) y = Math.max(4, my - h - 8);
		int acc = Config.get().accent();
		Theme.roundedFill(g, x, y, w, h, 4, Theme.argb(240, 10, 12, 18));
		Theme.roundedOutline(g, x, y, w, h, 4, Theme.alpha(acc, 0xB0));
		int ty = y + 5;
		for (String l : lines) { g.text(this.font, l, x + 7, ty, Theme.TXT, false); ty += lh; }
	}

	// ------------------------------------------------------------------ Icons / Text
	private ItemStack stackFor(String id) {
		return iconCache.computeIfAbsent(id, k -> {
			Identifier ident = Identifier.tryParse(k);
			if (ident == null) return ItemStack.EMPTY;
			return BuiltInRegistries.ITEM.getOptional(ident).map(it -> new ItemStack(it)).orElse(ItemStack.EMPTY);
		});
	}

	private void drawIcon(GuiGraphicsExtractor g, String id, int x, int y) {
		ItemStack st = stackFor(id);
		if (!st.isEmpty()) IconDraw.item(g, st, x, y);
	}

	private static String shortId(String id) {
		return id.startsWith("minecraft:") ? id.substring(10) : id;
	}

	private String fit(String s, int maxW) {
		if (maxW <= 0) return "";
		if (this.font.width(s) <= maxW) return s;
		String t = s;
		while (t.length() > 1 && this.font.width(t + "..") > maxW) t = t.substring(0, t.length() - 1);
		return t + "..";
	}

	// ================================================================== Widget-Helfer
	private void pageButtons(int y, int pages, int x) {
		addRenderableWidget(Button.builder(Component.literal("<"), b -> { listPage = Math.max(0, listPage - 1); rebuildWidgets(); })
				.bounds(x, y, 20, 20).build());
		addRenderableWidget(Button.builder(Component.literal(">"), b -> { listPage = Math.min(pages - 1, listPage + 1); rebuildWidgets(); })
				.bounds(x + 24, y, 20, 20).build());
	}

	private void toggle(int x, int y, int w, String label, Supplier<Boolean> get, Consumer<Boolean> set, String tip) {
		addRenderableWidget(Button.builder(Component.literal(label + ": " + (get.get() ? "AN" : "AUS")), b -> {
			boolean n = !get.get();
			set.accept(n);
			Config.save();
			b.setMessage(Component.literal(label + ": " + (n ? "AN" : "AUS")));
		}).bounds(x, y, w, 20).build());
		toggles.add(new Object[] {x, y, get});
		tip(x, y, w, 20, tip);
	}

	private <E extends Enum<E>> void cycle(int x, int y, int w, String label, E[] values, Supplier<E> get, Consumer<E> set,
										   Function<E, String> name, String tip) {
		addRenderableWidget(Button.builder(Component.literal(label + ": " + name.apply(get.get())), b -> {
			int cur = Math.max(0, Arrays.asList(values).indexOf(get.get()));
			E n = values[(cur + 1) % values.length];
			set.accept(n);
			Config.save();
			b.setMessage(Component.literal(label + ": " + name.apply(n)));
		}).bounds(x, y, w, 20).build());
		tip(x, y, w, 20, tip);
	}

	/** Slider mit direkter Wertanzeige; rastet in {@code step}-Schritten ein (so ist z. B. exakt 1.00 erreichbar). */
	private void slider(int x, int y, int w, String label, float min, float max, float step, float cur,
						Consumer<Float> set, Function<Float, String> display, String tip) {
		addRenderableWidget(new Slider(x, y, w, 20, label, min, max, step, cur, set, display));
		tip(x, y, w, 20, tip);
	}

	private static class Slider extends AbstractSliderButton {
		private final String label;
		private final float min, max, step;
		private final Consumer<Float> set;
		private final Function<Float, String> display;

		Slider(int x, int y, int w, int h, String label, float min, float max, float step, float cur,
			   Consumer<Float> set, Function<Float, String> display) {
			super(x, y, w, h, Component.empty(), (Math.max(min, Math.min(max, cur)) - min) / (max - min));
			this.label = label; this.min = min; this.max = max; this.step = step; this.set = set; this.display = display;
			updateMessage();
		}

		private float val() {
			float v = (float) (min + (max - min) * this.value);
			if (step > 0f) v = Math.round(v / step) * step;
			return Math.max(min, Math.min(max, v));
		}

		@Override
		protected void updateMessage() {
			if (label == null || display == null) return;
			String v = display.apply(val());
			setMessage(Component.literal(label.isEmpty() ? v : label + ": " + v));
		}

		@Override
		protected void applyValue() { set.accept(val()); }
	}
}
