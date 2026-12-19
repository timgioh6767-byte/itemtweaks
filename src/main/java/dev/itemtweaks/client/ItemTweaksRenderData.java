package dev.itemtweaks.client;

import dev.itemtweaks.config.Config;

/** Wird per Mixin auf ItemEntityRenderState gesetzt: trägt Größe und Billboard-Modus pro gedropptem Item. */
public interface ItemTweaksRenderData {
	float itemtweaks$scale();
	Config.Billboard itemtweaks$billboard();
	void itemtweaks$set(float scale, Config.Billboard billboard);
}
