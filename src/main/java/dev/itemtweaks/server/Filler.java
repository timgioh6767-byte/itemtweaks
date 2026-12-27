package dev.itemtweaks.server;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Grauer Platzhalter für Slots ohne Funktion. Wird immer als frische Kopie ausgegeben. */
final class Filler {
	private static ItemStack template;

	private Filler() {}

	static ItemStack stack() {
		if (template == null) {
			ItemStack s = new ItemStack(Items.GRAY_STAINED_GLASS_PANE);
			s.set(DataComponents.CUSTOM_NAME, Component.literal(" "));
			template = s;
		}
		return template.copy();
	}
}
