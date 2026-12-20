package dev.itemtweaks.client;

import dev.itemtweaks.config.Config;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Hauptmenü (Taste O): Kachel-Raster mit Suche oben und globalen Aktionen unten.
 * Ein Klick auf eine Karte öffnet eine eigene Einstellungsseite (SettingsScreen); ESC dort führt
 * hierher zurück. Dieser Screen-Objekt bleibt dabei erhalten, daher bleiben Suche und Scroll-Position erhalten.
 *
 * Die Karten sind unsichtbare Standard-Buttons (Alpha 0) über selbst gezeichneten Karten: Klicks,
 * Fokus und Tastatur funktionieren wie gewohnt, ohne dass Maus-Methoden überschrieben werden müssen.
 */
public class HubScreen extends Screen {
	private static final float[] SCALES = {0.8f, 0.9f, 1.0f, 1.1f, 1.2f, 1.3f};
	private static final int TOP_H = 34, BOTTOM_H = 48;
	private static final List<Page> CARDS = Page.cards();

	private String query = "";
	private int scrollRow = 0;
	private long resetArmedAt = 0;

	private Page hoverPage;
	private final Map<Page, Float> hoverAnim = new EnumMap<>(Page.class);
	private final Map<Page, Button> cardButtons = new EnumMap<>(Page.class);
	private Button upBtn, downBtn, resetBtn;

	private int cols, cardW, cardH, gap, visibleRows, gridW, gx, gy;

	public HubScreen() {
		super(Component.literal("Item Tweaks"));
	}

	@Override
	public boolean isPauseScreen() { return false; }

	@Override
	public void removed() {
		Config.save();
		super.removed();
	}

	// ------------------------------------------------------------------ Aufbau
	@Override
	protected void init() {
		Config c = Config.get();
		computeGrid(c);
		cardButtons.clear();

		// 1) Hintergrund: obere/untere Leiste, Karten, leere-Treffer-Hinweis
		this.addRenderableOnly((g, mx, my, dt) -> frame(g, mx, my));

		// 2) Suchleiste (oben, zentriert zwischen Titel und Zähler)
		int sw = Math.max(90, Math.min(240, this.width - 210));
		int sx = Math.max(140, Math.min((this.width - sw) / 2, this.width - 70 - sw));
		EditBox search = new EditBox(this.font, sx, 7, sw, 20, Component.literal("Suche"));
		search.setMaxLength(40);
		search.setHint(Component.literal("Suchen ..."));
		search.setValue(query);
		search.setResponder(s -> { query = s; scrollRow = 0; });
		addRenderableWidget(search);

		// 3) Karten = unsichtbare Buttons
		for (Page p : CARDS) {
			Button b = Button.builder(Component.empty(), x -> ScreenCompat.open(new SettingsScreen(this, p)))
					.bounds(0, 0, cardW, cardH).build();
			b.setAlpha(0f);
			b.visible = false;
			cardButtons.put(p, b);
			addRenderableWidget(b);
		}

		// 4) Scroll-Buttons (nur sichtbar, wenn nicht alle Reihen passen)
		upBtn = Button.builder(Component.literal("^"), b -> scrollRow--).bounds(gx + gridW + 6, gy, 18, 18).build();
		downBtn = Button.builder(Component.literal("v"), b -> scrollRow++).bounds(gx + gridW + 6, gy + 22, 18, 18).build();
		upBtn.visible = false;
		downBtn.visible = false;
		addRenderableWidget(upBtn);
		addRenderableWidget(downBtn);

		// 5) Untere Leiste: Mod an/aus | Design | Scale | Reset
		buildBottomBar(c);

		// 6) Tooltip liegt als Letztes darüber
		this.addRenderableOnly((g, mx, my, dt) -> drawTooltip(g, mx, my));
	}

