package dev.itemtweaks.server;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;

/** Einstellungen des Server-Befehls. Datei: config/itemtweaks-server.json (wird beim Start gelesen). */
public final class ServerConfig {
	public enum Permission { EVERYONE, GAMEMASTER, ADMIN, OWNER }

	public boolean enableCommand = true;      // false = /invsee wird nicht registriert (z. B. wenn ein Plugin ihn schon hat)
	public String commandName = "invsee";     // z. B. "inv"
	public Permission permission = Permission.GAMEMASTER; // wer den Befehl benutzen darf (GAMEMASTER = OP-Level 2)
	public boolean readOnly = true;           // true = nur ansehen, false = Items verschieben erlaubt
	public boolean allowSelf = false;         // eigenes Inventar über den Befehl öffnen

	private static final Logger LOG = LoggerFactory.getLogger("itemtweaks");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static ServerConfig instance = new ServerConfig();

	public static ServerConfig get() { return instance; }

	private static Path path() { return FabricLoader.getInstance().getConfigDir().resolve("itemtweaks-server.json"); }

	public static void load() {
		Path p = path();
		if (Files.exists(p)) {
			try (Reader r = Files.newBufferedReader(p)) {
				ServerConfig c = GSON.fromJson(r, ServerConfig.class);
				if (c != null) instance = c;
			} catch (Exception e) {
				LOG.error("Konnte Server-Config nicht lesen, nutze Standardwerte", e);
			}
		}
		instance.sanitize();
		save();
	}

	private static void save() {
		try {
			Files.createDirectories(path().getParent());
			Files.writeString(path(), GSON.toJson(instance));
		} catch (Exception e) {
			LOG.error("Konnte Server-Config nicht speichern", e);
		}
	}

	private void sanitize() {
		if (commandName == null || !commandName.matches("[a-z0-9_]{1,32}")) commandName = "invsee";
		if (permission == null) permission = Permission.GAMEMASTER;
	}
}
