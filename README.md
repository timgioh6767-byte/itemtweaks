# Item Tweaks 1.1.0 (Fabric, Minecraft 26.3)

Taste **O** öffnet die GUI. Tabs: Items, Blocker, Highlight, Inventar, Texturen, Look.

- Items: Boden-Animation, Flach-Modus, Größe gedroppter Items, Mainhand-/Offhand-Größe (Ego-Perspektive)
- Blocker: Drop-Sperre per Liste (Black-/Whitelist)
- Highlight: Hintergrundfarbe (RGBA) pro Item-ID oder #Tag im Inventar, global und pro Eintrag schaltbar
- Inventar: Übersicht links, angepinnte Items rechts (nur Survival-Inventar)
- Texturen: PNGs in ein Ordner-Ressourcenpaket importieren
- Look: Farbe, Stil, Deckkraft von GUI und HUD

## Bauen
Über GitHub Actions (`.github/workflows/build.yml`) oder lokal: `gradle build` (JDK 25, Gradle 9.6).
Fertige Datei: `build/libs/itemtweaks-1.0.0.jar` (Dateiname bleibt absichtlich gleich; die Mod-Version ist 1.1.0).

## Fehlersuche
Jede Feature-Gruppe hat eine eigene Mixin-Config (`itemtweaks.*.mixins.json`, alle mit "required": false).
Schlägt ein Hook in 26.3 fehl, wird nur dieses Feature übersprungen. Details stehen in `logs/latest.log`
(Suche nach "itemtweaks" oder "Mixin").
