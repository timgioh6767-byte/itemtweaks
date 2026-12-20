package dev.itemtweaks.mixin;

import dev.itemtweaks.client.ItemTweaksRenderData;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ItemEntityRenderState.class)
public abstract class ItemEntityRenderStateMixin implements ItemTweaksRenderData {
	@Unique private float itemtweaks$scaleValue = 1f;

	@Override public float itemtweaks$scale() { return itemtweaks$scaleValue; }
	@Override public void itemtweaks$setScale(float scale) { this.itemtweaks$scaleValue = scale; }
}
