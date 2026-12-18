package dev.itemtweaks.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.itemtweaks.client.HandScale;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hand-Größe: Jedes Item wird über ItemStackRenderState#submit gezeichnet und kennt seinen
 * ItemDisplayContext. Für FIRST_PERSON_LEFT/RIGHT_HAND skalieren wir; der Rest bleibt unberührt.
 */
@Mixin(ItemStackRenderState.class)
public abstract class ItemStackRenderStateMixin {
	@Shadow private ItemDisplayContext displayContext;

	@Inject(method = "submit", at = @At("HEAD"))
	private void itemtweaks$pre(PoseStack pose, @Coerce Object collector, int light, int overlay, int outline, CallbackInfo ci) {
		pose.pushPose();
		float s = HandScale.factor(this.displayContext);
		if (s != 1f) pose.scale(s, s, s);
	}

	@Inject(method = "submit", at = @At("RETURN"))
	private void itemtweaks$post(PoseStack pose, @Coerce Object collector, int light, int overlay, int outline, CallbackInfo ci) {
		pose.popPose();
	}
}
