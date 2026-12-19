package dev.itemtweaks.client;

import dev.itemtweaks.config.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Design-System der Mod. Alles wird prozedural mit Rechtecken gezeichnet (keine Texturen nötig):
 * Verläufe, abgeschrägte Ecken, Rahmen, Karten, Pixel-Icons und ein animiertes Logo.
 * Vier Stile: Clean Tech (Standard), Vanilla+, Neon, Minimal.
 */
public final class Theme {
	public static final int TXT = 0xFFE6E9EF;   // Haupttext
	public static final int DIM = 0xFF8A91A0;   // Nebentext
	public static final int OFF = 0xFF4A4F5C;   // "aus"-Zustand

	private Theme() {}

	// ------------------------------------------------------------ Farb-Helfer
	public static long ms() { return System.currentTimeMillis(); }

	public static int argb(int a, int r, int g, int b) {
		return (a & 255) << 24 | (r & 255) << 16 | (g & 255) << 8 | (b & 255);
	}

	/** Ersetzt nur den Alpha-Kanal. */
	public static int alpha(int color, int a) {
		return (Math.max(0, Math.min(255, a)) << 24) | (color & 0xFFFFFF);
	}

	/** Mischt zwei RGB-Farben (t=0 -> c1, t=1 -> c2), Ergebnis voll deckend. */
	public static int mix(int c1, int c2, float t) {
		int r = Math.round(((c1 >> 16) & 255) * (1 - t) + ((c2 >> 16) & 255) * t);
		int g = Math.round(((c1 >> 8) & 255) * (1 - t) + ((c2 >> 8) & 255) * t);
		int b = Math.round((c1 & 255) * (1 - t) + (c2 & 255) * t);
		return 0xFF000000 | r << 16 | g << 8 | b;
	}

	private static int lerpArgb(int c1, int c2, float t) {
		int a = Math.round(((c1 >>> 24) & 255) * (1 - t) + ((c2 >>> 24) & 255) * t);
		return (a << 24) | (mix(c1, c2, t) & 0xFFFFFF);
	}

	private static int scale(float op, int a) {
		return Math.round(Math.max(0f, Math.min(1f, op)) * a);
	}

	// ------------------------------------------------------------ Formen
	/** Senkrechter Farbverlauf in 2-px-Streifen; erste/letzte Zeile mit abgeschrägten Ecken. */
	public static void gradientV(GuiGraphicsExtractor g, int x, int y, int w, int h, int top, int bottom) {
		int step = 2;
		for (int i = 0; i < h; i += step) {
			float t = h <= 1 ? 0f : (float) i / (h - 1);
			int inset = (i == 0 || i + step >= h) ? 1 : 0;
			g.fill(x + inset, y + i, x + w - inset, Math.min(y + h, y + i + step), lerpArgb(top, bottom, t));
		}
	}

	public static void notchFill(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
		g.fill(x + 1, y, x + w - 1, y + h, color);
		g.fill(x, y + 1, x + 1, y + h - 1, color);
		g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
	}

	public static void outline(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
		g.fill(x + 1, y, x + w - 1, y + 1, color);
		g.fill(x + 1, y + h - 1, x + w - 1, y + h, color);
		g.fill(x, y + 1, x + 1, y + h - 1, color);
		g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
	}

	/** Wandernder Lichtreflex auf einer Linie/Leiste. */
	public static void shimmer(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		int span = w + 60;
		int pos = (int) ((ms() / 14) % span) - 30;
		for (int k = 0; k < 6; k++) {
			int a = (int) (150 * Math.sin(Math.PI * (k + 0.5) / 6.0));
			int x1 = Math.max(x, x + pos + k * 6);
			int x2 = Math.min(x + w, x + pos + k * 6 + 6);
			if (x2 > x1) g.fill(x1, y, x2, y + h, alpha(0xFFFFFF, a));
		}
	}

