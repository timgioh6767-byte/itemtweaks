package dev.itemtweaks.client;

import dev.itemtweaks.config.Config;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

/** Ermittelt die Hintergrundfarbe (ARGB) für einen Stack; 0 = keine Markierung. */
public final class Highlights {
	private static final Map<String, TagKey<Item>> TAGS = new HashMap<>();
	private Highlights() {}

	public static int colorFor(ItemStack stack) {
		Config c = Config.get();
		if (!c.modEnabled || !c.highlighterEnabled || stack == null || stack.isEmpty() || c.highlights.isEmpty()) return 0;
		String id = null;
		for (Config.HighlightEntry e : c.highlights) {
			if (!e.enabled) continue;
			if (e.target.startsWith("#")) {
				TagKey<Item> tag = TAGS.computeIfAbsent(e.target, t -> {
					Identifier ident = Identifier.tryParse(t.substring(1));
					return ident == null ? null : TagKey.create(Registries.ITEM, ident);
				});
				if (tag != null && stack.is(tag)) return e.argb();
			} else {
				if (id == null) id = DropBlocker.idOf(stack);
				if (e.target.equals(id)) return e.argb();
			}
		}
		return 0;
	}
}
