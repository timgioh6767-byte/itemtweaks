# Item Tweaks 1.5.0 (Fabric, Minecraft 26.3)

Taste **O** öffnet das Kachel-Menü (Suche oben, globale Aktionen unten). Ein Klick auf eine Karte öffnet die Einstellungen dieser Funktion, **Esc** führt zurück.

- **Boden-Items:** Drehen, Schweben (jeweils Tempo, 0 = aus) und Liegen (Neigung bis flach)
- **Item-Größen:** gedroppte Items, Mainhand, Offhand; Ausnahmen für einzelne Items
- **Drop-Blocker:** Items sperren oder nur bestimmte erlauben
- **Item Highlighter:** Slot-Hintergrundfarbe pro Item/Tag, Farbfelder + Deckkraft
- **Inventar-Übersicht:** Übersicht links, angepinnte Items rechts
- **Look & HUD:** Akzentfarbe, Stil, Deckkraft, HUD

## Bauen
GitHub Actions (`.github/workflows/build.yml`) oder lokal `gradle build` (JDK 25, Gradle 9.6).
Fertige Datei: `build/libs/itemtweaks-1.0.0.jar` (Name bleibt absichtlich gleich; Mod-Version 1.5.0).

## Fehlersuche
Jede Feature-Gruppe hat eine eigene Mixin-Config (`itemtweaks.*.mixins.json`, "required": false).
Schlägt ein Hook in 26.3 fehl, wird nur dieses Feature übersprungen. Details: `logs/latest.log`
(Suche nach "itemtweaks" oder "Mixin").

## GUI-Design
Vier Stile (Tab "Look" > Stil): **Clean Tech** (Standard), **Vanilla+**, **Neon**, **Minimal**.
Alles wird prozedural gezeichnet (`Theme.java`), es werden keine GUI-Texturen benötigt.
Einziges Asset: `assets/itemtweaks/icon.png` (Mod-Icon für Mod Menu / Modrinth).