	// ------------------------------------------------------------ Panel
	public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, float opacity) {
		Config c = Config.get();
		int acc = c.accent();
		switch (c.style) {
			case MODERN -> { // Clean Tech: dunkles Glas mit Akzent-Tint, feiner Rahmen
				int top = alpha(mix(acc, 0x0E1117, 0.86f), scale(opacity, 245));
				int bot = alpha(0x090B10, scale(opacity, 245));
				gradientV(g, x, y, w, h, top, bot);
				outline(g, x, y, w, h, alpha(acc, scale(opacity, 95)));
				g.fill(x + 2, y, x + w - 2, y + 2, alpha(acc, scale(opacity, 255)));
			}
			case CLASSIC -> { // Vanilla+: Stein-Optik mit Fase und Akzent-Zierleiste
				gradientV(g, x, y, w, h, alpha(0x4A4A4A, scale(opacity, 255)), alpha(0x2E2E2E, scale(opacity, 255)));
				g.fill(x, y, x + w, y + 1, alpha(0xB4B4B4, scale(opacity, 255)));
				g.fill(x, y, x + 1, y + h, alpha(0xB4B4B4, scale(opacity, 255)));
				g.fill(x, y + h - 1, x + w, y + h, alpha(0x101010, scale(opacity, 255)));
				g.fill(x + w - 1, y, x + w, y + h, alpha(0x101010, scale(opacity, 255)));
				g.fill(x + 3, y + 3, x + w - 3, y + 4, alpha(acc, scale(opacity, 210)));
			}
			case NEON -> { // Neon: pulsierender Doppelrahmen, Eckmarken
				gradientV(g, x, y, w, h, alpha(0x07080F, scale(opacity, 250)), alpha(0x0C0A1A, scale(opacity, 250)));
				int pulse = 150 + (int) (100 * Math.sin(ms() / 500.0));
				outline(g, x, y, w, h, alpha(acc, scale(opacity, pulse)));
				outline(g, x + 2, y + 2, w - 4, h - 4, alpha(acc, scale(opacity, 50)));
				int m = Math.min(8, Math.min(w, h) / 3);
				g.fill(x, y, x + m, y + 2, alpha(acc, 255));
				g.fill(x, y, x + 2, y + m, alpha(acc, 255));
				g.fill(x + w - m, y + h - 2, x + w, y + h, alpha(acc, 255));
				g.fill(x + w - 2, y + h - m, x + w, y + h, alpha(acc, 255));
			}
			case MINIMAL -> { // Minimal: fast durchsichtig, nur eine Akzent-Schiene
				g.fill(x, y, x + w, y + h, argb(scale(opacity, 115), 0, 0, 0));
				g.fill(x, y, x + 2, y + h, alpha(acc, scale(opacity, 235)));
			}
		}
	}

	/** Unterkarte innerhalb eines Panels mit Titel (Akzent-Marke + Kapitälchen-Look). */
	public static void card(GuiGraphicsExtractor g, int x, int y, int w, int h, String title) {
		int acc = Config.get().accent();
		notchFill(g, x, y, w, h, 0x0EFFFFFF);
		outline(g, x, y, w, h, alpha(acc, 0x38));
		if (title != null && !title.isEmpty()) {
			Minecraft mc = Minecraft.getInstance();
			g.fill(x + 4, y + 4, x + 6, y + 11, alpha(acc, 0xE0));
			g.text(mc.font, title, x + 9, y + 3, mix(acc, 0xFFFFFF, 0.35f), false);
		}
	}

	public static void dot(GuiGraphicsExtractor g, int cx, int cy, int color) {
		g.fill(cx - 1, cy - 1, cx + 2, cy + 2, color);
	}

	// ------------------------------------------------------------ Logo: wippender, rotierender Edelstein
	/** Wie ein gedropptes Item: schwebt auf und ab, "dreht" sich (Breite schwingt) und wirft einen Schatten. */
	public static void gem(GuiGraphicsExtractor g, int cx, int cy, int acc, long t) {
		double ang = t / 700.0;
		double cos = Math.cos(ang);
		float s = 0.35f + 0.65f * (float) Math.abs(cos);
		int bob = (int) Math.round(Math.sin(t / 450.0) * 1.5);
		int[] half = {1, 2, 3, 4, 5, 6, 6, 5, 4, 3, 2, 1};
		int light = mix(acc, 0xFFFFFF, 0.28f);
		int dark = mix(acc, 0x000000, 0.38f);
		int left = cos >= 0 ? light : dark;
		int right = cos >= 0 ? dark : light;
		// Schatten: wird kleiner, wenn der Stein höher schwebt
		int sh = 4 - bob;
		g.fill(cx - sh, cy + 7, cx + sh, cy + 8, 0x55000000);
		for (int r = 0; r < half.length; r++) {
			int hw = Math.max(1, Math.round(half[r] * s));
			int y = cy - 6 + r + bob;
			g.fill(cx - hw, y, cx, y + 1, left);
			g.fill(cx, y, cx + hw, y + 1, right);
		}
		g.fill(cx - 1, cy - 4 + bob, cx, cy - 3 + bob, 0xFFFFFFFF); // Glanzpunkt
	}

	// ------------------------------------------------------------ Abgerundete Rechtecke
	private static int[] insets(int r) {
		int[] in = new int[r];
		for (int i = 0; i < r; i++) {
			double dy = r - i - 0.5;
			double dx = Math.sqrt(Math.max(0, r * r - dy * dy));
			in[i] = (int) Math.round(r - dx);
		}
		return in;
	}

	public static void roundedFill(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int color) {
		r = Math.max(1, Math.min(r, Math.min(w, h) / 2));
		int[] in = insets(r);
		for (int i = 0; i < r; i++) {
			g.fill(x + in[i], y + i, x + w - in[i], y + i + 1, color);
			g.fill(x + in[i], y + h - 1 - i, x + w - in[i], y + h - i, color);
		}
		g.fill(x, y + r, x + w, y + h - r, color);
	}

	/** 1-px-Rahmen entlang derselben Rundung; jedes Pixel wird nur einmal gezeichnet (Transparenz bleibt sauber). */
	public static void roundedOutline(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int color) {
		r = Math.max(1, Math.min(r, Math.min(w, h) / 2));
		int[] in = insets(r);
		g.fill(x + in[0], y, x + w - in[0], y + 1, color);
		g.fill(x + in[0], y + h - 1, x + w - in[0], y + h, color);
		for (int i = 1; i < r; i++) {
			int sw = Math.max(1, in[i - 1] - in[i]);
			g.fill(x + in[i], y + i, x + in[i] + sw, y + i + 1, color);
			g.fill(x + w - in[i] - sw, y + i, x + w - in[i], y + i + 1, color);
			g.fill(x + in[i], y + h - 1 - i, x + in[i] + sw, y + h - i, color);
			g.fill(x + w - in[i] - sw, y + h - 1 - i, x + w - in[i], y + h - i, color);
		}
		g.fill(x, y + r, x + 1, y + h - r, color);
		g.fill(x + w - 1, y + r, x + w, y + h - r, color);
	}

	// ------------------------------------------------------------ Pixel-Icons (7x7, beliebig skalierbar)
	// '#' = Hauptfarbe, r/g/b = feste Farben (Palette)
	private static final String[][] ICONS = {
			{"...#...", "..###..", ".#####.", "#######", ".#####.", "..###..", "...#..."},   // Boden-Items: Raute
			{"#######", "#.....#", "#.###.#", "#.###.#", "#.###.#", "#.....#", "#######"},   // Pro-Item: Größe
			{"..#.#..", ".#####.", "#######", "#######", ".#####.", ".#####.", "..###.."},   // Hände
			{"..###..", ".#...#.", ".#...#.", "#######", "###.###", "###.###", "#######"},   // Blocker: Schloss
			{"#..#..#", ".#.#.#.", "..###..", "#######", "..###..", ".#.#.#.", "#..#..#"},   // Highlight: Funkeln
			{"###.###", "###.###", "###.###", ".......", "###.###", "###.###", "###.###"},   // Inventar: Raster
			{"rr...gg", "rr...gg", ".......", "..bbb..", "..bbb..", "..bbb..", "......."},   // Look: Farbpunkte
	};

	public static void icon(GuiGraphicsExtractor g, int kind, int x, int y, int k, int color) {
		String[] rows = ICONS[Math.floorMod(kind, ICONS.length)];
		for (int r = 0; r < rows.length; r++) {
			String row = rows[r];
			int c0 = 0;
			while (c0 < row.length()) {
				char ch = row.charAt(c0);
				if (ch == '.') { c0++; continue; }
				int c1 = c0;
				while (c1 < row.length() && row.charAt(c1) == ch) c1++;
				int col = ch == '#' ? color : ch == 'r' ? 0xFFFF6B6B : ch == 'g' ? 0xFF6BFF8F : 0xFF6BA8FF;
				g.fill(x + c0 * k, y + r * k, x + c1 * k, y + (r + 1) * k, col);
				c0 = c1;
			}
		}
	}
}
