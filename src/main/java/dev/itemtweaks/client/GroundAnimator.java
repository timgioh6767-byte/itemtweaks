package dev.itemtweaks.client;

import dev.itemtweaks.config.Config;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;

/**
 * Steuert Drehung und Schweben OHNE die Pose-Matrix anzufassen.
 *
 * Vanilla rechnet im ItemEntityRenderer:
 *   Drehung (Radiant) = ageInTicks / 20 + bobOffset
 *   Schweben          = sin(ageInTicks / 10 + bobOffset) * 0.1 + 0.1
 * Wir geben Drehung S und Schwebe-Phase P unabhängig vor und lösen nach
 *   age' = 20 * (P - S)   und   off' = 2S - P
 * auf. Bei Tempo 1/1 ergibt das exakt die Originalwerte; Tempo 0 hält den jeweiligen Teil an.
 */
public final class GroundAnimator {
	private GroundAnimator() {}

	public static void apply(ItemEntityRenderState st) {
		Config c = Config.get();
		if (!c.groundActive()) return;

		float t = st.ageInTicks;
		float off = st.bobOffset;
		float s = t * c.spinSpeed / 20f + off;
		float p = t * c.bobSpeed / 10f + off;

		st.ageInTicks = 20f * (p - s);
		st.bobOffset = 2f * s - p;
	}
}
