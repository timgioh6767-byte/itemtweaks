package dev.itemtweaks.client;

import dev.itemtweaks.config.Config;

import java.util.ArrayList;
import java.util.List;

/** Eine Einstellungsseite. Seiten mit card=true erscheinen als Kachel im Hauptmenü. */
public enum Page {
	GROUND("Boden-\nItems", "Drehen, Schweben und Liegen gedroppter Items einstellen.",
			"boden items drop gedroppt drehen schweben liegen neigung animation", 0, true),
	SIZES("Item-\nGrößen", "Größe gedroppter Items sowie von Mainhand und Offhand einstellen.",
			"größe scale hand mainhand offhand gedroppt einzelne items", 1, true),
	BLOCKER("Drop-\nBlocker", "Verhindert versehentliches Wegwerfen ausgewählter Items.",
			"drop blocker sperre wegwerfen whitelist blacklist", 2, true),
	HIGHLIGHT("Item\nHighlighter", "Farbige Slot-Hintergründe für bestimmte Items im Inventar.",
			"highlight highlighter farbe hintergrund inventar tag", 3, true),
	INVENTORY("Inventar-\nÜbersicht", "Zeigt eine Übersicht aller Items und ein Panel für angepinnte Items.",
			"inventar übersicht summary pin angepinnt", 4, true),
	LOOK("Look &\nHUD", "Akzentfarbe, Stil, Transparenz und HUD-Anzeige.",
			"look design farbe stil transparenz hud akzent", 5, true),
	/** Unterseite von "Item-Größen", keine eigene Kachel. */
	OVERRIDES("Einzelne\nItems", "Eigene Größe für einzelne gedroppte Items.", "", 1, false);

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

	/** Alle Seiten, die als Kachel im Hauptmenü angezeigt werden. */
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
			case GROUND -> c.groundEnabled;
			case SIZES -> c.droppedItemScale != 1f || c.mainHandScale != 1f || c.offHandScale != 1f || !c.itemOverrides.isEmpty();
			case BLOCKER -> c.blockerEnabled;
			case HIGHLIGHT -> c.highlighterEnabled;
			case INVENTORY -> c.summaryEnabled || c.pinnedPanelEnabled;
			case LOOK -> c.hudEnabled;
			case OVERRIDES -> !c.itemOverrides.isEmpty();
		};
	}
}
