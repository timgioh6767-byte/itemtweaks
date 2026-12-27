package dev.itemtweaks.server;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Eine 54-Slot-"Sicht" (9x6) auf das Inventar eines ONLINE-Spielers. Es werden keine Items kopiert:
 * jeder Zugriff geht direkt an das echte Inventar des Ziels (nur auf dem Server-Thread benutzen).
 *
 * Layout:
 *   Reihe 1: Helm | Brustplatte | Hose | Schuhe | (leer) | Offhand | (leer) ...
 *   Reihe 2-4: Hauptinventar (Slots 9-35 des Spielers)
 *   Reihe 5: Hotbar
 *   Reihe 6: leer
 */
final class InvseeContainer implements Container {
	static final int SIZE = 54;

	private enum Kind { NONE, MAIN, EQUIP }
	private record Ref(Kind kind, int index, EquipmentSlot equip) {}

	private static final Ref[] MAP = buildMap();

	private static Ref[] buildMap() {
		Ref none = new Ref(Kind.NONE, -1, null);
		Ref[] m = new Ref[SIZE];
		for (int i = 0; i < SIZE; i++) m[i] = none;
		m[0] = new Ref(Kind.EQUIP, -1, EquipmentSlot.HEAD);
		m[1] = new Ref(Kind.EQUIP, -1, EquipmentSlot.CHEST);
		m[2] = new Ref(Kind.EQUIP, -1, EquipmentSlot.LEGS);
		m[3] = new Ref(Kind.EQUIP, -1, EquipmentSlot.FEET);
		m[5] = new Ref(Kind.EQUIP, -1, EquipmentSlot.OFFHAND);
		for (int i = 9; i <= 35; i++) m[i] = new Ref(Kind.MAIN, i, null);          // Hauptinventar
		for (int i = 36; i <= 44; i++) m[i] = new Ref(Kind.MAIN, i - 36, null);    // Hotbar
		return m;
	}

	static boolean isMapped(int slot) {
		return slot >= 0 && slot < SIZE && MAP[slot].kind() != Kind.NONE;
	}

	private final ServerPlayer target;

	InvseeContainer(ServerPlayer target) { this.target = target; }

	private static ItemStack filler() { return Filler.stack(); }

	@Override public int getContainerSize() { return SIZE; }

	@Override
	public boolean isEmpty() {
		for (int i = 0; i < SIZE; i++) if (isMapped(i) && !getItem(i).isEmpty()) return false;
		return true;
	}

	@Override
	public ItemStack getItem(int slot) {
		if (!isMapped(slot)) return filler();
		Ref r = MAP[slot];
		return r.kind() == Kind.MAIN ? target.getInventory().getItem(r.index()) : target.getItemBySlot(r.equip());
	}

	@Override
	public ItemStack removeItem(int slot, int amount) {
		if (!isMapped(slot) || amount <= 0) return ItemStack.EMPTY;
		Ref r = MAP[slot];
		if (r.kind() == Kind.MAIN) return target.getInventory().removeItem(r.index(), amount);
		ItemStack cur = target.getItemBySlot(r.equip());
		if (cur.isEmpty()) return ItemStack.EMPTY;
		ItemStack out = cur.split(amount);
		target.setItemSlot(r.equip(), cur);
		return out;
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		if (!isMapped(slot)) return ItemStack.EMPTY;
		Ref r = MAP[slot];
		if (r.kind() == Kind.MAIN) return target.getInventory().removeItemNoUpdate(r.index());
		ItemStack cur = target.getItemBySlot(r.equip());
		target.setItemSlot(r.equip(), ItemStack.EMPTY);
		return cur;
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		if (!isMapped(slot)) return;   // leere Füll-Slots schlucken nie ein Item (Klicks sind dort ohnehin gesperrt)
		Ref r = MAP[slot];
		if (r.kind() == Kind.MAIN) target.getInventory().setItem(r.index(), stack);
		else target.setItemSlot(r.equip(), stack);
	}

	@Override public void setChanged() { target.getInventory().setChanged(); }

	/** Das Fenster schließt sich automatisch, wenn das Ziel den Server verlässt. */
	@Override public boolean stillValid(Player viewer) { return !target.isRemoved(); }

	@Override public void clearContent() { /* bewusst nichts: nie das Inventar eines anderen leeren */ }
}
