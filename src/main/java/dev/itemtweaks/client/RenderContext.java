package dev.itemtweaks.client;

import dev.itemtweaks.config.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.world.entity.Entity;

/**
 * Hält die Daten des Items, das gerade in ItemEntityRenderer#submit gezeichnet wird.
 * submit läuft synchron auf dem Render-Thread, daher genügt ein statisches Feld (begin/end).
 */
public final class RenderContext {
	private static ItemTweaksRenderData current;
	private RenderContext() {}

	public static void begin(ItemEntityRenderState state) {
		current = state instanceof ItemTweaksRenderData d ? d : null;
	}

	public static void end() { current = null; }

	public static float scale() {
		return current != null ? current.itemtweaks$scale() : Config.get().droppedItemScale;
	}

	public static Config.Billboard billboard() {
		return current != null ? current.itemtweaks$billboard() : Config.get().billboard;
	}

	private static float partialTick() {
		return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true);
	}

	/** Blickrichtung (Yaw) der Kamera in Grad. */
	public static float cameraYaw() {
		Entity e = Minecraft.getInstance().getCameraEntity();
		return e == null ? 0f : e.getViewYRot(partialTick());
	}

	/** Blickneigung (Pitch) der Kamera in Grad; positiv = nach unten. */
	public static float cameraPitch() {
		Entity e = Minecraft.getInstance().getCameraEntity();
		return e == null ? 0f : e.getViewXRot(partialTick());
	}
}
