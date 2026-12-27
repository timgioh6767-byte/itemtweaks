package dev.itemtweaks.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.itemtweaks.config.Config;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public class ItemTweaksClient implements ClientModInitializer {
	public static final String MOD_ID = "itemtweaks";
	public static KeyMapping OPEN_KEY;
	public static KeyMapping SORT_KEY;

	@Override
	public void onInitializeClient() {
		Config.load();
		dev.itemtweaks.config.LayoutStore.load();

		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
		// 26.3: SDL3 -> Tastencodes IMMER über InputConstants.KEY_* holen, nie GLFW-Konstanten.
		OPEN_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.itemtweaks.open_gui", InputConstants.Type.KEYBOARD, InputConstants.KEY_O, category));

		// Optionaler Sortier-Keybind: standardmäßig nicht belegt (Optionen > Steuerung > Tasten)
		SORT_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.itemtweaks.sort", InputConstants.Type.KEYBOARD, -1, category));

		// Modul Spieler-Inventar: Tasten G (Inventar öffnen) und V (Ziel wählen/sperren)
		InvseeModule.registerKeys(category);

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			InventorySorter.tick();
			InvseeModule.tick(mc);
			while (SORT_KEY.consumeClick()) InventorySorter.start();
			while (OPEN_KEY.consumeClick()) {
				if (mc.player != null && mc.gui.screen() == null) {
					ScreenCompat.open(new HubScreen());
				}
			}
		});

		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS,
				Identifier.fromNamespaceAndPath(MOD_ID, "hud"),
				(graphics, tickCounter) -> HudRenderer.render(graphics, tickCounter));
	}
}
