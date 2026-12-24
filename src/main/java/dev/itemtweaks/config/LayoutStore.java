package dev.itemtweaks.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Speichert Inventar-Layouts (Snapshots) dauerhaft in config/itemtweaks_layouts.json,
 * getrennt nach Spieler (UUID). Enthält bewusst keine Minecraft-Typen: Items werden als
 * ID + optionalem Komponenten-JSON abgelegt, damit die Datei auch ohne Spiel lesbar bleibt.
 */
public final class LayoutStore {
	/** Ein gespeicherter Slot. data = ItemStack als JSON (inkl. Komponenten) oder null, dann zählt nur die Item-ID. */
	public static final class LayoutSlot {
		public int slot;      // Container-Slot: 0-8 Hotbar, 9-35 Inventar, 40 Offhand
		public String item;   // Registry-ID
		public int count;
		public String data;
	}

	public static final class Snapshot {
		public long savedAt;
		public boolean includeHotbar;
		public boolean includeOffhand;
		public List<LayoutSlot> slots = new ArrayList<>();
	}

	private static final Logger LOG = LoggerFactory.getLogger("itemtweaks");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static Map<String, Snapshot> layouts = new HashMap<>();

	private LayoutStore() {}

	private static Path path() { return FabricLoader.getInstance().getConfigDir().resolve("itemtweaks_layouts.json"); }

	public static void load() {
		Path p = path();
		if (!Files.exists(p)) return;
		try (Reader r = Files.newBufferedReader(p)) {
			Map<String, Snapshot> m = GSON.fromJson(r, new TypeToken<Map<String, Snapshot>>() {}.getType());
			layouts = m != null ? m : new HashMap<>();
			layouts.values().removeIf(s -> s == null);
			for (Snapshot s : layouts.values()) {
				if (s.slots == null) s.slots = new ArrayList<>();
				s.slots.removeIf(x -> x == null || x.item == null);
			}
		} catch (Exception e) {
			LOG.error("Konnte Layouts nicht laden", e);
		}
	}

	/** Schreibt zuerst in eine temporäre Datei und ersetzt dann die echte, damit bei einem Absturz nichts halb geschrieben bleibt. */
	public static void save() {
		try {
			Path p = path();
			Files.createDirectories(p.getParent());
			Path tmp = p.resolveSibling("itemtweaks_layouts.json.tmp");
			Files.writeString(tmp, GSON.toJson(layouts));
			Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING);
		} catch (Exception e) {
			LOG.error("Konnte Layouts nicht speichern", e);
		}
	}

	public static Snapshot get(String profileKey) { return layouts.get(profileKey); }

	public static void put(String profileKey, Snapshot s) { layouts.put(profileKey, s); }

	public static void remove(String profileKey) { layouts.remove(profileKey); }
}