	private void buildBottomBar(Config c) {
		int[] weights = {96, 136, 84, 84};
		int gapB = 6;
		int total = Math.min(this.width - 24, 520);
		int wsum = 0;
		for (int w : weights) wsum += w;
		int avail = total - gapB * 3;
		int x = (this.width - total) / 2;
		int y = this.height - 40;
		int[] w = new int[4];
		for (int i = 0; i < 4; i++) w[i] = avail * weights[i] / wsum;

		addRenderableWidget(Button.builder(Component.literal("Mod: " + (c.modEnabled ? "AN" : "AUS")), b -> {
			c.modEnabled = !c.modEnabled;
			b.setMessage(Component.literal("Mod: " + (c.modEnabled ? "AN" : "AUS")));
		}).bounds(x, y, w[0], 20).build());
		x += w[0] + gapB;

		addRenderableWidget(Button.builder(Component.literal("Design: " + c.style.label), b -> {
			Config.Style[] v = Config.Style.values();
			c.style = v[(c.style.ordinal() + 1) % v.length];
			b.setMessage(Component.literal("Design: " + c.style.label));
		}).bounds(x, y, w[1], 20).build());
		x += w[1] + gapB;

		addRenderableWidget(Button.builder(Component.literal("Scale: x" + String.format(Locale.ROOT, "%.1f", c.hubScale)), b -> {
			int cur = 0;
			float best = 99f;
			for (int i = 0; i < SCALES.length; i++) {
				float d = Math.abs(SCALES[i] - c.hubScale);
				if (d < best) { best = d; cur = i; }
			}
			c.hubScale = SCALES[(cur + 1) % SCALES.length];
			rebuildWidgets(); // Kartengröße ändert sich -> Raster neu aufbauen
		}).bounds(x, y, w[2], 20).build());
		x += w[2] + gapB;

		resetBtn = Button.builder(Component.literal("Reset"), b -> {
			long now = Theme.ms();
			if (resetArmedAt != 0 && now - resetArmedAt < 3000) {
				Config.reset();
				resetArmedAt = 0;
				rebuildWidgets();
			} else {
				resetArmedAt = now;
				b.setMessage(Component.literal("Sicher?"));
			}
		}).bounds(x, y, w[3], 20).build();
		addRenderableWidget(resetBtn);
	}

	/** Raster nach Fenstergröße und Scale berechnen: bevorzugt 4 Spalten, sonst weniger. */
	private void computeGrid(Config c) {
		float s = c.hubScale;
		gap = Math.max(6, Math.round(10 * s));
		int maxW = Math.round(120 * s);
		int minW = Math.round(72 * s);
		int availW = this.width - 68; // Platz für die Scroll-Buttons am Rand
		cols = 4;
		while (cols > 1 && cols * minW + (cols - 1) * gap > availW) cols--;
		cardW = Math.max(60, Math.min(maxW, (availW - (cols - 1) * gap) / cols));
		cardH = Math.round(cardW * 0.92f);
		int availH = this.height - TOP_H - BOTTOM_H - 16;
		visibleRows = Math.max(1, (availH + gap) / (cardH + gap));
		gridW = cols * cardW + (cols - 1) * gap;
		gx = (this.width - gridW) / 2;
		int rowsNeeded = (CARDS.size() + cols - 1) / cols;
		int shownRows = Math.min(visibleRows, rowsNeeded);
		int gridH = shownRows * cardH + (shownRows - 1) * gap;
		gy = TOP_H + 8 + Math.max(0, (availH - gridH) / 2);
	}

	// ------------------------------------------------------------------ Filter
	private List<Page> filtered() {
		String q = query.trim().toLowerCase(Locale.ROOT);
		List<Page> out = new ArrayList<>();
		for (Page p : CARDS) {
			if (q.isEmpty()
					|| p.flatTitle().toLowerCase(Locale.ROOT).contains(q)
					|| p.desc.toLowerCase(Locale.ROOT).contains(q)
					|| p.keywords.contains(q)) out.add(p);
		}
		return out;
	}

