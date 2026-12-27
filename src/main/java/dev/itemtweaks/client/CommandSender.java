package dev.itemtweaks.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;
import java.util.regex.Pattern;

/**
 * Schickt einen Befehl wie eine Chat-Eingabe ("/..." ohne den Schrägstrich) an den Server.
 * Der Methodenname im Netzwerk-Handler hat sich zwischen Versionen geändert (sendCommand / sendChatCommand),
 * daher wird er per Reflection gesucht. Aufruf nur auf dem Client-Thread.
 */
public final class CommandSender {
	private static final Logger LOG = LoggerFactory.getLogger("itemtweaks");
	/** Erlaubt normale Namen sowie Bedrock-Präfixe (".Name"); verhindert, dass ein Name den Befehl verändert. */
	private static final Pattern SAFE_NAME = Pattern.compile("[A-Za-z0-9_.\\-]{1,32}");

	private CommandSender() {}

	public static boolean isSafeName(String name) {
		return name != null && SAFE_NAME.matcher(name).matches();
	}

	public static String build(String template, String playerName) {
		String t = template.trim();
		while (t.startsWith("/")) t = t.substring(1);
		if (!t.contains("{player}")) t = t + " {player}";
		return t.replace("{player}", playerName);
	}

	public static boolean send(Minecraft mc, String command) {
		ClientPacketListener conn = mc.getConnection();
		if (conn == null) return false;
		for (String name : new String[] {"sendCommand", "sendChatCommand", "sendUnsignedCommand"}) {
			try {
				Method m = ClientPacketListener.class.getMethod(name, String.class);
				m.invoke(conn, command);
				return true;
			} catch (NoSuchMethodException ignored) {
				// nächsten Namen probieren
			} catch (Exception e) {
				LOG.error("Befehl konnte nicht gesendet werden", e);
				return false;
			}
		}
		LOG.error("Keine passende Methode zum Senden von Befehlen gefunden");
		return false;
	}
}
