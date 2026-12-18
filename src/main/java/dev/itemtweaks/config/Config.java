package dev.itemtweaks.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Alle Einstellungen; wird als config/itemtweaks.json gespeichert. */
public final class Config {
	public enum SpinMode {
		VANILLA("Vanilla"), CUSTOM("Eigene Geschw."), STATIC_RANDOM("Statisch (zufällig)"), STATIC_ALIGNED("Statisch (gerade)");
		public final String label;
		SpinMode(String l) { label = l; }
	}
	public enum BobMode {
		VANILLA("Vanilla"), CUSTOM("Eigene Geschw."), OFF("Aus");
		public final String label;
		BobMode(String l) { label = l; }
	}
	public enum DropDir {
		VANILLA("Vanilla"), FORWARD("Vorwärts"), BACKWARD("Rückwärts"), LEFT("Links"), RIGHT("Rechts"), UP("Nach oben"), AT_FEET("Vor die Füße");
		public final String label;
		DropDir(String l) { label = l; }
	}
	public enum BlockMode {
		BLACKLIST("Liste = gesperrt"), WHITELIST("Liste = erlaubt");
		public final String label;
		BlockMode(String l) { label = l; }
	}
	public enum Style {
		MODERN("Modern"), CLASSIC("Klassisch"), NEON("Neon"), MINIMAL("Minimal");
		public final String label;
		Style(String l) { label = l; }
	}
	public enum Corner {
		TOP_LEFT("Oben links"), TOP_RIGHT("Oben rechts"), BOTTOM_LEFT("Unten links"), BOTTOM_RIGHT("Unten rechts");
		public final String label;
		Corner(String l) { label = l; }
	}

	// --- Boden-Items ---
	public boolean groundEnabled = true;
	public SpinMode spinMode = SpinMode.VANILLA;
	public float spinSpeed = 1.0f;     // -4 .. 4
	public BobMode bobMode = BobMode.VANILLA;
	public float bobSpeed = 1.0f;      // 0 .. 4
	public boolean flat = false;       // Item liegt flach auf dem Boden
	public float flatOffset = -0.28f;  // Höhenkorrektur im Flach-Modus
	public float itemScale = 1.0f;     // 0.25 .. 4
	public DropDir dropDir = DropDir.VANILLA;
	public float dropPower = 1.0f;     // 0 .. 4

	// --- Drop-Blocker ---
	public boolean blockerEnabled = false;
	public BlockMode blockMode = BlockMode.BLACKLIST;
	public List<String> blockedItems = new ArrayList<>();

	// --- Look ---
	public int accentR = 79, accentG = 195, accentB = 247;
	public Style style = Style.MODERN;
	public float guiOpacity = 0.85f;
	public boolean hudEnabled = true;
	public Corner hudCorner = Corner.TOP_LEFT;
	public float hudOpacity = 0.6f;

	public int accent() { return 0xFF000000 | (accentR & 255) << 16 | (accentG & 255) << 8 | (accentB & 255); }

	// ---------------------------------------------------------------
	private static final Logger LOG = LoggerFactory.getLogger("itemtweaks");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static Config instance = new Config();

	public static Config get() { return instance; }

	private static Path path() { return FabricLoader.getInstance().getConfigDir().resolve("itemtweaks.json"); }

	public static void load() {
		Path p = path();
		if (!Files.exists(p)) { save(); return; }
		try (Reader r = Files.newBufferedReader(p)) {
			Config c = GSON.fromJson(r, Config.class);
			if (c != null) { c.sanitize(); instance = c; }
		} catch (Exception e) {
			LOG.error("Konnte Config nicht laden, nutze Defaults", e);
		}
	}

	public static void save() {
		try {
			Path p = path();
			Files.createDirectories(p.getParent());
			Files.writeString(p, GSON.toJson(instance));
		} catch (Exception e) {
			LOG.error("Konnte Config nicht speichern", e);
		}
	}

	public static void reset() { instance = new Config(); save(); }

	private void sanitize() {
		if (blockedItems == null) blockedItems = new ArrayList<>();
		if (spinMode == null) spinMode = SpinMode.VANILLA;
		if (bobMode == null) bobMode = BobMode.VANILLA;
		if (dropDir == null) dropDir = DropDir.VANILLA;
		if (blockMode == null) blockMode = BlockMode.BLACKLIST;
		if (style == null) style = Style.MODERN;
		if (hudCorner == null) hudCorner = Corner.TOP_LEFT;
		itemScale = Math.max(0.05f, Math.min(8f, itemScale));
	}
}
