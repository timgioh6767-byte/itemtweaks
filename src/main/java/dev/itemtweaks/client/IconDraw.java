package dev.itemtweaks.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Method;

/** Zeichnet ein Item-Icon. Per Reflection, weil der Methodenname in 26.x gewechselt hat (item/renderItem). */
public final class IconDraw {
	private static Method method;
	private static boolean searched;
	private IconDraw() {}

	public static void item(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
		if (!searched) {
			searched = true;
			for (String name : new String[] {"item", "renderItem", "fakeItem"}) {
				try {
					method = GuiGraphicsExtractor.class.getMethod(name, ItemStack.class, int.class, int.class);
					break;
				} catch (NoSuchMethodException ignored) { }
			}
		}
		if (method == null) return;
		try {
			method.invoke(g, stack, x, y);
		} catch (Exception e) {
			method = null; // nicht erneut versuchen
		}
	}
}
