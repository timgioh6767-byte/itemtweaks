package dev.itemtweaks.client;

import dev.itemtweaks.config.Config;

/** Eine Karte im Hauptmenü = eine Einstellungsseite. */
public enum Page {
	GROUND("Boden-\nItems", "Animation, Neigung, Billboard und Standard-Größe gedroppter Items.",
			"boden items drop gedroppt animation neigung billboard größe drehung"),
	OVERRIDES("Pro-Item\nGrößen", "Eigene Größe und Billboard für einzelne Items am Boden.",
			"pro item größe override einzeln scale"),
	HANDS("Hand-\nGrößen", "Mainhand und Offhand getrennt skalieren (Ego-Ansicht).",
			"hand mainhand offhand größe scale"),
	BLOCKER("Drop-\nBlocker", "Verhindert versehentliches Wegwerfen ausgewählter Items.",
			"drop blocker sperre whitelist blacklist wegwerfen"),
	HIGHLIGHT("Item\nHighlighter", "Farbige Slot-Hintergründe für bestimmte Items im Inventar.",
			"highlight highlighter farbe hintergrund inventar tag"),
	INVENTORY("Inventar-\nÜbersicht", "Zusammenfassung aller Items plus rechtes Panel für angepinnte Items.",
			"inventar übersicht summary pin angepinnt"),
	LOOK("Look &\nHUD", "Akzentfarbe, Stil, Transparenz und HUD-Anzeige.",
			"look design farbe stil transparenz hud akzent");

	public final String title;
	public final String desc;
	public final String keywords;

	Page(String title, String desc, String keywords) {
		this.title = title;
		this.desc = desc;
		this.keywords = keywords;
	}

	/** Icon-Index (entspricht der Reihenfolge in Theme.ICONS). */
	public int icon() { return ordinal(); }

	/** Titel in einer Zeile, z. B. "Boden-Items". */
	public String flatTitle() { return title.replace("-\n", "-").replace("\n", " "); }

	/** Zeigt der Status-Punkt auf der Karte "aktiv"? */
	public boolean active(Config c) {
		return switch (this) {
			case GROUND -> c.groundEnabled;
			case OVERRIDES -> !c.itemOverrides.isEmpty();
			case HANDS -> c.mainHandScale != 1f || c.offHandScale != 1f;
			case BLOCKER -> c.blockerEnabled;
			case HIGHLIGHT -> c.highlighterEnabled;
			case INVENTORY -> c.summaryEnabled || c.pinnedPanelEnabled;
			case LOOK -> c.hudEnabled;
		};
	}
}
