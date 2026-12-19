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
 * Gedroppte Items: Animation, Größe pro Item, Neigung/Liegen und Billboard.
 * Es wird nur die Darstellung verändert; Hitbox und Aufsammeln bleiben unberührt.
 */
@Mixin(ItemEntityRenderer.class)
public abstract class ItemEntityRendererMixin {

	// Extraktion: Animation vorbereiten und pro Item Größe/Billboard bestimmen
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void itemtweaks$extract(ItemEntity entity, ItemEntityRenderState state, float partialTick, CallbackInfo ci) {
		GroundAnimator.apply(state);
		if (state instanceof ItemTweaksRenderData data) {
			Config c = Config.get();
			String id = DropBlocker.idOf(entity.getItem());
			data.itemtweaks$set(c.scaleFor(id), c.billboardFor(id));
		}
	}

	// Größe: skalierte Pose um die gesamte Item-Darstellung
	@Inject(method = "submit", at = @At("HEAD"))
	private void itemtweaks$pre(ItemEntityRenderState state, PoseStack pose, @Coerce Object collector, @Coerce Object camera, CallbackInfo ci) {
		RenderContext.begin(state);
		float s = Config.get().groundActive() ? RenderContext.scale() : 1f;
		pose.pushPose();
		pose.scale(s, s, s);
	}

	@Inject(method = "submit", at = @At("RETURN"))
	private void itemtweaks$post(ItemEntityRenderState state, PoseStack pose, @Coerce Object collector, @Coerce Object camera, CallbackInfo ci) {
		pose.popPose();
		RenderContext.end();
	}

	/**
	 * Ersetzt Vanillas Y-Drehung (spin) durch die gewünschte Ausrichtung:
	 *  - Billboard YAW/FULL: Item schaut zur Kamera (Yaw, bei FULL zusätzlich Pitch)
	 *  - sonst: Vanilla-Drehung, danach optional Neigung nach hinten (90 = flach liegend)
	 */
	@WrapOperation(method = "submit",
			at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;rotate(Lcom/mojang/math/Axis;F)V"),
			require = 0)
	private void itemtweaks$orient(PoseStack stack, Axis axis, float angle, Operation<Void> original) {
		Config c = Config.get();
		if (!c.groundActive()) {
			original.call(stack, axis, angle);
			return;
		}
		Config.Billboard bb = RenderContext.billboard();
		if (bb == Config.Billboard.YAW || bb == Config.Billboard.FULL) {
			// Vorderseite (+Z) zeigt zur Kamera: Winkel = 180° - Kamera-Yaw (Radiant)
			original.call(stack, Axis.YP, (float) Math.toRadians(180.0 - RenderContext.cameraYaw()));
			if (bb == Config.Billboard.FULL) stack.rotateDegrees(Axis.XP, -RenderContext.cameraPitch());
		} else if (c.tiltDegrees > 0f) {
			stack.translate(0f, c.lieOffset * (c.tiltDegrees / 90f), 0f);
			original.call(stack, axis, angle);
			stack.rotateDegrees(Axis.XP, -c.tiltDegrees);
		} else {
			original.call(stack, axis, angle);
		}
	}
}
