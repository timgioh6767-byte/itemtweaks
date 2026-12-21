package dev.itemtweaks.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.itemtweaks.client.DropBlocker;
import dev.itemtweaks.client.GroundAnimator;
import dev.itemtweaks.client.ItemTweaksRenderData;
import dev.itemtweaks.client.RenderContext;
import dev.itemtweaks.config.Config;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Gedroppte Items: Drehen/Schweben, Größe (pro Item) und Neigung/Liegen.
 * Es wird nur die Darstellung verändert; Hitbox und Aufsammeln bleiben unberührt.
 */
@Mixin(ItemEntityRenderer.class)
public abstract class ItemEntityRendererMixin {
	/** Absenkung beim flachen Liegen (wird mit der Neigung skaliert). */
	private static final float LIE_OFFSET = -0.28f;

	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void itemtweaks$extract(ItemEntity entity, ItemEntityRenderState state, float partialTick, CallbackInfo ci) {
		GroundAnimator.apply(state);
		if (state instanceof ItemTweaksRenderData data) {
			Config c = Config.get();
			String id = DropBlocker.idOf(entity.getItem());
			data.itemtweaks$setScale(c.scaleFor(id));
			data.itemtweaks$setHidden(c.isGroundHidden(id));
		}
	}

	/** Boden-Filter: ausgeblendete Items werden gar nicht erst gezeichnet (Hitbox und Aufheben bleiben unberührt). */
	@Inject(method = "submit", at = @At("HEAD"), cancellable = true)
	private void itemtweaks$pre(ItemEntityRenderState state, PoseStack pose, @Coerce Object collector, @Coerce Object camera, CallbackInfo ci) {
		RenderContext.begin(state);
		if (RenderContext.hidden()) {
			RenderContext.end();
			ci.cancel();
			return;
		}
		float s = Config.get().groundActive() ? RenderContext.scale() : 1f;
		pose.pushPose();
		pose.scale(s, s, s);
	}

	@Inject(method = "submit", at = @At("RETURN"))
	private void itemtweaks$post(ItemEntityRenderState state, PoseStack pose, @Coerce Object collector, @Coerce Object camera, CallbackInfo ci) {
		pose.popPose();
		RenderContext.end();
	}

	/** Nach Vanillas Y-Drehung zusätzlich nach hinten neigen (90 Grad = flach liegend). */
	@WrapOperation(method = "submit",
			at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;rotate(Lcom/mojang/math/Axis;F)V"),
			require = 0)
	private void itemtweaks$tilt(PoseStack stack, Axis axis, float angle, Operation<Void> original) {
		Config c = Config.get();
		if (c.groundActive() && c.tiltDegrees > 0f) {
			stack.translate(0f, LIE_OFFSET * (c.tiltDegrees / 90f), 0f);
			original.call(stack, axis, angle);
			stack.rotateDegrees(Axis.XP, -c.tiltDegrees);
		} else {
			original.call(stack, axis, angle);
		}
	}
}
