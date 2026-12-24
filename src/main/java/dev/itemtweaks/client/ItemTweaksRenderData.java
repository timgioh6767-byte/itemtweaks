package dev.itemtweaks.client;

/**
 * Wird per Mixin auf ItemEntityRenderState gesetzt. Beim Extrahieren (pro Frame, pro Item) berechnen wir
 * Größe, Filter-Ergebnis und Blickrichtung; beim Zeichnen (submit) gibt es nur noch den State, daher liegen die Werte dort.
 */
public interface ItemTweaksRenderData {
	float itemtweaks$scale();
	void itemtweaks$setScale(float scale);
	boolean itemtweaks$hidden();
	void itemtweaks$setHidden(boolean hidden);

	/** true = Item soll zur Kamera ausgerichtet werden. */
	boolean itemtweaks$face();
	/** Ziel-Yaw in Radiant (Drehung um die Hochachse). */
	float itemtweaks$faceYaw();
	/** Ziel-Neigung in Grad (0 = aufrecht, nur bei Modus "Komplett"). */
	float itemtweaks$facePitch();
	void itemtweaks$setFace(boolean face, float yawRad, float pitchDeg);
}
