package dev.itemtweaks.client;

import dev.itemtweaks.config.Config;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

public final class DropBlocker {
	private DropBlocker() {}

	public static String idOf(ItemStack stack) {
		return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
	}

	/** true = dieses Item darf NICHT gedroppt werden. */
	public static boolean isBlocked(ItemStack stack) {
		Config c = Config.get();
		if (!c.modEnabled || !c.blockerEnabled || stack == null || stack.isEmpty()) return false;
		boolean listed = c.blockedItems.contains(idOf(stack));
		return c.blockMode == Config.BlockMode.BLACKLIST ? listed : !listed;
	}
}
