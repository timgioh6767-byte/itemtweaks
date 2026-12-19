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
	/** INHERIT gilt nur für Pro-Item-Einträge ("globale Einstellung verwenden"). */
	public enum Billboard {
		INHERIT("Std."), OFF("Aus"), YAW("Seitlich"), FULL("Voll");
		public final String label;
		Billboard(String l) { label = l; }
	}
	public enum BlockMode {
		BLACKLIST("Liste = gesperrt"), WHITELIST("Liste = erlaubt");
		public final String label;
		BlockMode(String l) { label = l; }
	}
	public enum Style {
		MODERN("Clean Tech"), CLASSIC("Vanilla+"), NEON("Neon"), MINIMAL("Minimal");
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

	/** Eigene Einstellungen für ein bestimmtes gedropptes Item (nach Registry-ID). */
	public static final class ItemOverride {
		public String id = "minecraft:stone";
		public float scale = 1.0f;
		public Billboard billboard = Billboard.INHERIT;
	}

	// --- Global (untere Leiste im Hauptmenü) ---
	public boolean modEnabled = true;   // Hauptschalter: aus = Mod wirkt nirgends
	public float hubScale = 1.0f;       // Kartengröße im Hauptmenü (0.8 .. 1.3)

	// --- Gedroppte Items (Darstellung) ---
	public boolean groundEnabled = true;
	public SpinMode spinMode = SpinMode.VANILLA;
	public float spinSpeed = 1.0f;     // -4 .. 4
	public BobMode bobMode = BobMode.VANILLA;
	public float bobSpeed = 1.0f;      // 0 .. 4
	public float tiltDegrees = 0f;     // 0 = stehend wie Vanilla, 90 = flach liegend
	public float lieOffset = -0.28f;   // Höhenkorrektur beim Liegen (wird mit der Neigung skaliert)
	public Billboard billboard = Billboard.OFF; // global: OFF / YAW (seitlich) / FULL (Yaw + Pitch)
	public float droppedItemScale = 1.0f;       // Standardgröße für Items ohne eigenen Eintrag
	public List<ItemOverride> itemOverrides = new ArrayList<>();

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

	/** Boden-Tweaks sind nur aktiv, wenn die Mod an ist UND der Boden-Schalter an ist. */
	public boolean groundActive() { return modEnabled && groundEnabled; }

	// ---------- Pro-Item-Auflösung ----------
	public ItemOverride findOverride(String id) {
		for (ItemOverride o : itemOverrides) if (o.id.equals(id)) return o;
		return null;
	}

	public float scaleFor(String id) {
		ItemOverride o = findOverride(id);
		return o != null ? o.scale : droppedItemScale;
	}

	public Billboard billboardFor(String id) {
		ItemOverride o = findOverride(id);
		return (o != null && o.billboard != Billboard.INHERIT) ? o.billboard : billboard;
	}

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
			Config c = GSON.fromJson(r, Config.class); // unbekannte Alt-Felder werden ignoriert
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
		if (itemOverrides == null) itemOverrides = new ArrayList<>();
		highlights.removeIf(e -> e == null || e.target == null);
		itemOverrides.removeIf(o -> o == null || o.id == null);
		for (ItemOverride o : itemOverrides) {
			if (o.billboard == null) o.billboard = Billboard.INHERIT;
			o.scale = Math.max(0.05f, Math.min(8f, o.scale));
		}
		if (spinMode == null) spinMode = SpinMode.VANILLA;
		if (bobMode == null) bobMode = BobMode.VANILLA;
		if (blockMode == null) blockMode = BlockMode.BLACKLIST;
		if (style == null) style = Style.MODERN;
		if (hudCorner == null) hudCorner = Corner.TOP_LEFT;
		if (billboard == null || billboard == Billboard.INHERIT) billboard = Billboard.OFF;
		hubScale = Math.max(0.8f, Math.min(1.3f, hubScale));
		tiltDegrees = Math.max(0f, Math.min(90f, tiltDegrees));
		droppedItemScale = Math.max(0.05f, Math.min(8f, droppedItemScale));
		mainHandScale = Math.max(0.05f, Math.min(4f, mainHandScale));
		offHandScale = Math.max(0.05f, Math.min(4f, offHandScale));
	}
}
