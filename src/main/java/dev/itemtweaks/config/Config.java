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
import java.util.Arrays;
import java.util.List;

/** Alle Einstellungen; wird als config/itemtweaks.json gespeichert. */
public final class Config {
	public enum BlockMode {
		BLACKLIST("Diese sperren"), WHITELIST("Nur diese erlauben");
		public final String label;
		BlockMode(String l) { label = l; }
	}
	/** Blickrichtung gedroppter Items: wie Vanilla, nur seitlich zur Kamera oder zusätzlich nach oben/unten geneigt. */
	public enum FaceMode {
		OFF("Aus"), YAW("Nur Yaw"), FULL("Komplett");
		public final String label;
		FaceMode(String l) { label = l; }
	}
	/** Welche gedroppten Items am Boden gezeichnet werden. */
	public enum GroundFilter {
		OFF("Alle zeigen"), HIDE_LISTED("Diese ausblenden"), SHOW_ONLY_LISTED("Nur diese zeigen");
		public final String label;
		GroundFilter(String l) { label = l; }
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

	/** Modul Spieler-Inventar: wen bevorzugt das Ziel-Tracking wählt. */
	public enum InvseePriority {
		NEAREST("Nächster"), LOOKING_AT("Fadenkreuz");
		public final String label;
		InvseePriority(String l) { label = l; }
	}
	/** Modul Spieler-Inventar: wo die Ziel-Anzeige erscheint. */
	public enum InvseeHud {
		OFF("Aus"), OVERLAY("Unter Fadenkreuz"), ACTION_BAR("Über Hotbar");
		public final String label;
		InvseeHud(String l) { label = l; }
	}

	/** Ein Eintrag des Item Highlighters. target = Item-ID ("minecraft:diamond") oder Tag ("#minecraft:logs"). */
	public static final class HighlightEntry {
		public String target = "minecraft:diamond";
		public boolean enabled = true;
		public int r = 255, g = 215, b = 0, a = 110;

		public int argb() { return (a & 255) << 24 | (r & 255) << 16 | (g & 255) << 8 | (b & 255); }
		public String hex() { return String.format("#%02X%02X%02X%02X", r & 255, g & 255, b & 255, a & 255); }
	}

	/** Eigene Größe für ein bestimmtes gedropptes Item (nach Registry-ID). */
	public static final class ItemOverride {
		public String id = "minecraft:stone";
		public float scale = 1.0f;
	}

	/**
	 * Sortier-Preset. order = Prioritätsliste: Item-ID ("minecraft:diamond"), Tag ("#minecraft:logs")
	 * oder Kategorie ("$waffen", "$werkzeuge", "$ruestung", "$essen", "$bloecke", "$sonstiges").
	 * Alles, was auf keinen Eintrag passt, kommt danach (nach Kategorie, dann alphabetisch).
	 */
	public static final class SortPreset {
		public String name = "Standard";
		public boolean includeHotbar = false;  // Hotbar ist standardmäßig geschützt
		public boolean mergeStacks = true;     // gleiche Stacks zusammenführen
		public List<String> order = new ArrayList<>(Arrays.asList(
				"$waffen", "$werkzeuge", "$ruestung", "$essen", "$bloecke", "$sonstiges"));

		public SortPreset copy(String newName) {
			SortPreset p = new SortPreset();
			p.name = newName;
			p.includeHotbar = includeHotbar;
			p.mergeStacks = mergeStacks;
			p.order = new ArrayList<>(order);
			return p;
		}
	}

	// --- Global (untere Leiste im Hauptmenü) ---
	public boolean modEnabled = true;   // Hauptschalter: aus = Mod wirkt nirgends
	public float hubScale = 1.0f;       // Kartengröße im Hauptmenü (0.8 .. 1.3)

	// --- Boden-Items ---
	public boolean groundEnabled = true;
	public float spinSpeed = 1.0f;      // 0 = steht still, 1 = wie Vanilla, bis 4
	public float bobSpeed = 1.0f;       // 0 = schwebt nicht, 1 = wie Vanilla, bis 4
	public float tiltDegrees = 0f;      // 0 = stehend wie Vanilla, 90 = flach liegend
	public FaceMode faceMode = FaceMode.OFF;       // Items schauen den Spieler/die Kamera an (nur Darstellung)
	public float faceRange = 0f;                   // 0 = unbegrenzt, sonst nur Items innerhalb dieser Blockzahl
	public float droppedItemScale = 1.0f;          // Standardgröße gedroppter Items (nur Darstellung)
	public List<ItemOverride> itemOverrides = new ArrayList<>();
	public GroundFilter groundFilter = GroundFilter.OFF;
	public List<String> groundFilterItems = new ArrayList<>();

	// --- Hände (Ego-Ansicht) ---
	public float mainHandScale = 1.0f;
	public float offHandScale = 1.0f;

	// --- Drop-Blocker ---
	public boolean blockerEnabled = false;
	public BlockMode blockMode = BlockMode.BLACKLIST;
	public List<String> blockedItems = new ArrayList<>();

	// --- Item Highlighter ---
	public boolean highlighterEnabled = true;
	public List<HighlightEntry> highlights = new ArrayList<>();

	// --- Inventar-Übersicht ---
	public boolean summaryEnabled = true;
	public boolean pinnedPanelEnabled = true;
	public List<String> pinnedItems = new ArrayList<>();

