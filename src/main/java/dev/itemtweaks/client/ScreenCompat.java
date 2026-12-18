package dev.itemtweaks.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;

/**
 * Screen öffnen. Der Methodenname hat sich zwischen 26.1/26.2/26.3 mehrfach geändert
 * (Minecraft#setScreen / setScreenAndShow / Gui#setScreen), daher per Reflection mit Fallbacks.
 */
public final class ScreenCompat {
	private static final Logger LOG = LoggerFactory.getLogger("itemtweaks");
	private ScreenCompat() {}

	public static void open(Screen screen) {
		Minecraft mc = Minecraft.getInstance();
		for (String name : new String[] {"setScreenAndShow", "setScreen"}) {
			if (tryInvoke(Minecraft.class, mc, name, screen)) return;
		}
		if (tryInvoke(mc.gui.getClass(), mc.gui, "setScreen", screen)) return;
		LOG.error("Konnte Screen nicht öffnen: keine passende setScreen-Methode gefunden");
	}

	private static boolean tryInvoke(Class<?> cls, Object target, String name, Screen screen) {
		try {
			Method m = cls.getMethod(name, Screen.class);
			m.invoke(target, screen);
			return true;
		} catch (NoSuchMethodException e) {
			return false;
		} catch (Exception e) {
			LOG.error("setScreen fehlgeschlagen", e);
			return true;
		}
	}
}
