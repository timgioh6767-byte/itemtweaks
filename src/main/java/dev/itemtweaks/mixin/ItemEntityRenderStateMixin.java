package dev.itemtweaks.mixin;

import dev.itemtweaks.client.ItemTweaksRenderData;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ItemEntityRenderState.class)
public abstract class ItemEntityRenderStateMixin implements ItemTweaksRenderData {
	@Unique private float itemtweaks$scaleValue = 1f;
	@Unique private boolean itemtweaks$hiddenValue = false;
	@Unique private boolean itemtweaks$faceValue = false;
	@Unique private float itemtweaks$yawValue = 0f;
	@Unique private float itemtweaks$pitchValue = 0f;

	@Override public float itemtweaks$scale() { return itemtweaks$scaleValue; }
	@Override public void itemtweaks$setScale(float scale) { this.itemtweaks$scaleValue = scale; }
	@Override public boolean itemtweaks$hidden() { return itemtweaks$hiddenValue; }
	@Override public void itemtweaks$setHidden(boolean hidden) { this.itemtweaks$hiddenValue = hidden; }

	@Override public boolean itemtweaks$face() { return itemtweaks$faceValue; }
	@Override public float itemtweaks$faceYaw() { return itemtweaks$yawValue; }
	@Override public float itemtweaks$facePitch() { return itemtweaks$pitchValue; }

	@Override
	public void itemtweaks$setFace(boolean face, float yawRad, float pitchDeg) {
		this.itemtweaks$faceValue = face;
		this.itemtweaks$yawValue = yawRad;
		this.itemtweaks$pitchValue = pitchDeg;
	}
}
