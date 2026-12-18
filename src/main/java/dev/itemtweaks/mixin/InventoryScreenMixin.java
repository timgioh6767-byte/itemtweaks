package dev.itemtweaks.mixin;

import dev.itemtweaks.client.InventoryPanels;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.inventory.InventoryMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hängt Summary- und Pinned-Panel an das Survival-Inventar (nach init, auch nach Rezeptbuch-Umschalten). */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin extends AbstractContainerScreen<InventoryMenu> {

	// Wird nie aufgerufen (Mixin-Platzhalter, damit wir geschützte Felder/Methoden nutzen können)
	protected InventoryScreenMixin() {
		super(null, null, null);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void itemtweaks$panels(CallbackInfo ci) {
		InventoryPanels.install(
				() -> new int[] {this.leftPos, this.topPos, this.imageWidth, this.imageHeight, this.width, this.height},
				b -> this.addRenderableWidget(b),
				r -> this.addRenderableOnly(r));
	}
}
