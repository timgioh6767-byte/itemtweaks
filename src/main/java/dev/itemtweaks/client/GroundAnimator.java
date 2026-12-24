package dev.itemtweaks.client;

import dev.itemtweaks.config.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;

/**
 * Steuert Drehung, Schweben und Blickrichtung gedroppter Items über den Render-State, OHNE die Pose anzufassen.
 *
 * Vanilla rechnet im ItemEntityRenderer:
 *   Drehung (Radiant) = ageInTicks / 20 + bobOffset
 *   Schweben          = sin(ageInTicks / 10 + bobOffset) * 0.1 + 0.1
 * Wir geben Drehung S und Schwebe-Phase P unabhängig vor und lösen nach
 *   age' = 20 * (P - S)   und   off' = 2S - P
 * auf. Bei Tempo 1/1 ergibt das exakt die Originalwerte; Tempo 0 hält den jeweiligen Teil an.
 *
 * Blickrichtung ("Items schauen mich an"): S wird auf den Kamera-Yaw festgelegt. Dadurch wirkt sie schon allein
 * über diesen Weg und hängt von keinem Pose-Eingriff ab. Nur die Neigung (Modus "Komplett") braucht zusätzlich
 * den Pose-Hook im Mixin.
 */
public final class GroundAnimator {
	private GroundAnimator() {}

	public static void apply(ItemEntityRenderState st, ItemEntity entity, float partialTick) {
		Config c = Config.get();
		boolean tweaks = c.groundActive();

		// --- Blickrichtung zur Kamera bestimmen ---
		boolean face = false;
		float yawRad = 0f, pitchDeg = 0f;
		if (c.modEnabled && c.faceMode != Config.FaceMode.OFF) {
			Entity cam = Minecraft.getInstance().getCameraEntity();
			if (cam != null) {
				double r = c.faceRange;
				if (r <= 0.5 || entity.distanceToSqr(cam) <= r * r) {
					face = true;
					// Vorderseite (+Z) zeigt entgegen der Blickrichtung: Winkel = 180 Grad - Kamera-Yaw
					yawRad = (float) Math.toRadians(180.0 - cam.getViewYRot(partialTick));
					if (c.faceMode == Config.FaceMode.FULL) {
						// nur nach hinten neigen (Blick nach unten); begrenzt, damit das Item nie unter den Boden kippt
						pitchDeg = Math.max(0f, Math.min(80f, cam.getViewXRot(partialTick)));
					}
				}
			}
		}
		if (st instanceof ItemTweaksRenderData d) d.itemtweaks$setFace(face, yawRad, pitchDeg);

		if (!tweaks && !face) return;
		float t = st.ageInTicks;
		float off = st.bobOffset;
		float s = t * (tweaks ? c.spinSpeed : 1f) / 20f + off;
		float p = t * (tweaks ? c.bobSpeed : 1f) / 10f + off;
		if (face) s = yawRad;

		st.ageInTicks = 20f * (p - s);
		st.bobOffset = 2f * s - p;
	}
}
