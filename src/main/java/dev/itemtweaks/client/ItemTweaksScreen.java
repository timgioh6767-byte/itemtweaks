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
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Zentrale GUI (Taste O). Tabs: Items, Blocker, Highlight, Inventar, Look.
 * Aufbau: Header (Logo, Titel, Status-Chips) / Tab-Leiste mit gleitendem Indikator /
 * Inhalt in Karten mit Titeln / Footer. Alle Elemente sind Standard-Widgets; Optik und Animation
 * entstehen im Hintergrund (Theme), dadurch bleibt die Bedienung vertraut und robust.
 */
public class ItemTweaksScreen extends Screen {
	private static final int ROW = 24;
	private static final int[][] PALETTE = {
			{79, 195, 247}, {102, 187, 106}, {255, 112, 67}, {171, 71, 188}, {255, 213, 79}, {236, 64, 122}, {255, 255, 255}
	};
	private static final String[] TABS = {"Items", "Blocker", "Highlight", "Inventar", "Look"};
	private static final Config.Billboard[] GLOBAL_BILLBOARD = {Config.Billboard.OFF, Config.Billboard.YAW, Config.Billboard.FULL};
	private static final Config.Billboard[] ITEM_BILLBOARD = Config.Billboard.values();
	private static final int OV_PER_PAGE = 3;   // Pro-Item-Liste
	private static final int LIST_PER_PAGE = 3; // Blocker / Angepinnt
	private static final int HL_PER_PAGE = 2;   // Highlighter-Liste

	private int tab = 0;
	private int itemsView = 0;      // 0 = Allgemein, 1 = Pro-Item-Größen
	private int listPage = 0;
	private int paletteIdx = 0;
	private int selectedHl = -1;
	private String status = "";
	private String itemFieldText = "";
	private String hlFieldText = "";
	private String ovFieldText = "";

	// Animation / Cache
	private float indX = -1f;
	private String lastStatus = "";
	private long statusAt = 0;
	private final Map<String, ItemStack> iconCache = new HashMap<>();

	private int px, py, pw, ph, cx, cw, colW, y0, tw;

	public ItemTweaksScreen() {
		super(Component.literal("Item Tweaks"));
	}

	@Override
	public boolean isPauseScreen() { return false; }

	@Override
	public void removed() {
		Config.save();
		super.removed();
	}

