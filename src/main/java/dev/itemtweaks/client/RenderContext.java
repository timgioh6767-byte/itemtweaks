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
	public static boolean hidden() {
		return current != null && current.itemtweaks$hidden();
	}
}
