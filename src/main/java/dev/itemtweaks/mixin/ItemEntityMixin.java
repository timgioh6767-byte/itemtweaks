package dev.itemtweaks.mixin;

import dev.itemtweaks.config.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Drop-Richtung. Wirkt nur dort, wo der Server im selben Spiel läuft (Einzelspieler / LAN-Host),
 * weil die Wurfgeschwindigkeit vom Server bestimmt wird. Wir erkennen "frisch von mir geworfen" daran:
 * Alter 0, Aufhebe-Verzögerung ~40 und der lokale Spieler direkt daneben.
 */
@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {
	@Shadow private int age;
	@Shadow private int pickupDelay;

	@Inject(method = "tick", at = @At("HEAD"))
	private void itemtweaks$dropDirection(CallbackInfo ci) {
		Config c = Config.get();
		if (!c.groundEnabled || (c.dropDir == Config.DropDir.VANILLA && c.dropPower == 1f)) return;
		if (this.age != 0 || this.pickupDelay < 30) return;

		ItemEntity self = (ItemEntity) (Object) this;
		if (self.level().isClientSide()) return;
		LocalPlayer lp = Minecraft.getInstance().player;
		if (lp == null) return;

		boolean mine = false;
		for (Player p : self.level().players()) {
			if (p.getUUID().equals(lp.getUUID()) && p.distanceToSqr(self) < 4.0) { mine = true; break; }
		}
		if (!mine) return;

		Vec3 v = self.getDeltaMovement();
		double k = c.dropPower;
		Vec3 out = switch (c.dropDir) {
			case VANILLA, FORWARD -> v.scale(k);
			case BACKWARD -> new Vec3(-v.x * k, v.y, -v.z * k);
			case RIGHT -> new Vec3(-v.z * k, v.y, v.x * k);
			case LEFT -> new Vec3(v.z * k, v.y, -v.x * k);
			case UP -> new Vec3(0, 0.35 * Math.max(k, 0.1), 0);
			case AT_FEET -> Vec3.ZERO;
		};
		self.setDeltaMovement(out);
	}
}
