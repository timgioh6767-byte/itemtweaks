package dev.itemtweaks.client;

import dev.itemtweaks.config.Config;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class HudRenderer {
	private HudRenderer() {}

	public static void render(GuiGraphicsExtractor g, DeltaTracker dt) {
		Config c = Config.get();
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;

		// Kurze Statusmeldung der Inventar-Sortierung (mittig oben), auch wenn das HUD aus ist
		String toast = InventorySorter.status();
		if (toast != null) {
			int tw = mc.font.width(toast) + 12;
			int tx = (mc.getWindow().getGuiScaledWidth() - tw) / 2;
			Theme.panel(g, tx, 6, tw, 16, 0.8f);
			g.text(mc.font, toast, tx + 6, 10, Theme.TXT, true);
		}
		// Modul Spieler-Inventar: Ziel-Anzeige (unabhängig vom Item-Tweaks-HUD)
		InvseeHud.render(g, mc);

		if (!c.modEnabled || !c.hudEnabled) return;

		List<String> lines = new ArrayList<>();
		lines.add("Item Tweaks");
		lines.add(String.format(Locale.ROOT, "Gedroppt x%.2f | Hand x%.2f / x%.2f", c.droppedItemScale, c.mainHandScale, c.offHandScale));
		lines.add("Highlighter: " + (c.highlighterEnabled ? "AN (" + c.highlights.size() + ")" : "aus")
				+ " | Drop-Sperre: " + (c.blockerEnabled ? "AN (" + c.blockedItems.size() + ")" : "aus"));

		int lh = mc.font.lineHeight + 2;
		int w = 0;
		for (String s : lines) w = Math.max(w, mc.font.width(s));
		w += 10;
		int h = lines.size() * lh + 6;

		int sw = mc.getWindow().getGuiScaledWidth();
		int sh = mc.getWindow().getGuiScaledHeight();
		int m = 4;
		int x = (c.hudCorner == Config.Corner.TOP_LEFT || c.hudCorner == Config.Corner.BOTTOM_LEFT) ? m : sw - w - m;
		int y = (c.hudCorner == Config.Corner.TOP_LEFT || c.hudCorner == Config.Corner.TOP_RIGHT) ? m : sh - h - m;

		Theme.panel(g, x, y, w, h, c.hudOpacity);
		for (int i = 0; i < lines.size(); i++) {
			g.text(mc.font, lines.get(i), x + 5, y + 4 + i * lh, i == 0 ? c.accent() : 0xFFFFFFFF, true);
		}
	}
}
