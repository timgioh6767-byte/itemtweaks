package dev.itemtweaks.client;

import dev.itemtweaks.config.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;

/** Skalierungsfaktor für Items in der eigenen Hand (Ego-Perspektive). */
public final class HandScale {
	private HandScale() {}

	public static float factor(ItemDisplayContext ctx) {
		if (!Config.get().modEnabled) return 1f;
		boolean right;
		if (ctx == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND) right = true;
		else if (ctx == ItemDisplayContext.FIRST_PERSON_LEFT_HAND) right = false;
		else return 1f;

		Config c = Config.get();
		HumanoidArm mainArm = Minecraft.getInstance().options.mainHand().get();
		boolean isMain = (mainArm == HumanoidArm.RIGHT) == right;
		return isMain ? c.mainHandScale : c.offHandScale;
	}
}
