package dev.itemtweaks.client;

import dev.itemtweaks.config.Config;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;

/**
 * Steuert Drehung und Schweben OHNE die Pose-Matrix anzufassen.
 *
 * Vanilla rechnet im ItemEntityRenderer:
 *   Drehung (Radiant) = ageInTicks / 20 + bobOffset
 *   Schweben          = sin(ageInTicks / 10 + bobOffset) * 0.1 + 0.1
 * Wir wollen S (Drehung) und P (Schwebe-Phase) unabhängig vorgeben und lösen nach
 *   age' = 20 * (P - S)   und   off' = 2S - P
 * auf. Im Vanilla-Fall ergibt das exakt die Originalwerte.
 */
public final class GroundAnimator {
	private GroundAnimator() {}

	public static void apply(ItemEntityRenderState st) {
		Config c = Config.get();
		if (!c.groundActive()) return;

		float t = st.ageInTicks;
		float off = st.bobOffset;

		float s = switch (c.spinMode) {
			case VANILLA -> t / 20f + off;
			case CUSTOM -> t * c.spinSpeed / 20f + off;
			case STATIC_RANDOM -> off;
			case STATIC_ALIGNED -> 0f;
		};
		float p = switch (c.bobMode) {
			case VANILLA -> t / 10f + off;
			case CUSTOM -> t * c.bobSpeed / 10f + off;
			case OFF -> off;
		};

		st.ageInTicks = 20f * (p - s);
		st.bobOffset = 2f * s - p;
	}
}