	// ------------------------------------------------------------------ Zeichnen
	private void frame(GuiGraphicsExtractor g, int mx, int my) {
		Config c = Config.get();
		long now = Theme.ms();
		int acc = c.accent();

		List<Page> shown = filtered();
		int totalRows = (shown.size() + cols - 1) / cols;
		int maxScroll = Math.max(0, totalRows - visibleRows);
		scrollRow = Math.max(0, Math.min(maxScroll, scrollRow));

		// Reset-Bestätigung läuft nach 3 s ab
		if (resetArmedAt != 0 && now - resetArmedAt >= 3000) {
			resetArmedAt = 0;
			if (resetBtn != null) resetBtn.setMessage(Component.literal("Reset"));
		}

		// Leisten oben/unten (halbtransparent, Spielwelt scheint durch)
		g.fill(0, 0, this.width, TOP_H, Theme.argb(150, 6, 8, 12));
		g.fill(0, TOP_H - 1, this.width, TOP_H, Theme.alpha(acc, 0x70));
		g.fill(0, this.height - BOTTOM_H, this.width, this.height, Theme.argb(150, 6, 8, 12));
		g.fill(0, this.height - BOTTOM_H, this.width, this.height - BOTTOM_H + 1, Theme.alpha(acc, 0x70));
		Theme.shimmer(g, 0, TOP_H - 1, this.width, 1);

		// Titel + Zähler
		Theme.gem(g, 22, 17, acc, now);
		g.text(this.font, "ITEM", 36, 13, Theme.TXT, true);
		g.text(this.font, "TWEAKS", 36 + this.font.width("ITEM "), 13, acc, true);
		String count = shown.size() + "/" + CARDS.size();
		g.text(this.font, count, this.width - 14 - this.font.width(count), 13, Theme.DIM, false);

		// Karten positionieren + zeichnen
		hoverPage = null;
		for (Page p : CARDS) cardButtons.get(p).visible = false;
		for (int i = 0; i < shown.size(); i++) {
			int row = i / cols, col = i % cols;
			if (row < scrollRow || row >= scrollRow + visibleRows) continue;
			Page p = shown.get(i);
			int inRow = Math.min(cols, shown.size() - row * cols);
			int x = gx + (cols - inRow) * (cardW + gap) / 2 + col * (cardW + gap);
			int y = gy + (row - scrollRow) * (cardH + gap);
			Button b = cardButtons.get(p);
			b.setX(x);
			b.setY(y);
			b.visible = true;
			boolean hover = mx >= x && mx < x + cardW && my >= y && my < y + cardH;
			if (hover) hoverPage = p;
			float h = hoverAnim.getOrDefault(p, 0f);
			h += ((hover ? 1f : 0f) - h) * 0.3f;
			hoverAnim.put(p, h);
			drawCard(g, c, p, x, y, h, now);
		}
		if (shown.isEmpty()) {
			String t = "Keine Treffer für \"" + query + "\"";
			g.text(this.font, t, (this.width - this.font.width(t)) / 2, this.height / 2 - 4, Theme.DIM, false);
		}

		// Scroll-Buttons
		boolean needScroll = maxScroll > 0;
		upBtn.visible = needScroll && scrollRow > 0;
		downBtn.visible = needScroll && scrollRow < maxScroll;
		if (needScroll) {
			upBtn.setX(gx + gridW + 6);
			downBtn.setX(gx + gridW + 6);
			int gridH = visibleRows * cardH + (visibleRows - 1) * gap;
			upBtn.setY(gy);
			downBtn.setY(gy + gridH - 18);
			String sc = (scrollRow + 1) + "/" + (maxScroll + 1);
			g.text(this.font, sc, gx + gridW + 6, gy + gridH / 2 - 4, Theme.DIM, false);
		}

		// Statuszeile (unten, mittig)
		int active = 0;
		for (Page p : CARDS) if (p.active(c)) active++;
		String status = (c.modEnabled ? "Mod aktiv" : "Mod AUS")
				+ "  -  " + active + "/" + CARDS.size() + " Funktionen aktiv"
				+ (hoverPage != null ? "  -  Klick: " + hoverPage.flatTitle() + " öffnen" : "");
		g.text(this.font, fit(status, this.width - 20), (this.width - this.font.width(fit(status, this.width - 20))) / 2,
				this.height - 14, c.modEnabled ? Theme.DIM : 0xFFFF7777, false);
	}

