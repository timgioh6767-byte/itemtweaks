package dev.itemtweaks.mixin;

import dev.itemtweaks.client.DropBlocker;
import dev.itemtweaks.config.Config;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Drop-Blocker: Q-Taste (dropItem) und Inventar-Klicks (Strg+Q, Klick außerhalb). */
@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {

	// 26.3: LocalPlayer.drop(boolean) wurde zu MultiPlayerGameMode.dropItem(LocalPlayer, boolean)
	@Inject(method = "dropItem", at = @At("HEAD"), cancellable = true)
	private void itemtweaks$blockHotkeyDrop(LocalPlayer player, boolean fullStack, CallbackInfo ci) {
		if (DropBlocker.isBlocked(player.getMainHandItem())) ci.cancel();
	}

	// 26.2+: handleInventoryMouseClick/ClickType -> handleContainerInput/ContainerInput
	@Inject(method = "handleContainerInput", at = @At("HEAD"), cancellable = true)
	private void itemtweaks$blockInventoryDrop(int containerId, int slotId, int button, ContainerInput input, Player player, CallbackInfo ci) {
		if (!Config.get().blockerEnabled) return;
		AbstractContainerMenu menu = player.containerMenu;
		ItemStack stack = ItemStack.EMPTY;
		if (input == ContainerInput.THROW && slotId >= 0 && slotId < menu.slots.size()) {
			stack = menu.getSlot(slotId).getItem();
		} else if (input == ContainerInput.PICKUP && slotId == -999) {
			stack = menu.getCarried();
		}
		if (DropBlocker.isBlocked(stack)) ci.cancel();
	}
}
