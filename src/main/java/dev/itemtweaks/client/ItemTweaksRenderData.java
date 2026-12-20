package dev.itemtweaks.client;

/** Wird per Mixin auf ItemEntityRenderState gesetzt: trägt die Größe pro gedropptem Item. */
public interface ItemTweaksRenderData {
	float itemtweaks$scale();
	void itemtweaks$setScale(float scale);
}
