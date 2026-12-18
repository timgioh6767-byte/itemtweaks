package dev.itemtweaks.mixin;

import dev.itemtweaks.client.Highlights;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fallback, falls extractSlot in 26.3 nur (g, slot) hat. Nur eine der beiden Varianten greift. */
@Mixin(AbstractContainerScreen.class)
public abstract class SlotHighlightMixinAlt {
	@Inject(method = "extractSlot(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/world/inventory/Slot;)V", at = @At("HEAD"))
	private void itemtweaks$slotBgAlt(GuiGraphicsExtractor g, Slot slot, CallbackInfo ci) {
		int color = Highlights.colorFor(slot.getItem());
		if (color != 0) g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, color);
	}
}
