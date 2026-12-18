package dev.itemtweaks.client;

import dev.itemtweaks.config.Config;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Zeichnet Panels abhängig von Stil, Farbe und Transparenz. */
public final class Theme {
	private Theme() {}

	public static int argb(int a, int r, int g, int b) {
		return (a & 255) << 24 | (r & 255) << 16 | (g & 255) << 8 | (b & 255);
	}

	public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, float opacity) {
		Config c = Config.get();
		int a = Math.round(Math.max(0f, Math.min(1f, opacity)) * 255f);
		int acc = c.accent();
		switch (c.style) {
			case MODERN -> {
				g.fill(x, y, x + w, y + h, argb(a, 20, 22, 28));
				g.fill(x, y, x + w, y + 2, acc);
			}
			case CLASSIC -> {
				g.fill(x, y, x + w, y + h, argb(a, 58, 58, 58));
				g.fill(x, y, x + w, y + 2, argb(a, 200, 200, 200));
				g.fill(x, y, x + 2, y + h, argb(a, 200, 200, 200));
				g.fill(x, y + h - 2, x + w, y + h, argb(a, 20, 20, 20));
				g.fill(x + w - 2, y, x + w, y + h, argb(a, 20, 20, 20));
			}
			case NEON -> {
				g.fill(x, y, x + w, y + h, argb(a, 8, 8, 16));
				g.fill(x, y, x + w, y + 1, acc);
				g.fill(x, y + h - 1, x + w, y + h, acc);
				g.fill(x, y, x + 1, y + h, acc);
				g.fill(x + w - 1, y, x + w, y + h, acc);
			}
			case MINIMAL -> g.fill(x, y, x + w, y + h, argb(a / 2, 0, 0, 0));
		}
	}
}