	@Override
	protected void init() {
		Config c = Config.get();
		pw = Math.min(this.width - 16, 400);
		ph = Math.min(this.height - 16, 276);
		px = (this.width - pw) / 2;
		py = (this.height - ph) / 2;
		cx = px + 10;
		cw = pw - 20;
		colW = (cw - 8) / 2;
		y0 = py + 62;
		tw = cw / TABS.length;
		iconCache.clear();

		// 1) Hintergrund (Panel, Header, Karten, Listen) - liegt hinter allen Widgets
		this.addRenderableOnly((g, mx, my, dt) -> drawPanel(g, mx, my));

		// 2) Tab-Leiste (Standard-Buttons, aktiver Tab farbig + fett)
		int accRgb = c.accent() & 0xFFFFFF;
		for (int i = 0; i < TABS.length; i++) {
			final int idx = i;
			Component label = i == tab
					? Component.literal(TABS[i]).withStyle(Style.EMPTY.withColor(TextColor.fromRgb(accRgb)).withBold(true))
					: Component.literal(TABS[i]);
			addRenderableWidget(Button.builder(label, b -> {
				tab = idx; itemsView = 0; listPage = 0; status = ""; itemFieldText = ""; selectedHl = -1; rebuildWidgets();
			}).bounds(cx + i * tw, py + 24, tw - 2, 20).build());
		}
		// 3) Tab-Icons liegen über den Tab-Buttons (nur wenn genug Platz ist)
		if (tw >= 70) this.addRenderableOnly((g, mx, my, dt) -> drawTabIcons(g));

		switch (tab) {
			case 0 -> { if (itemsView == 0) buildItems(c); else buildOverrides(c); }
			case 1 -> buildBlocker(c);
			case 2 -> buildHighlight(c);
			case 3 -> buildInventory(c);
			case 4 -> buildLook(c);
		}

		addRenderableWidget(Button.builder(Component.literal("Zurücksetzen"), b -> { Config.reset(); selectedHl = -1; itemsView = 0; rebuildWidgets(); })
				.bounds(cx, py + ph - 26, 110, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Fertig"), b -> onClose())
				.bounds(cx + cw - 110, py + ph - 26, 110, 20).build());
	}

	// ================================================================== Tab 0: Items (Allgemein)
	private void buildItems(Config c) {
		int lx = cx, rx = cx + colW + 8;
		// Karte "ANIMATION"
		toggle(lx, y0, colW, "Boden-Tweaks", () -> c.groundEnabled, v -> c.groundEnabled = v);
		cycle(lx, y0 + ROW, colW, "Drehung", Config.SpinMode.values(), () -> c.spinMode, v -> c.spinMode = v, e -> e.label);
		slider(lx, y0 + ROW * 2, colW, "Dreh-Tempo", -4f, 4f, c.spinSpeed, v -> c.spinSpeed = v, "%.2f");
		cycle(lx, y0 + ROW * 3, colW, "Schweben", Config.BobMode.values(), () -> c.bobMode, v -> c.bobMode = v, e -> e.label);
		slider(lx, y0 + ROW * 4, colW, "Schwebe-Tempo", 0f, 4f, c.bobSpeed, v -> c.bobSpeed = v, "%.2f");
		slider(lx, y0 + ROW * 5, colW, "Neigung (Liegen)", 0f, 90f, c.tiltDegrees, v -> c.tiltDegrees = v, "%.0f Grad");

		// Karte "GRÖSSE & AUSRICHTUNG"
		slider(rx, y0, colW, "Standard-Größe", 0.25f, 4f, c.droppedItemScale, v -> c.droppedItemScale = v, "x%.2f");
		slider(rx, y0 + ROW, colW, "Liege-Höhe", -0.6f, 0.4f, c.lieOffset, v -> c.lieOffset = v, "%.2f");
		cycle(rx, y0 + ROW * 2, colW, "Zum Spieler", GLOBAL_BILLBOARD, () -> c.billboard, v -> c.billboard = v, e -> e.label);

		// Karte "HÄNDE (EGO)" + Pro-Item
		slider(rx, y0 + 91, colW, "Mainhand: Größe", 0.25f, 3f, c.mainHandScale, v -> c.mainHandScale = v, "x%.2f");
		slider(rx, y0 + 115, colW, "Offhand: Größe", 0.25f, 3f, c.offHandScale, v -> c.offHandScale = v, "x%.2f");
		addRenderableWidget(Button.builder(Component.literal("Pro-Item-Größen (" + c.itemOverrides.size() + ")  >"), b -> {
			itemsView = 1; listPage = 0; status = ""; rebuildWidgets();
		}).bounds(rx, y0 + 139, colW, 20).build());
	}

	// ================================================================== Tab 0: Items (Pro Item)
	private void buildOverrides(Config c) {
		int lx = cx, rx = cx + colW + 8;
		addRenderableWidget(Button.builder(Component.literal("<  Zurück"), b -> { itemsView = 0; listPage = 0; status = ""; rebuildWidgets(); })
				.bounds(lx, y0, colW, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Item in Hand hinzufügen"), b -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player == null) return;
			ItemStack s = mc.player.getMainHandItem();
			if (s.isEmpty()) { status = "Deine Hand ist leer"; return; }
			addOverride(DropBlocker.idOf(s));
		}).bounds(rx, y0, colW, 20).build());

		EditBox box = new EditBox(this.font, cx, y0 + ROW, cw - 24, 20, Component.literal("Item-ID"));
		box.setMaxLength(100);
		box.setHint(Component.literal("minecraft:diamond"));
		box.setValue(ovFieldText);
		box.setResponder(s -> ovFieldText = s);
		addRenderableWidget(box);
		addRenderableWidget(Button.builder(Component.literal("+"), b -> {
			Identifier id = Identifier.tryParse(ovFieldText.trim().toLowerCase(Locale.ROOT));
			if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) { status = "Unbekannte Item-ID"; return; }
			ovFieldText = "";
			addOverride(id.toString());
		}).bounds(cx + cw - 20, y0 + ROW, 20, 20).build());

