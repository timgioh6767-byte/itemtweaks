package dev.itemtweaks.client;

import dev.itemtweaks.config.Config;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;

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

	/** true = dieses Item wird laut Boden-Filter nicht gezeichnet. */
	public static boolean hidden() { return current != null && current.itemtweaks$hidden(); }

	public static boolean face() { return current != null && current.itemtweaks$face(); }
	public static float faceYawRad() { return current != null ? current.itemtweaks$faceYaw() : 0f; }
	public static float facePitchDeg() { return current != null ? current.itemtweaks$facePitch() : 0f; }
}
