package dev.itemtweaks.client;

import dev.itemtweaks.config.Config;

import java.util.ArrayList;
import java.util.List;

/** Eine Einstellungsseite. Seiten mit card=true erscheinen als Kachel im Hauptmenü, die anderen sind Unterseiten. */
public enum Page {
	GROUND("Gedroppte\nItems", "Drehen, Schweben, Liegen, Blickrichtung zum Spieler, Größe und Ausblenden von Items am Boden.",
			"boden gedroppt items drop drehen schweben liegen neigung blick anschauen billboard spieler größe filter ausblenden", 0, true),
	HANDS("Hand-\nGrößen", "Größe von Mainhand und Offhand einstellen (Ego-Ansicht).",
			"hand mainhand offhand größe scale", 1, true),
	BLOCKER("Drop-\nBlocker", "Verhindert versehentliches Wegwerfen ausgewählter Items.",
			"drop blocker sperre wegwerfen whitelist blacklist", 2, true),
	HIGHLIGHT("Item\nHighlighter", "Farbige Slot-Hintergründe für bestimmte Items im Inventar.",
			"highlight highlighter farbe hintergrund inventar tag", 3, true),
	INVENTORY("Inventar-\nÜbersicht", "Zeigt eine Übersicht aller Items und ein Panel für angepinnte Items.",
			"inventar übersicht summary pin angepinnt", 4, true),
	SORT("Inventar &\nSortierung", "Inventar-Layout speichern und wiederherstellen oder nach einem Preset sortieren.",
			"sortieren sortierung preset layout kopieren speichern snapshot inventar ordnen aufräumen hotbar keybind taste", 7, true),
	INVSEE("Spieler-\nInventar", "Erkennt Spieler in der Nähe und öffnet per Taste deren Inventar (/invsee).",
			"spieler inventar invsee ansehen nähe ziel radius taste befehl", 8, true),
	LOOK("Look &\nHUD", "Akzentfarbe, Stil, Transparenz und HUD-Anzeige.",
			"look design farbe stil transparenz hud akzent", 5, true),

	// --- Unterseiten (keine eigene Kachel) ---
	OVERRIDES("Einzelne\nGrößen", "Eigene Größe für einzelne gedroppte Items.", "", 0, false),
	FILTER("Boden-\nFilter", "Bestimmte Items am Boden nicht zeichnen.", "", 6, false),
	SORT_EDIT("Preset\nbearbeiten", "Reihenfolge des Sortier-Presets festlegen.", "", 7, false);

	public final String title;
	public final String desc;
	public final String keywords;
	public final int icon;
	public final boolean card;

	Page(String title, String desc, String keywords, int icon, boolean card) {
		this.title = title;
		this.desc = desc;
		this.keywords = keywords;
		this.icon = icon;
		this.card = card;
	}

	public int icon() { return icon; }

	public static List<Page> cards() {
		List<Page> out = new ArrayList<>();
		for (Page p : values()) if (p.card) out.add(p);
		return out;
	}

	/** Titel in einer Zeile, z. B. "Boden-Items". */
	public String flatTitle() { return title.replace("-\n", "-").replace("\n", " "); }

	/** Zeigt der Status-Punkt auf der Karte "aktiv"? */
	public boolean active(Config c) {
		return switch (this) {
			case GROUND -> c.groundEnabled || c.faceMode != Config.FaceMode.OFF || c.groundFilter != Config.GroundFilter.OFF;
			case HANDS -> c.mainHandScale != 1f || c.offHandScale != 1f;
			case BLOCKER -> c.blockerEnabled;
			case HIGHLIGHT -> c.highlighterEnabled;
			case INVENTORY -> c.summaryEnabled || c.pinnedPanelEnabled;
			case SORT -> c.sortButtonEnabled;
			case INVSEE -> c.invseeEnabled;
			case LOOK -> c.hudEnabled;
			case OVERRIDES -> !c.itemOverrides.isEmpty();
			case FILTER -> c.groundFilter != Config.GroundFilter.OFF;
			case SORT_EDIT -> true;
		};
	}
}
