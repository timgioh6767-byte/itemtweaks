package dev.itemtweaks.client;

import dev.itemtweaks.config.Config;
import dev.itemtweaks.config.Config.HighlightEntry;
import dev.itemtweaks.config.Config.ItemOverride;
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
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * Einstellungsseite für genau eine Funktion. Jede Seite folgt demselben Aufbau:
 * Kopfzeile (Zurück, Titel) / Karten mit klaren Titeln / Fußzeile (Zurücksetzen, Status, Fertig).
 * ESC bzw. "Zurück"/"Fertig" öffnet die übergeordnete Seite (Hauptmenü oder "Item-Größen").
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
	private static final int LIST_PER_PAGE = 4;  // Blocker, Angepinnt, Einzelne Items
	private static final int HL_PER_PAGE = 2;    // Highlighter
	private static final Function<Float, String> SCALE = v -> String.format(Locale.ROOT, "x%.2f", v);

	private final Screen parent;
	private final Page page;

	private int listPage = 0;
	private int selectedHl = -1;
	private boolean showRgb = false;
	private String status = "";
	private String lastStatus = "";
	private long statusAt = 0;
	private long resetArmedAt = 0;
	private String itemFieldText = "";
	private String hlFieldText = "";
	private Button resetBtn;
	private IntSupplier swatchCurrent = () -> 0;
	private final List<int[]> swatchRects = new ArrayList<>(); // x, y, size, rgb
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

		this.addRenderableOnly((g, mx, my, dt) -> drawPanel(g, mx, my));

		addRenderableWidget(Button.builder(Component.literal("<  Zurück"), b -> onClose())
				.bounds(cx, py + 5, 70, 20).build());

		Config c = Config.get();
		switch (page) {
			case GROUND -> buildGround(c);
			case SIZES -> buildSizes(c);
			case OVERRIDES -> buildOverrides(c);
			case BLOCKER -> buildBlocker(c);
			case HIGHLIGHT -> buildHighlight(c);
			case INVENTORY -> buildInventory(c);
			case LOOK -> buildLook(c);
		}

		// Fußzeile: Zurücksetzen (nur diese Kategorie, mit Bestätigung) und Fertig
		resetBtn = Button.builder(Component.literal("Zurücksetzen"), b -> {
			long now = Theme.ms();
			if (resetArmedAt != 0 && now - resetArmedAt < 3000) {
				resetPage();
				resetArmedAt = 0;
				selectedHl = -1;
				listPage = 0;
				status = "Zurückgesetzt";
				rebuildWidgets();
			} else {
				resetArmedAt = now;
				b.setMessage(Component.literal("Sicher?"));
			}
		}).bounds(cx, py + ph - 26, 100, 20).build();
		addRenderableWidget(resetBtn);
		addRenderableWidget(Button.builder(Component.literal("Fertig"), b -> onClose())
				.bounds(cx + cw - 100, py + ph - 26, 100, 20).build());
	}

	/** Setzt nur die Werte dieser Seite auf die Standardwerte zurück. */
	private void resetPage() {
		Config c = Config.get();
		Config d = new Config();
		switch (page) {
			case GROUND -> { c.groundEnabled = d.groundEnabled; c.spinSpeed = d.spinSpeed; c.bobSpeed = d.bobSpeed; c.tiltDegrees = d.tiltDegrees; }
			case SIZES -> { c.droppedItemScale = d.droppedItemScale; c.mainHandScale = d.mainHandScale; c.offHandScale = d.offHandScale; c.itemOverrides.clear(); }
			case OVERRIDES -> c.itemOverrides.clear();
			case BLOCKER -> { c.blockerEnabled = d.blockerEnabled; c.blockMode = d.blockMode; c.blockedItems.clear(); }
			case HIGHLIGHT -> { c.highlighterEnabled = d.highlighterEnabled; c.highlights.clear(); }
			case INVENTORY -> { c.summaryEnabled = d.summaryEnabled; c.pinnedPanelEnabled = d.pinnedPanelEnabled; c.pinnedItems.clear(); }
			case LOOK -> {
				c.accentR = d.accentR; c.accentG = d.accentG; c.accentB = d.accentB;
				c.style = d.style; c.guiOpacity = d.guiOpacity;
				c.hudEnabled = d.hudEnabled; c.hudCorner = d.hudCorner; c.hudOpacity = d.hudOpacity;
			}
		}
	}

	// ================================================================== BODEN-ITEMS
	private void buildGround(Config c) {
		int lx = cx, rx = cx + colW + 8;
		toggle(lx, y0, colW, "Boden-Tweaks", () -> c.groundEnabled, v -> c.groundEnabled = v);
		slider(lx, y0 + ROW, colW, "Drehen", 0f, 4f, 0.1f, c.spinSpeed, v -> c.spinSpeed = v,
				v -> v <= 0.01f ? "steht" : String.format(Locale.ROOT, "x%.1f", v));
		slider(lx, y0 + ROW * 2, colW, "Schweben", 0f, 4f, 0.1f, c.bobSpeed, v -> c.bobSpeed = v,
				v -> v <= 0.01f ? "aus" : String.format(Locale.ROOT, "x%.1f", v));

		slider(rx, y0, colW, "Liegen", 0f, 90f, 5f, c.tiltDegrees, v -> c.tiltDegrees = v,
				v -> v <= 0.5f ? "stehend" : v >= 89.5f ? "flach" : String.format(Locale.ROOT, "%.0f Grad", v));
	}

	// ================================================================== ITEM-GRÖSSEN
	private void buildSizes(Config c) {
		slider(cx, y0, cw, "Gedroppte Items", 0.25f, 4f, 0.05f, c.droppedItemScale, v -> c.droppedItemScale = v, SCALE);
		slider(cx, y0 + ROW, cw, "Mainhand (Ego-Ansicht)", 0.25f, 3f, 0.05f, c.mainHandScale, v -> c.mainHandScale = v, SCALE);
		slider(cx, y0 + ROW * 2, cw, "Offhand (Ego-Ansicht)", 0.25f, 3f, 0.05f, c.offHandScale, v -> c.offHandScale = v, SCALE);
		addRenderableWidget(Button.builder(Component.literal("Einzelne Items anpassen (" + c.itemOverrides.size() + ")  >"),
				b -> ScreenCompat.open(new SettingsScreen(this, Page.OVERRIDES))).bounds(cx, y0 + 104, cw, 20).build());
	}

	// ================================================================== EINZELNE ITEMS (Unterseite)
	private void buildOverrides(Config c) {
		int lx = cx, rx = cx + colW + 8;
		addRenderableWidget(Button.builder(Component.literal("Item in Hand hinzufügen"), b -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player == null) return;
			ItemStack s = mc.player.getMainHandItem();
			if (s.isEmpty()) { status = "Deine Hand ist leer"; return; }
			addOverride(DropBlocker.idOf(s));
		}).bounds(lx, y0, colW, 20).build());
		idField(rx, y0, colW, true, id -> addOverride(id));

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
			slider(sx, ry, sw, "", 0.1f, 4f, 0.05f, o.scale, v -> o.scale = v, SCALE);
			addRenderableWidget(Button.builder(Component.literal("X"), b -> { list.remove(fi); rebuildWidgets(); })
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
		listPage = (c.itemOverrides.size() - 1) / LIST_PER_PAGE;
		status = "Hinzugefügt: " + shortId(id);
		rebuildWidgets();
	}

	// ================================================================== BLOCKER / INVENTAR
	private void buildBlocker(Config c) {
		int lx = cx, rx = cx + colW + 8;
		toggle(lx, y0, colW, "Drop-Blocker", () -> c.blockerEnabled, v -> c.blockerEnabled = v);
		cycle(rx, y0, colW, "Modus", Config.BlockMode.values(), () -> c.blockMode, v -> c.blockMode = v, e -> e.label);
		buildIdList(c.blockedItems, y0 + ROW);
	}

	private void buildInventory(Config c) {
		int lx = cx, rx = cx + colW + 8;
		toggle(lx, y0, colW, "Übersicht (links)", () -> c.summaryEnabled, v -> c.summaryEnabled = v);
		toggle(rx, y0, colW, "Angepinnt (rechts)", () -> c.pinnedPanelEnabled, v -> c.pinnedPanelEnabled = v);
		buildIdList(c.pinnedItems, y0 + ROW);
	}

	/** Gemeinsame Item-Liste: [Item in Hand] [ID eingeben +] und darunter die Einträge mit X. */
	private void buildIdList(List<String> list, int rowY) {
		int lx = cx, rx = cx + colW + 8;
		addRenderableWidget(Button.builder(Component.literal("Item in Hand hinzufügen"), b -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player == null) return;
			ItemStack s = mc.player.getMainHandItem();
			if (s.isEmpty()) { status = "Deine Hand ist leer"; return; }
			addId(list, DropBlocker.idOf(s));
		}).bounds(lx, rowY, colW, 20).build());
		idField(rx, rowY, colW, false, id -> addId(list, id));

		int pages = Math.max(1, (list.size() + LIST_PER_PAGE - 1) / LIST_PER_PAGE);
		listPage = Math.min(listPage, pages - 1);
		for (int i = 0; i < LIST_PER_PAGE; i++) {
			int idx = listPage * LIST_PER_PAGE + i;
			if (idx >= list.size()) break;
			final int fi = idx;
			addRenderableWidget(Button.builder(Component.literal("X"), b -> { list.remove(fi); rebuildWidgets(); })
					.bounds(cx + cw - 20, y0 + 62 + i * 22, 20, 20).build());
		}
		pageButtons(y0 + 62 + LIST_PER_PAGE * 22 + 4, pages, cx);
	}

	private void addId(List<String> list, String id) {
		if (!list.contains(id)) list.add(id);
		status = "Hinzugefügt: " + shortId(id);
		rebuildWidgets();
	}

	/** Eingabefeld für eine Item-ID mit "+"-Knopf. */
	private void idField(int x, int y, int w, boolean forOverrides, Consumer<String> onAdd) {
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
		toggle(lx, y0, colW, "Highlighter", () -> c.highlighterEnabled, v -> c.highlighterEnabled = v);
		addRenderableWidget(Button.builder(Component.literal("Item in Hand"), b -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player == null) return;
			ItemStack s = mc.player.getMainHandItem();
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

		// Liste: Zeile anklicken = bearbeiten; rechts AN/AUS und X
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
				b.setMessage(Component.literal(e.enabled ? "AN" : "AUS"));
			}).bounds(cx + cw - 66, ry, 40, 18).build());
			addRenderableWidget(Button.builder(Component.literal("X"), b -> {
				list.remove(fi);
				selectedHl = -1;
				rebuildWidgets();
			}).bounds(cx + cw - 22, ry, 22, 18).build());
		}
		pageButtons(y0 + 102, pages, cx);

		// Editor für den gewählten Eintrag: Farbfelder + Deckkraft (+ optional RGB)
		if (selectedHl >= 0 && selectedHl < list.size()) {
			HighlightEntry e = list.get(selectedHl);
			swatchCurrent = () -> (e.r << 16) | (e.g << 8) | e.b;
			swatches(cx, y0 + 128, 14, 3, PALETTE_HL, p -> { e.r = p[0]; e.g = p[1]; e.b = p[2]; });
			slider(lx, y0 + 150, colW, "Deckkraft", 0, 255, 5f, e.a, v -> e.a = Math.round(v), v -> Math.round(v * 100f / 255f) + " %");
			addRenderableWidget(Button.builder(Component.literal("Eigene Farbe: " + (showRgb ? "AN" : "AUS")), b -> {
				showRgb = !showRgb;
				rebuildWidgets();
			}).bounds(rx, y0 + 150, colW, 20).build());
			if (showRgb) {
				int w3 = (cw - 8) / 3;
				slider(cx, y0 + 174, w3, "R", 0, 255, 1f, e.r, v -> e.r = Math.round(v), v -> String.valueOf(Math.round(v)));
				slider(cx + w3 + 4, y0 + 174, w3, "G", 0, 255, 1f, e.g, v -> e.g = Math.round(v), v -> String.valueOf(Math.round(v)));
				slider(cx + (w3 + 4) * 2, y0 + 174, w3, "B", 0, 255, 1f, e.b, v -> e.b = Math.round(v), v -> String.valueOf(Math.round(v)));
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
		selectedHl = list.size() - 1;
		listPage = selectedHl / HL_PER_PAGE;
		status = "Hinzugefügt: " + shortId(target);
		rebuildWidgets();
	}

	// ================================================================== LOOK
	private void buildLook(Config c) {
		int lx = cx, rx = cx + colW + 8;
		int size = Math.max(12, Math.min(20, (colW - 6 * 4) / 7));
		swatchCurrent = () -> (c.accentR << 16) | (c.accentG << 8) | c.accentB;
		swatches(lx, y0, size, 4, PALETTE_ACCENT, p -> { c.accentR = p[0]; c.accentG = p[1]; c.accentB = p[2]; });
		slider(lx, y0 + 28, colW, "Rot", 0, 255, 1f, c.accentR, v -> c.accentR = Math.round(v), v -> String.valueOf(Math.round(v)));
		slider(lx, y0 + 52, colW, "Grün", 0, 255, 1f, c.accentG, v -> c.accentG = Math.round(v), v -> String.valueOf(Math.round(v)));
		slider(lx, y0 + 76, colW, "Blau", 0, 255, 1f, c.accentB, v -> c.accentB = Math.round(v), v -> String.valueOf(Math.round(v)));

		cycle(rx, y0, colW, "Stil", Config.Style.values(), () -> c.style, v -> c.style = v, e -> e.label);
		slider(rx, y0 + ROW, colW, "GUI-Deckkraft", 0.05f, 1f, 0.05f, c.guiOpacity, v -> c.guiOpacity = v, v -> Math.round(v * 100) + " %");
		toggle(rx, y0 + ROW * 2, colW, "HUD anzeigen", () -> c.hudEnabled, v -> c.hudEnabled = v);
		cycle(rx, y0 + ROW * 3, colW, "HUD-Ecke", Config.Corner.values(), () -> c.hudCorner, v -> c.hudCorner = v, e -> e.label);
		slider(rx, y0 + ROW * 4, colW, "HUD-Deckkraft", 0f, 1f, 0.05f, c.hudOpacity, v -> c.hudOpacity = v, v -> Math.round(v * 100) + " %");
	}

	/** Reihe anklickbarer Farbfelder (unsichtbare Buttons; gezeichnet wird in drawPanel). */
	private void swatches(int x, int y, int size, int gap, int[][] pal, Consumer<int[]> pick) {
		for (int i = 0; i < pal.length; i++) {
			final int[] col = pal[i];
			int sx = x + i * (size + gap);
			Button b = Button.builder(Component.empty(), bt -> { pick.accept(col); rebuildWidgets(); })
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
				Theme.card(g, rx - 3, y0 - 14, colW + 6, 37, "AUSRICHTUNG");
				g.text(this.font, "0 = stehend wie Vanilla,", rx, y0 + 30, Theme.DIM, false);
				g.text(this.font, "90 = flach auf dem Boden.", rx, y0 + 41, Theme.DIM, false);
				g.text(this.font, "Tempo x1.0 = wie Vanilla. Nur Optik: Hitbox und Aufheben bleiben.", cx, y0 + 80, Theme.DIM, false);
			}
			case SIZES -> {
				Theme.card(g, cx - 3, y0 - 14, cw + 6, 85, "GRÖSSEN");
				Theme.card(g, cx - 3, y0 + 90, cw + 6, 37, "AUSNAHMEN");
				g.text(this.font, "x1.00 = Original. Gedroppt: nur Optik, Hitbox bleibt gleich.", cx, y0 + 134, Theme.DIM, false);
				g.text(this.font, "Hand-Größen wirken nur in der Ego-Ansicht.", cx, y0 + 145, Theme.DIM, false);
			}
			case OVERRIDES -> {
				Theme.card(g, cx - 3, y0 + 24, cw + 6, 105, "EINZELNE ITEMS (" + c.itemOverrides.size() + ")");
				drawOverrideRows(g, c);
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
			case LOOK -> {
				Theme.card(g, lx - 3, y0 - 14, colW + 6, 113, "AKZENTFARBE");
				Theme.card(g, rx - 3, y0 - 14, colW + 6, 133, "STIL & HUD");
				Theme.panel(g, lx, y0 + 104, colW, 34, c.hudOpacity);
				g.text(this.font, "Vorschau", lx + 5, y0 + 109, c.accent(), true);
				g.text(this.font, "Gedroppt x1.00 | Hand x1.00", lx + 5, y0 + 121, Theme.TXT, false);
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

	private void toggle(int x, int y, int w, String label, Supplier<Boolean> get, Consumer<Boolean> set) {
		addRenderableWidget(Button.builder(Component.literal(label + ": " + (get.get() ? "AN" : "AUS")), b -> {
			boolean n = !get.get();
			set.accept(n);
			b.setMessage(Component.literal(label + ": " + (n ? "AN" : "AUS")));
		}).bounds(x, y, w, 20).build());
	}

	private <E extends Enum<E>> void cycle(int x, int y, int w, String label, E[] values, Supplier<E> get, Consumer<E> set, Function<E, String> name) {
		addRenderableWidget(Button.builder(Component.literal(label + ": " + name.apply(get.get())), b -> {
			int cur = Math.max(0, Arrays.asList(values).indexOf(get.get()));
			E n = values[(cur + 1) % values.length];
			set.accept(n);
			b.setMessage(Component.literal(label + ": " + name.apply(n)));
		}).bounds(x, y, w, 20).build());
	}

	/** Slider mit direkter Wertanzeige; rastet in {@code step}-Schritten ein (so ist z. B. exakt 1.00 erreichbar). */
	private void slider(int x, int y, int w, String label, float min, float max, float step, float cur,
						Consumer<Float> set, Function<Float, String> display) {
		addRenderableWidget(new Slider(x, y, w, 20, label, min, max, step, cur, set, display));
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
