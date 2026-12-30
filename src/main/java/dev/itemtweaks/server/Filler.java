package dev.itemtweaks.server;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * Platzhalter für Slots ohne Funktion im Invsee-Fenster. Wird immer als frische Kopie ausgegeben.
 * Das Item wird über die Registry per ID gesucht (statt über eine feste Konstante), damit ein umbenanntes
 * Item nie den Build bricht. Findet sich keins, bleibt der Slot einfach leer (Klicks sind dort ohnehin gesperrt).
 */
final class Filler {
	private static final String[] CANDIDATES = {
			"minecraft:gray_stained_glass_pane",
			"minecraft:black_stained_glass_pane",
			"minecraft:glass_pane",
			"minecraft:barrier"
	};

	private static ItemStack template;

	private Filler() {}

	static ItemStack stack() {
		if (template == null) template = create();
		return template.copy();
	}

	private static ItemStack create() {
		for (String id : CANDIDATES) {
			Identifier ident = Identifier.tryParse(id);
			if (ident == null) continue;
			Optional<Item> item = BuiltInRegistries.ITEM.getOptional(ident);
			if (item.isEmpty()) continue;
			ItemStack s = new ItemStack(item.get());
			if (s.isEmpty()) continue;
			s.set(DataComponents.CUSTOM_NAME, Component.literal(" "));
			return s;
		}
		return ItemStack.EMPTY;
	}
}
