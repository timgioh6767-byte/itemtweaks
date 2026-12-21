package dev.itemtweaks.client;

/** Wird per Mixin auf ItemEntityRenderState gesetzt: trägt Größe und Filter-Ergebnis pro gedropptem Item. */
public interface ItemTweaksRenderData {
	float itemtweaks$scale();
	void itemtweaks$setScale(float scale);
	boolean itemtweaks$hidden();
	void itemtweaks$setHidden(boolean hidden);
}
