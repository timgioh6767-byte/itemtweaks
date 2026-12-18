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

	/** Ein Eintrag des Item Highlighters. target = Item-ID ("minecraft:diamond") oder Tag ("#minecraft:logs"). */
	public static final class HighlightEntry {
		public String target = "minecraft:diamond";
		public boolean enabled = true;
		public int r = 255, g = 215, b = 0, a = 110;

		public int argb() { return (a & 255) << 24 | (r & 255) << 16 | (g & 255) << 8 | (b & 255); }
		public String hex() { return String.format("#%02X%02X%02X%02X", r & 255, g & 255, b & 255, a & 255); }
	}

	// --- Boden-Items ---
	public boolean groundEnabled = true;
	public SpinMode spinMode = SpinMode.VANILLA;
	public float spinSpeed = 1.0f;     // -4 .. 4
	public BobMode bobMode = BobMode.VANILLA;
	public float bobSpeed = 1.0f;      // 0 .. 4
	public boolean flat = false;       // Item liegt flach auf dem Boden
	public float flatOffset = -0.28f;  // Höhenkorrektur im Flach-Modus
	public float droppedItemScale = 1.0f; // Größe gedroppter Items (nur Darstellung, Hitbox bleibt gleich)

	// --- Hand-Items (Ego-Perspektive) ---
	public float mainHandScale = 1.0f;
	public float offHandScale = 1.0f;

	// --- Drop-Blocker ---
	public boolean blockerEnabled = false;
	public BlockMode blockMode = BlockMode.BLACKLIST;
	public List<String> blockedItems = new ArrayList<>();

	// --- Item Highlighter ---
	public boolean highlighterEnabled = true;
	public List<HighlightEntry> highlights = new ArrayList<>();

	// --- Inventory Summary ---
	public boolean summaryEnabled = true;
	public boolean pinnedPanelEnabled = true;
	public List<String> pinnedItems = new ArrayList<>();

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
			Config c = GSON.fromJson(r, Config.class); // unbekannte Alt-Felder (z. B. dropDir) werden ignoriert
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
		if (pinnedItems == null) pinnedItems = new ArrayList<>();
		if (highlights == null) highlights = new ArrayList<>();
		highlights.removeIf(e -> e == null || e.target == null);
		if (spinMode == null) spinMode = SpinMode.VANILLA;
		if (bobMode == null) bobMode = BobMode.VANILLA;
		if (blockMode == null) blockMode = BlockMode.BLACKLIST;
		if (style == null) style = Style.MODERN;
		if (hudCorner == null) hudCorner = Corner.TOP_LEFT;
		droppedItemScale = Math.max(0.05f, Math.min(8f, droppedItemScale));
		mainHandScale = Math.max(0.05f, Math.min(4f, mainHandScale));
		offHandScale = Math.max(0.05f, Math.min(4f, offHandScale));
	}
}
