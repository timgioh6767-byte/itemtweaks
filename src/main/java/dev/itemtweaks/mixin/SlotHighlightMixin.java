package dev.itemtweaks.mixin;

import dev.itemtweaks.client.Highlights;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.inventory.Slot;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Item Highlighter: Hintergrundfarbe VOR dem Zeichnen des Slot-Inhalts. Das Item-Icon, die Stack-Zahl,
 * der Slot-Rahmen (Teil der Hintergrundtextur) und Tooltips werden danach gezeichnet und bleiben sichtbar.
 * Variante mit Maus-Koordinaten (extractSlot(g, slot, mouseX, mouseY)).
 */
@Mixin(AbstractContainerScreen.class)
public abstract class SlotHighlightMixin {
	@Inject(method = "extractSlot(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/world/inventory/Slot;II)V", at = @At("HEAD"))
	private void itemtweaks$slotBg(GuiGraphicsExtractor g, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
		int color = Highlights.colorFor(slot.getItem());
		if (color != 0) g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, color);
	}
}
