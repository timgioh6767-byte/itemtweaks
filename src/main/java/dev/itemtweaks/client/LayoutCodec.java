package dev.itemtweaks.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * Wandelt ItemStacks (inkl. Komponenten wie Verzauberungen, Namen, Haltbarkeit) in JSON und zurück.
 * Alle Methoden sind fehlertolerant: bei Problemen kommt null bzw. ein Fallback auf die reine Item-ID zurück,
 * nie eine Exception.
 */
public final class LayoutCodec {
	private LayoutCodec() {}

	private static RegistryOps<JsonElement> ops() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return null;
		return RegistryOps.create(JsonOps.INSTANCE, mc.level.registryAccess());
	}

	/** JSON-Text des Stacks oder null, wenn er sich nicht codieren lässt. */
	public static String encode(ItemStack stack) {
		try {
			RegistryOps<JsonElement> ops = ops();
			if (ops == null || stack.isEmpty()) return null;
			Optional<JsonElement> json = ItemStack.CODEC.encodeStart(ops, stack).result();
			return json.map(JsonElement::toString).orElse(null);
		} catch (Exception e) {
			return null;
		}
	}

	/**
	 * Stellt eine Vorlage her: zuerst aus dem JSON (mit Komponenten), sonst nur aus der Item-ID.
	 * @return Vorlage oder null, wenn das Item unbekannt ist (z. B. aus einer entfernten Mod)
	 */
	public static ItemStack decode(String data, String itemId) {
		try {
			RegistryOps<JsonElement> ops = ops();
			if (ops != null && data != null && !data.isBlank()) {
				Optional<ItemStack> r = ItemStack.CODEC.parse(ops, JsonParser.parseString(data)).result();
				if (r.isPresent() && !r.get().isEmpty()) return r.get();
			}
		} catch (Exception ignored) { }
		try {
			Identifier id = Identifier.tryParse(itemId);
			if (id == null) return null;
			Optional<Item> item = BuiltInRegistries.ITEM.getOptional(id);
			if (item.isEmpty()) return null;
			ItemStack st = new ItemStack(item.get());
			return st.isEmpty() ? null : st;
		} catch (Exception e) {
			return null;
		}
	}
}
