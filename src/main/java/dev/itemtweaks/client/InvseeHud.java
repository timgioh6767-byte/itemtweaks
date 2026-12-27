package dev.itemtweaks.client;

import dev.itemtweaks.config.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.Locale;

/** Modul Spieler-Inventar: dezente Ziel-Anzeige unter dem Fadenkreuz (OVERLAY) oder über der Hotbar (ACTION_BAR). */
public final class InvseeHud {
	private static final int WHITE = 0xFFFFFFFF;
	private static final int GRAY = 0xFFAAAAAA;
	private static final int RED = 0xFFFF6B6B;
	private static final int GREEN = 0xFF8BE28B;

	private static String toast;
	private static int toastColor;
	private static long toastUntil;

	private InvseeHud() {}

	/** Kurze Meldung (z. B. Fehler) für etwa zwei Sekunden. */
	public static void toast(String text, boolean error) {
		toast = text;
		toastColor = error ? RED : GREEN;
		toastUntil = System.currentTimeMillis() + 2000;
	}

	public static void render(GuiGraphicsExtractor g, Minecraft mc) {
		Config cfg = Config.get();
		if (!cfg.modEnabled || !cfg.invseeEnabled || cfg.invseeHud == Config.InvseeHud.OFF) return;
		if (mc.player == null || mc.level == null) return;

		String text;
		int color;
		if (toast != null && System.currentTimeMillis() < toastUntil) {
			text = toast;
			color = toastColor;
		} else {
			PlayerTracker.Candidate t = PlayerTracker.current();
			if (t != null) {
				text = String.format(Locale.ROOT, "Ziel: %s (%.1fm)%s", t.name(), t.distance(), PlayerTracker.isLocked() ? " [fix]" : "");
				color = WHITE;
			} else if (cfg.invseeShowWhenNone) {
				text = "Kein Spieler in Reichweite";
				color = GRAY;
			} else {
				return;
			}
		}

		int sw = mc.getWindow().getGuiScaledWidth();
		int sh = mc.getWindow().getGuiScaledHeight();
		int w = mc.font.width(text);
		int x = (sw - w) / 2;
		int y = cfg.invseeHud == Config.InvseeHud.ACTION_BAR ? sh - 62 : sh / 2 + cfg.invseeHudYOffset;

		g.fill(x - 3, y - 2, x + w + 3, y + mc.font.lineHeight + 1, 0x66000000);
		g.text(mc.font, text, x, y, color, true);
	}
}
