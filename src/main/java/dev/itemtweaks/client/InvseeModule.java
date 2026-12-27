package dev.itemtweaks.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.itemtweaks.config.Config;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Modul Spieler-Inventar (Client): Tasten und Tick-Logik. Alles läuft auf dem Client-Thread.
 * G = Inventar des erkannten Spielers öffnen (sendet /invsee <Name>), V = Ziel wählen/sperren.
 * Beide Tasten sind im Minecraft-Menü (Steuerung > Item Tweaks) änderbar.
 */
public final class InvseeModule {
	private static KeyMapping openKey;
	private static KeyMapping cycleKey;
	private static long lastTrigger = 0;

	private InvseeModule() {}

	public static void registerKeys(KeyMapping.Category category) {
		// 26.3 nutzt SDL3: Tastencodes immer über InputConstants.KEY_* holen
		openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.itemtweaks.invsee_open", InputConstants.Type.KEYBOARD, InputConstants.KEY_G, category));
		cycleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.itemtweaks.invsee_cycle", InputConstants.Type.KEYBOARD, InputConstants.KEY_V, category));
	}

	/** Jeden Client-Tick. */
	public static void tick(Minecraft mc) {
		Config cfg = Config.get();
		boolean active = mc.player != null && mc.level != null && cfg.modEnabled && cfg.invseeEnabled;
		if (!active) {
			// Modul aus oder Welt verlassen: Tasten-Klicks verwerfen, damit nichts "nachgereicht" wird
			while (openKey.consumeClick()) { /* leeren */ }
			while (cycleKey.consumeClick()) { /* leeren */ }
			PlayerTracker.clear();
			return;
		}
		PlayerTracker.update(mc);

		while (cycleKey.consumeClick()) {
			PlayerTracker.Candidate c = PlayerTracker.cycle(mc);
			if (c != null) InvseeHud.toast("Ziel gewählt: " + c.name() + " [fix]", false);
			else if (PlayerTracker.current() != null) InvseeHud.toast("Ziel entsperrt", false);
			else InvseeHud.toast("Kein Spieler in Reichweite", true);
		}
		while (openKey.consumeClick()) trigger(mc, cfg);
	}

	/** Tastendruck: Ziel noch einmal frisch bestimmen, prüfen und den Befehl senden. */
	private static void trigger(Minecraft mc, Config cfg) {
		long now = System.currentTimeMillis();
		if (now - lastTrigger < cfg.invseeCooldownMs) return;
		lastTrigger = now;

		PlayerTracker.Candidate t = PlayerTracker.resolveNow(mc);
		if (t == null) {
			InvseeHud.toast("Kein Spieler in Reichweite", true);
			return;
		}
		// Spieler kann gerade den Server verlassen haben: noch in der Tab-Liste?
		if (mc.getConnection() == null || mc.getConnection().getPlayerInfo(t.uuid()) == null) {
			InvseeHud.toast(t.name() + " ist nicht mehr online", true);
			return;
		}
		if (!CommandSender.isSafeName(t.name())) {
			InvseeHud.toast("Ungültiger Spielername", true);
			return;
		}
		String cmd = CommandSender.build(cfg.invseeCommand, t.name());
		if (CommandSender.send(mc, cmd)) InvseeHud.toast("/" + cmd, false);
		else InvseeHud.toast("Befehl konnte nicht gesendet werden", true);
	}
}
