# Item Tweaks 1.6.0 (Fabric, Minecraft 26.3)

Taste **O** öffnet das Kachel-Menü (Suche oben, globale Aktionen unten). Ein Klick auf eine Karte öffnet die Einstellungen dieser Funktion, **Esc** führt zurück.

- **Boden-Items:** Drehen, Schweben, Liegen, Standard-Größe; Unterseiten "Einzelne Größen" und "Boden-Filter" (Items am Boden ausblenden)
- **Hand-Größen:** Mainhand und Offhand getrennt (Ego-Ansicht)
- **Drop-Blocker:** Items sperren oder nur bestimmte erlauben
- **Item Highlighter:** Slot-Hintergrundfarbe pro Item/Tag, Farbfelder + Deckkraft
- **Inventar-Übersicht:** Übersicht links, angepinnte Items rechts
- **Inventar-Sortierung:** Presets (Reihenfolge aus Items, #Tags und Kategorien), Button unter dem Inventar, optionaler Keybind
- **Look & HUD:** Akzentfarbe, Stil, Deckkraft, HUD

## Bauen
GitHub Actions (`.github/workflows/build.yml`) oder lokal `gradle build` (JDK 25, Gradle 9.6).
Fertige Datei: `build/libs/itemtweaks-1.0.0.jar` (Name bleibt absichtlich gleich; Mod-Version 1.6.0).

## Fehlersuche
Jede Feature-Gruppe hat eine eigene Mixin-Config (`itemtweaks.*.mixins.json`, "required": false).
Schlägt ein Hook in 26.3 fehl, wird nur dieses Feature übersprungen. Details: `logs/latest.log`
(Suche nach "itemtweaks" oder "Mixin").

## GUI-Design
Vier Stile (Tab "Look" > Stil): **Clean Tech** (Standard), **Vanilla+**, **Neon**, **Minimal**.
Alles wird prozedural gezeichnet (`Theme.java`), es werden keine GUI-Texturen benötigt.
Einziges Asset: `assets/itemtweaks/icon.png` (Mod-Icon für Mod Menu / Modrinth).

## Inventar-Sortierung
Sortiert wird nur das Hauptinventar (Hotbar optional pro Preset). Die Mod führt dafür normale Inventar-Klicks aus,
es werden also keine Items erzeugt oder gelöscht. Der Keybind ist standardmäßig nicht belegt
(Optionen > Steuerung > Tasten > "Inventar sortieren") und wirkt im Spiel ohne offenes Fenster;
im Inventar nutzt du den Button unter dem Fenster.
