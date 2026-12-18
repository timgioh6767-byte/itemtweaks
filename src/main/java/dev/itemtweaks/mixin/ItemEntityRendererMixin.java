package dev.itemtweaks.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.itemtweaks.client.GroundAnimator;
import dev.itemtweaks.config.Config;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Boden-Items: Animation (Drehung/Schweben), Größe, flaches Liegen. */
@Mixin(ItemEntityRenderer.class)
public abstract class ItemEntityRendererMixin {

	// Drehung/Schweben über die Render-State-Werte steuern (siehe GroundAnimator)
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void itemtweaks$extract(ItemEntity entity, ItemEntityRenderState state, float partialTick, CallbackInfo ci) {
		GroundAnimator.apply(state);
	}

	// Größe: um die gesamte Item-Darstellung eine skalierte Pose legen.
	// SubmitNodeCollector/CameraRenderState werden per @Coerce als Object erfasst (kein Import nötig).
	@Inject(method = "submit", at = @At("HEAD"))
	private void itemtweaks$pre(ItemEntityRenderState state, PoseStack pose, @Coerce Object collector, @Coerce Object camera, CallbackInfo ci) {
		Config c = Config.get();
		float s = c.groundEnabled ? c.itemScale : 1f;
		pose.pushPose();
		pose.scale(s, s, s);
	}

	@Inject(method = "submit", at = @At("RETURN"))
	private void itemtweaks$post(ItemEntityRenderState state, PoseStack pose, @Coerce Object collector, @Coerce Object camera, CallbackInfo ci) {
		pose.popPose();
	}

	// Flach liegen: nach Vanillas Y-Drehung zusätzlich -90° um X (require=0: fällt sonst still weg)
	@WrapOperation(method = "submit",
			at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;rotate(Lcom/mojang/math/Axis;F)V"),
			require = 0)
	private void itemtweaks$flat(PoseStack stack, Axis axis, float angle, Operation<Void> original) {
		Config c = Config.get();
		if (c.groundEnabled && c.flat) {
			stack.translate(0f, c.flatOffset, 0f);
			original.call(stack, axis, angle);
			stack.rotateDegrees(Axis.XP, -90f);
		} else {
			original.call(stack, axis, angle);
		}
	}
}