	private void drawCard(GuiGraphicsExtractor g, Config c, Page p, int x, int y, float h, long now) {
		int acc = c.accent();
		int r = Math.max(5, cardW / 14);
		int alpha = Math.min(255, Math.round(70 + 130 * c.guiOpacity) + Math.round(35 * h));
		int body = Theme.alpha(Theme.mix(acc, 0x0B0E14, 0.90f - 0.14f * h), alpha);

		if (h > 0.05f) Theme.roundedOutline(g, x - 1, y - 1, cardW + 2, cardH + 2, r + 1, Theme.alpha(acc, Math.round(0x40 * h)));
		Theme.roundedFill(g, x, y, cardW, cardH, r, body);
		Theme.roundedOutline(g, x, y, cardW, cardH, r, Theme.alpha(Theme.mix(0xFFFFFF, acc, h), Math.round(0x38 + 0x90 * h)));
		g.fill(x + r, y + 1, x + cardW - r, y + 2, 0x14FFFFFF); // feiner Glanz oben

		// Icon + Überschrift als eine Gruppe, vertikal und horizontal zentriert; Icon nur in ganzen Schritten skaliert
		int k = cardW >= 135 ? 3 : (cardW >= 84 ? 2 : 1);
		int iconPx = Theme.ICON_SIZE * k;
		String[] lines = p.title.split("\n");
		int lineH = this.font.lineHeight + 1;
		int groupH = iconPx + 8 + lines.length * lineH;
		int iy = y + Math.max(6, (cardH - groupH) / 2) - Math.round(2 * h);
		int iconColor = Theme.mix(Theme.mix(acc, 0xFFFFFF, 0.12f), 0xFFFFFF, h * 0.5f);
		Theme.icon(g, p.icon(), x + (cardW - iconPx) / 2, iy, k, iconColor);
		int ty = iy + iconPx + 8;
		int txt = Theme.mix(Theme.TXT, 0xFFFFFF, h);
		for (String line : lines) {
			g.text(this.font, line, x + (cardW - this.font.width(line)) / 2, ty, txt, false);
			ty += lineH;
		}

		// Status-Punkt oben rechts (pulsiert, wenn aktiv)
		boolean on = c.modEnabled && p.active(c);
		int pulse = 170 + (int) (85 * Math.sin(now / 260.0));
		Theme.dot(g, x + cardW - r - 2, y + r + 1, on ? Theme.alpha(acc, pulse) : Theme.OFF);
	}

	private void drawTooltip(GuiGraphicsExtractor g, int mx, int my) {
		if (hoverPage == null) return;
		Config c = Config.get();
		int acc = c.accent();
		int maxW = Math.min(170, this.width - 24);
		List<String> lines = wrap(hoverPage.desc, maxW);
		int lh = this.font.lineHeight + 2;
		String title = hoverPage.flatTitle();
		int w = this.font.width(title);
		for (String l : lines) w = Math.max(w, this.font.width(l));
		w += 14;
		int h = 8 + lh + lines.size() * lh + 2;

		// Position: rechts unterhalb des Cursors, bei Platzmangel gespiegelt bzw. nach oben geschoben
		int x = mx + 12, y = my + 14;
		if (x + w > this.width - 4) x = mx - w - 8;
		if (x < 4) x = 4;
		if (y + h > this.height - BOTTOM_H - 2) y = Math.max(TOP_H + 2, my - h - 8);

		Theme.roundedFill(g, x, y, w, h, 4, Theme.argb(238, 10, 12, 18));
		Theme.roundedOutline(g, x, y, w, h, 4, Theme.alpha(acc, 0xB0));
		g.text(this.font, title, x + 7, y + 5, acc, true);
		int ty = y + 5 + lh;
		for (String l : lines) {
			g.text(this.font, l, x + 7, ty, Theme.TXT, false);
			ty += lh;
		}
	}

	private List<String> wrap(String text, int maxW) {
		List<String> out = new ArrayList<>();
		StringBuilder cur = new StringBuilder();
		for (String word : text.split(" ")) {
			String test = cur.length() == 0 ? word : cur + " " + word;
			if (this.font.width(test) > maxW && cur.length() > 0) {
				out.add(cur.toString());
				cur = new StringBuilder(word);
			} else {
				cur = new StringBuilder(test);
			}
		}
		if (cur.length() > 0) out.add(cur.toString());
		return out;
	}

	private String fit(String s, int maxW) {
		if (this.font.width(s) <= maxW) return s;
		String t = s;
		while (t.length() > 1 && this.font.width(t + "..") > maxW) t = t.substring(0, t.length() - 1);
		return t + "..";
	}
}