	// --- Inventar-Sortierung ---
	public boolean sortButtonEnabled = true;
	public boolean layoutIncludeHotbar = false;    // beim Speichern eines Layouts: Hotbar mitspeichern
	public boolean layoutIncludeOffhand = false;   // beim Speichern eines Layouts: Offhand mitspeichern
	public List<SortPreset> sortPresets = defaultPresets();
	public int activeSortPreset = 0;

	// --- Spieler-Inventar (Invsee) ---
	public boolean invseeEnabled = true;                        // Modul an/aus (Spielererkennung, HUD, Tasten)
	public float invseeRadius = 6f;                             // Erkennungsradius in Blöcken (1 - 64)
	public InvseePriority invseePriority = InvseePriority.NEAREST;
	public float invseeLookAngle = 25f;                         // bei "Fadenkreuz": max. Abweichung in Grad (5 - 90)
	public boolean invseeLineOfSight = false;                   // nur Spieler ohne Block dazwischen
	public boolean invseeIgnoreInvisible = false;
	public boolean invseeIgnoreSpectators = true;
	public float invseeSwitchMargin = 0.75f;                    // Puffer gegen Flackern bei fast gleicher Entfernung
	public InvseeHud invseeHud = InvseeHud.OVERLAY;
	public boolean invseeShowWhenNone = true;                   // "Kein Spieler in Reichweite" dauerhaft zeigen
	public int invseeHudYOffset = 20;
	public String invseeCommand = "invsee {player}";            // ohne "/"; {player} = Name. z. B. "inv {player}"
	public int invseeCooldownMs = 300;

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

	public ItemOverride findOverride(String id) {
		for (ItemOverride o : itemOverrides) if (o.id.equals(id)) return o;
		return null;
	}

	public float scaleFor(String id) {
		ItemOverride o = findOverride(id);
		return o != null ? o.scale : droppedItemScale;
	}

	/** Soll dieses gedroppte Item am Boden gar nicht gezeichnet werden? (unabhängig vom Boden-Tweaks-Schalter) */
	public boolean isGroundHidden(String id) {
		if (!modEnabled) return false;
		boolean listed = groundFilterItems.contains(id);
		return switch (groundFilter) {
			case OFF -> false;
			case HIDE_LISTED -> listed;
			case SHOW_ONLY_LISTED -> !listed;
		};
	}

	public SortPreset currentSortPreset() {
		if (sortPresets.isEmpty()) sortPresets = defaultPresets();
		activeSortPreset = Math.max(0, Math.min(sortPresets.size() - 1, activeSortPreset));
		return sortPresets.get(activeSortPreset);
	}

	public static List<SortPreset> defaultPresets() {
		List<SortPreset> l = new ArrayList<>();
		l.add(new SortPreset());
		return l;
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
		if (groundFilterItems == null) groundFilterItems = new ArrayList<>();
		if (highlights == null) highlights = new ArrayList<>();
		if (itemOverrides == null) itemOverrides = new ArrayList<>();
		if (sortPresets == null || sortPresets.isEmpty()) sortPresets = defaultPresets();
		highlights.removeIf(e -> e == null || e.target == null);
		itemOverrides.removeIf(o -> o == null || o.id == null);
		sortPresets.removeIf(p -> p == null);
		if (sortPresets.isEmpty()) sortPresets = defaultPresets();
		for (SortPreset p : sortPresets) {
			if (p.name == null || p.name.isBlank()) p.name = "Preset";
			if (p.order == null) p.order = new ArrayList<>();
			p.order.removeIf(s -> s == null || s.isBlank());
		}
		for (ItemOverride o : itemOverrides) o.scale = Math.max(0.05f, Math.min(8f, o.scale));
		if (blockMode == null) blockMode = BlockMode.BLACKLIST;
		if (groundFilter == null) groundFilter = GroundFilter.OFF;
		if (faceMode == null) faceMode = FaceMode.OFF;
		faceRange = Math.max(0f, Math.min(64f, faceRange));
		if (style == null) style = Style.MODERN;
		if (hudCorner == null) hudCorner = Corner.TOP_LEFT;
		hubScale = Math.max(0.8f, Math.min(1.3f, hubScale));
		spinSpeed = Math.max(0f, Math.min(4f, spinSpeed));
		bobSpeed = Math.max(0f, Math.min(4f, bobSpeed));
		tiltDegrees = Math.max(0f, Math.min(90f, tiltDegrees));
		droppedItemScale = Math.max(0.05f, Math.min(8f, droppedItemScale));
		mainHandScale = Math.max(0.05f, Math.min(4f, mainHandScale));
		offHandScale = Math.max(0.05f, Math.min(4f, offHandScale));
		if (invseePriority == null) invseePriority = InvseePriority.NEAREST;
		if (invseeHud == null) invseeHud = InvseeHud.OVERLAY;
		if (invseeCommand == null || invseeCommand.isBlank()) invseeCommand = "invsee {player}";
		invseeRadius = Math.max(1f, Math.min(64f, invseeRadius));
		invseeLookAngle = Math.max(5f, Math.min(90f, invseeLookAngle));
		invseeSwitchMargin = Math.max(0f, Math.min(5f, invseeSwitchMargin));
		invseeHudYOffset = Math.max(-200, Math.min(200, invseeHudYOffset));
		invseeCooldownMs = Math.max(0, Math.min(5000, invseeCooldownMs));
		activeSortPreset = Math.max(0, Math.min(sortPresets.size() - 1, activeSortPreset));
	}
}
