package dev.itemtweaks.server;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Normales 9x6-Kistenfenster (Vanilla-Clients brauchen keine Mod dafür).
 * Alle Schutzregeln hängen an den Slots (mayPlace / mayPickup). Dadurch greifen sie bei JEDER Klickart
 * (Klick, Shift-Klick, Doppelklick, Ziehen, Zahlentasten, Q), ohne dass Klick-Methoden überschrieben werden müssen.
 */
public final class InvseeMenu extends AbstractContainerMenu {
	private final Container container;

	public InvseeMenu(int containerId, Inventory viewerInventory, Container container, boolean readOnly) {
		super(MenuType.GENERIC_9x6, containerId);
		this.container = container;

		for (int row = 0; row < 6; row++) {
			for (int col = 0; col < 9; col++) {
				int idx = col + row * 9;
				this.addSlot(new ViewSlot(container, idx, 8 + col * 18, 18 + row * 18, !readOnly && InvseeContainer.isMapped(idx)));
			}
		}
		int yOff = (6 - 4) * 18;
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				this.addSlot(new Slot(viewerInventory, col + row * 9 + 9, 8 + col * 18, 103 + row * 18 + yOff));
			}
		}
		for (int col = 0; col < 9; col++) {
			this.addSlot(new Slot(viewerInventory, col, 8 + col * 18, 161 + yOff));
		}
	}

	/** Shift-Klick ist bewusst abgeschaltet: so kann nichts in Platzhalter-Slots rutschen. */
	@Override
	public ItemStack quickMoveStack(Player player, int slotIndex) {
		return ItemStack.EMPTY;
	}

	@Override
	public boolean stillValid(Player player) {
		return container.stillValid(player);
	}

	private static final class ViewSlot extends Slot {
		private final boolean usable;

		ViewSlot(Container container, int index, int x, int y, boolean usable) {
			super(container, index, x, y);
			this.usable = usable;
		}

		@Override public boolean mayPlace(ItemStack stack) { return usable; }

		@Override public boolean mayPickup(Player player) { return usable; }
	}
}
