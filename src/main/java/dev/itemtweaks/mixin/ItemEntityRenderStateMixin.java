package dev.itemtweaks.mixin;

import dev.itemtweaks.client.ItemTweaksRenderData;
import dev.itemtweaks.config.Config;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ItemEntityRenderState.class)
public abstract class ItemEntityRenderStateMixin implements ItemTweaksRenderData {
	@Unique private float itemtweaks$scaleValue = 1f;
	@Unique private Config.Billboard itemtweaks$billboardValue = Config.Billboard.OFF;

	@Override public float itemtweaks$scale() { return itemtweaks$scaleValue; }
	@Override public Config.Billboard itemtweaks$billboard() { return itemtweaks$billboardValue; }

	@Override
	public void itemtweaks$set(float scale, Config.Billboard billboard) {
		this.itemtweaks$scaleValue = scale;
		this.itemtweaks$billboardValue = billboard;
	}
}