		List<ItemOverride> list = c.itemOverrides;
		int pages = Math.max(1, (list.size() + OV_PER_PAGE - 1) / OV_PER_PAGE);
		listPage = Math.min(listPage, pages - 1);
		int xs = cx + cw - 200;
		for (int i = 0; i < OV_PER_PAGE; i++) {
			int idx = listPage * OV_PER_PAGE + i;
			if (idx >= list.size()) break;
			final int fi = idx;
			ItemOverride o = list.get(idx);
			int ry = y0 + 62 + i * 22;
			slider(xs, ry, 110, "", 0.1f, 4f, o.scale, v -> o.scale = v, "x%.2f");
			addRenderableWidget(Button.builder(Component.literal(o.billboard.label), b -> {
				int cur = Arrays.asList(ITEM_BILLBOARD).indexOf(o.billboard);
				o.billboard = ITEM_BILLBOARD[(cur + 1) % ITEM_BILLBOARD.length];
				b.setMessage(Component.literal(o.billboard.label));
			}).bounds(xs + 114, ry, 62, 20).build());
			addRenderableWidget(Button.builder(Component.literal("X"), b -> { list.remove(fi); rebuildWidgets(); })
					.bounds(xs + 180, ry, 20, 20).build());
		}
		pageButtons(y0 + 62 + OV_PER_PAGE * 22 + 4, pages, cx);
	}

	private void addOverride(String id) {
		Config c = Config.get();
		if (c.findOverride(id) != null) { status = "Schon vorhanden"; return; }
		ItemOverride o = new ItemOverride();
		o.id = id;
		c.itemOverrides.add(o);
		listPage = (c.itemOverrides.size() - 1) / OV_PER_PAGE;
		status = "Hinzugefügt: " + id;
		rebuildWidgets();
	}

	// ================================================================== Tab 1: Blocker
	private void buildBlocker(Config c) {
		int lx = cx, rx = cx + colW + 8;
		toggle(lx, y0, colW, "Drop-Blocker", () -> c.blockerEnabled, v -> c.blockerEnabled = v);
		cycle(rx, y0, colW, "Modus", Config.BlockMode.values(), () -> c.blockMode, v -> c.blockMode = v, e -> e.label);
		buildIdList(c.blockedItems, y0 + ROW);
	}

	// ================================================================== Tab 3: Inventar
	private void buildInventory(Config c) {
		int lx = cx, rx = cx + colW + 8;
		toggle(lx, y0, colW, "Übersicht (links)", () -> c.summaryEnabled, v -> c.summaryEnabled = v);
		toggle(rx, y0, colW, "Angepinnt (rechts)", () -> c.pinnedPanelEnabled, v -> c.pinnedPanelEnabled = v);
		buildIdList(c.pinnedItems, y0 + ROW);
	}

	/** Gemeinsame Item-Listenverwaltung für Blocker und Angepinnt (Zeilen ab rowY + 38). */
	private void buildIdList(List<String> list, int rowY) {
		int lx = cx, rx = cx + colW + 8;
		addRenderableWidget(Button.builder(Component.literal("Item in Hand hinzufügen"), b -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player == null) return;
			ItemStack s = mc.player.getMainHandItem();
			if (s.isEmpty()) { status = "Deine Hand ist leer"; return; }
			addId(list, DropBlocker.idOf(s));
		}).bounds(lx, rowY, colW, 20).build());

		EditBox box = new EditBox(this.font, rx, rowY, colW - 24, 20, Component.literal("Item-ID"));
		box.setMaxLength(100);
		box.setHint(Component.literal("minecraft:diamond"));
		box.setValue(itemFieldText);
		box.setResponder(s -> itemFieldText = s);
		addRenderableWidget(box);
		addRenderableWidget(Button.builder(Component.literal("+"), b -> {
			Identifier id = Identifier.tryParse(itemFieldText.trim().toLowerCase(Locale.ROOT));
			if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) { status = "Unbekannte Item-ID"; return; }
			itemFieldText = "";
			addId(list, id.toString());
		}).bounds(rx + colW - 20, rowY, 20, 20).build());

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
		status = "Hinzugefügt: " + id;
		rebuildWidgets();
	}

	// ================================================================== Tab 2: Highlight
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
		box.setHint(Component.literal("minecraft:diamond  oder  #minecraft:logs"));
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

		List<HighlightEntry> list = c.highlights;
		int pages = Math.max(1, (list.size() + HL_PER_PAGE - 1) / HL_PER_PAGE);
		listPage = Math.min(listPage, pages - 1);
		for (int i = 0; i < HL_PER_PAGE; i++) {
			int idx = listPage * HL_PER_PAGE + i;
			if (idx >= list.size()) break;
			final int fi = idx;
			HighlightEntry e = list.get(idx);
			int ry = y0 + 58 + i * 20;
			addRenderableWidget(Button.builder(Component.literal(e.enabled ? "AN" : "AUS"), b -> {
				e.enabled = !e.enabled;
				b.setMessage(Component.literal(e.enabled ? "AN" : "AUS"));
			}).bounds(cx + cw - 104, ry, 38, 18).build());
			addRenderableWidget(Button.builder(Component.literal("Farbe"), b -> { selectedHl = fi; rebuildWidgets(); })
					.bounds(cx + cw - 64, ry, 40, 18).build());
			addRenderableWidget(Button.builder(Component.literal("X"), b -> {
				list.remove(fi);
				selectedHl = -1;
				rebuildWidgets();
			}).bounds(cx + cw - 20, ry, 20, 18).build());
		}
		pageButtons(y0 + 102, pages, cx);

		if (selectedHl >= 0 && selectedHl < list.size()) {
			HighlightEntry e = list.get(selectedHl);
			int ey = y0 + 126;
			slider(lx, ey, colW, "Rot", 0, 255, e.r, v -> e.r = Math.round(v), "%.0f");
			slider(rx, ey, colW, "Grün", 0, 255, e.g, v -> e.g = Math.round(v), "%.0f");
			slider(lx, ey + 22, colW, "Blau", 0, 255, e.b, v -> e.b = Math.round(v), "%.0f");
			slider(rx, ey + 22, colW, "Deckkraft (Alpha)", 0, 255, e.a, v -> e.a = Math.round(v), "%.0f");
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
		status = "Hinzugefügt: " + target;
		rebuildWidgets();
	}

	// ================================================================== Tab 4: Look
	private void buildLook(Config c) {
		int lx = cx, rx = cx + colW + 8;
		slider(lx, y0, colW, "Rot", 0, 255, c.accentR, v -> c.accentR = Math.round(v), "%.0f");
		slider(lx, y0 + ROW, colW, "Grün", 0, 255, c.accentG, v -> c.accentG = Math.round(v), "%.0f");
		slider(lx, y0 + ROW * 2, colW, "Blau", 0, 255, c.accentB, v -> c.accentB = Math.round(v), "%.0f");
		addRenderableWidget(Button.builder(Component.literal("Farb-Preset"), b -> {
			int[] p = PALETTE[paletteIdx++ % PALETTE.length];
			c.accentR = p[0]; c.accentG = p[1]; c.accentB = p[2];
			rebuildWidgets();
		}).bounds(lx, y0 + ROW * 3, colW, 20).build());

		cycle(rx, y0, colW, "Stil", Config.Style.values(), () -> c.style, v -> c.style = v, e -> e.label);
		slider(rx, y0 + ROW, colW, "GUI-Deckkraft", 0.05f, 1f, c.guiOpacity, v -> c.guiOpacity = v, "%.2f");
		toggle(rx, y0 + ROW * 2, colW, "HUD anzeigen", () -> c.hudEnabled, v -> c.hudEnabled = v);
		cycle(rx, y0 + ROW * 3, colW, "HUD-Ecke", Config.Corner.values(), () -> c.hudCorner, v -> c.hudCorner = v, e -> e.label);
		slider(rx, y0 + ROW * 4, colW, "HUD-Deckkraft", 0f, 1f, c.hudOpacity, v -> c.hudOpacity = v, "%.2f");
	}

	// ================================================================== Zeichnen
	private void drawPanel(GuiGraphicsExtractor g, int mx, int my) {
		Config c = Config.get();
		long now = Theme.ms();
		int acc = c.accent();

		Theme.panel(g, px, py, pw, ph, c.guiOpacity);
		drawHeader(g, c, now);

		// Gleitender Tab-Indikator (läuft weich zum aktiven Tab)
		float target = cx + tab * tw;
		if (indX < 0) indX = target;
		indX += (target - indX) * 0.25f;
		int ix = Math.round(indX);
		g.fill(ix, py + 45, ix + tw - 2, py + 47, acc);
		g.fill(ix, py + 47, ix + tw - 2, py + 49, Theme.alpha(acc, 0x30));
		if (my >= py + 24 && my < py + 44 && mx >= cx && mx < cx + tw * TABS.length) {
			int h = (mx - cx) / tw;
			if (h != tab) g.fill(cx + h * tw, py + 45, cx + h * tw + tw - 2, py + 46, Theme.alpha(acc, 0x70));
		}

		drawContent(g, c);

		// Footer: Trennlinie + Status (blendet nach 4 s aus) bzw. Hinweis
		g.fill(px + 8, py + ph - 30, px + pw - 8, py + ph - 29, Theme.alpha(acc, 0x30));
		if (!status.equals(lastStatus)) { lastStatus = status; statusAt = now; }
		long age = now - statusAt;
		int footW = cw - 110 - 120 - 8;
		if (!status.isEmpty() && age < 4500) {
			int a = age < 3500 ? 255 : (int) (255 * (4500 - age) / 1000.0);
			g.text(this.font, fit(status, footW), cx + 120, py + ph - 20, Theme.alpha(acc, a), false);
		} else {
			g.text(this.font, "Esc = schließen", cx + 120, py + ph - 20, Theme.DIM, false);
		}
	}

	private void drawHeader(GuiGraphicsExtractor g, Config c, long now) {
		int acc = c.accent();
		Theme.gradientV(g, px + 2, py + 2, pw - 4, 18, Theme.alpha(acc, 0x24), Theme.alpha(acc, 0x00));
		Theme.gem(g, cx + 6, py + 11, acc, now);
		int tx = cx + 18;
		g.text(this.font, "ITEM", tx, py + 7, Theme.TXT, true);
		g.text(this.font, "TWEAKS", tx + this.font.width("ITEM "), py + 7, acc, true);

		// Status-Chips (pulsierender Punkt = aktiv), nur wenn genug Breite da ist
		if (pw >= 330) {
			String[] names = {"Sperre", "Highlight", "Boden"};
			boolean[] on = {c.blockerEnabled, c.highlighterEnabled, c.groundEnabled};
			int x = px + pw - 10;
			int pulse = 170 + (int) (85 * Math.sin(now / 260.0));
			for (int i = 0; i < names.length; i++) {
				int w = this.font.width(names[i]);
				x -= w;
				g.text(this.font, names[i], x, py + 7, on[i] ? Theme.TXT : Theme.OFF, false);
				x -= 7;
				Theme.dot(g, x + 2, py + 11, on[i] ? Theme.alpha(acc, pulse) : Theme.OFF);
				x -= 8;
			}
		}
		g.fill(px + 8, py + 20, px + pw - 8, py + 21, Theme.alpha(acc, 0x50));
		Theme.shimmer(g, px + 8, py + 20, pw - 16, 1);
	}

	private void drawTabIcons(GuiGraphicsExtractor g) {
		int acc = Config.get().accent();
		for (int i = 0; i < TABS.length; i++) {
			Theme.icon(g, i, cx + i * tw + 4, py + 24 + 6, i == tab ? acc : Theme.DIM);
		}
	}

	private void drawContent(GuiGraphicsExtractor g, Config c) {
		int lx = cx, rx = cx + colW + 8;
		switch (tab) {
			case 0 -> {
				if (itemsView == 0) {
					Theme.card(g, lx - 3, y0 - 14, colW + 6, 157, "ANIMATION");
					Theme.card(g, rx - 3, y0 - 14, colW + 6, 85, "GRÖSSE & AUSRICHTUNG");
					Theme.card(g, rx - 3, y0 + 77, colW + 6, 85, "HÄNDE (EGO-ANSICHT)");
					g.text(this.font, "Nur Optik am Boden.", lx, y0 + 148, Theme.DIM, false);
					g.text(this.font, "Hitbox & Aufheben bleiben.", lx, y0 + 159, Theme.DIM, false);
				} else {
					Theme.card(g, cx - 3, y0 + 48, cw + 6, 83, "ITEM");
					int xs = cx + cw - 200;
					g.text(this.font, "GRÖSSE", xs + 2, y0 + 51, Theme.DIM, false);
					g.text(this.font, "BILLBOARD", xs + 116, y0 + 51, Theme.DIM, false);
					drawOverrideRows(g, c);
				}
			}
			case 1 -> {
				Theme.card(g, cx - 3, y0 + 48, cw + 6, 83, "SPERRLISTE (" + c.blockedItems.size() + ")");
				drawIdRows(g, c.blockedItems);
			}
			case 3 -> {
				Theme.card(g, cx - 3, y0 + 48, cw + 6, 83, "ANGEPINNT (" + c.pinnedItems.size() + ")");
				drawIdRows(g, c.pinnedItems);
			}
			case 2 -> drawHighlightContent(g, c);
			case 4 -> {
				Theme.card(g, lx - 3, y0 - 14, colW + 6, 109, "AKZENT");
				Theme.card(g, rx - 3, y0 - 14, colW + 6, 133, "STIL & HUD");
				// Live-Vorschau des HUD-Looks
				Theme.panel(g, lx, y0 + 104, colW, 34, c.hudOpacity);
				g.text(this.font, "Vorschau", lx + 5, y0 + 109, c.accent(), true);
				g.text(this.font, "Gedroppt x1.00 | Hand x1.00", lx + 5, y0 + 121, Theme.TXT, false);
			}
			default -> { }
		}
	}

	private void drawOverrideRows(GuiGraphicsExtractor g, Config c) {
		List<ItemOverride> list = c.itemOverrides;
		int labelW = cw - 204 - 20;
		for (int i = 0; i < OV_PER_PAGE; i++) {
			int idx = listPage * OV_PER_PAGE + i;
			if (idx >= list.size()) break;
			String id = list.get(idx).id;
			int ry = y0 + 62 + i * 22;
			if (i % 2 == 0) g.fill(cx, ry - 1, cx + cw - 204, ry + 21, 0x0CFFFFFF);
			drawIcon(g, id, cx + 2, ry + 2);
			g.text(this.font, fit(shortId(id), labelW), cx + 22, ry + 6, Theme.TXT, false);
		}
		if (list.isEmpty()) g.text(this.font, "Noch leer - ID eingeben oder Item in die Hand nehmen.", cx + 4, y0 + 66, Theme.DIM, false);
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

	private void drawHighlightContent(GuiGraphicsExtractor g, Config c) {
		List<HighlightEntry> list = c.highlights;
		int acc = c.accent();
		Theme.card(g, cx - 3, y0 + 46, cw + 6, 53, "EINTRÄGE (" + list.size() + ")");
		for (int i = 0; i < HL_PER_PAGE; i++) {
			int idx = listPage * HL_PER_PAGE + i;
			if (idx >= list.size()) break;
			HighlightEntry e = list.get(idx);
			int ry = y0 + 58 + i * 20;
			if (i % 2 == 0) g.fill(cx, ry, cx + cw - 108, ry + 18, 0x0CFFFFFF);
			if (idx == selectedHl) g.fill(cx, ry, cx + 2, ry + 18, acc);
			g.fill(cx + 4, ry + 2, cx + 18, ry + 16, 0xFFFFFFFF);
			g.fill(cx + 5, ry + 3, cx + 17, ry + 15, 0xFF000000);
			g.fill(cx + 5, ry + 3, cx + 17, ry + 15, e.argb());
			int tx = cx + 24;
			if (!e.target.startsWith("#")) { drawIcon(g, e.target, cx + 22, ry + 1); tx = cx + 42; }
			g.text(this.font, fit(e.target, cx + cw - 112 - tx), tx, ry + 5, e.enabled ? Theme.TXT : Theme.OFF, false);
		}
		if (list.isEmpty()) g.text(this.font, "Noch leer - ID oder #Tag eingeben oder Item in die Hand nehmen.", cx + 4, y0 + 66, Theme.DIM, false);

		if (selectedHl >= 0 && selectedHl < list.size()) {
			HighlightEntry e = list.get(selectedHl);
			g.text(this.font, fit(e.target + "  " + e.hex(), cw - 52 - 80), cx + 52, y0 + 108, acc, false);
			// Vorschau-Slot: genau so erscheint die Farbe im Inventar
			int sx = cx + cw - 20, sy = y0 + 102;
			g.text(this.font, "Vorschau", sx - 52, y0 + 108, Theme.DIM, false);
			g.fill(sx, sy, sx + 18, sy + 18, 0xFF373737);
			g.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0xFF8B8B8B);
			g.fill(sx + 1, sy + 1, sx + 17, sy + 17, e.argb());
			if (!e.target.startsWith("#")) drawIcon(g, e.target, sx + 1, sy + 1);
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

	private void slider(int x, int y, int w, String label, float min, float max, float cur, Consumer<Float> set, String fmt) {
		addRenderableWidget(new Slider(x, y, w, 20, label, min, max, cur, set, fmt));
	}

	private static class Slider extends AbstractSliderButton {
		private final String label;
		private final float min, max;
		private final Consumer<Float> set;
		private final String fmt;

		Slider(int x, int y, int w, int h, String label, float min, float max, float cur, Consumer<Float> set, String fmt) {
			super(x, y, w, h, Component.empty(), (Math.max(min, Math.min(max, cur)) - min) / (max - min));
			this.label = label; this.min = min; this.max = max; this.set = set; this.fmt = fmt;
			updateMessage();
		}

		private float val() { return (float) (min + (max - min) * this.value); }

		@Override
		protected void updateMessage() {
			if (label == null) return;
			String v = String.format(Locale.ROOT, fmt, val());
			setMessage(Component.literal(label.isEmpty() ? v : label + ": " + v));
		}

		@Override
		protected void applyValue() { set.accept(val()); }
	}
}
