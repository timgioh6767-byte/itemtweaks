# Item Tweaks 1.4.0 (Fabric, Minecraft 26.3)

Taste **O** öffnet das Kachel-Menü (Suche oben, globale Aktionen unten). Ein Klick auf eine Karte öffnet die Einstellungen dieser Funktion, **Esc** führt zurück.

- Items: Boden-Animation, Neigung (0-90 Grad bis flach liegend), Billboard (Item schaut zur Kamera),
  Standard-Größe + Pro-Item-Größe/Billboard, Mainhand-/Offhand-Größe (Ego-Perspektive)
- Blocker: Drop-Sperre per Liste (Black-/Whitelist)
- Highlight: Hintergrundfarbe (RGBA) pro Item-ID oder #Tag im Inventar
- Inventar: Übersicht links, angepinnte Items rechts (nur Survival-Inventar)
- Look: Farbe, Stil, Deckkraft von GUI und HUD

Gedroppte Items: nur die Darstellung wird verändert, Hitbox und Aufsammeln bleiben unberührt.

## Bauen
GitHub Actions (`.github/workflows/build.yml`) oder lokal `gradle build` (JDK 25, Gradle 9.6).
Fertige Datei: `build/libs/itemtweaks-1.0.0.jar` (Name bleibt absichtlich gleich; Mod-Version 1.4.0).

## Fehlersuche
Jede Feature-Gruppe hat eine eigene Mixin-Config (`itemtweaks.*.mixins.json`, "required": false).
Schlägt ein Hook in 26.3 fehl, wird nur dieses Feature übersprungen. Details: `logs/latest.log`
(Suche nach "itemtweaks" oder "Mixin").

## GUI-Design
Vier Stile (Tab "Look" > Stil): **Clean Tech** (Standard), **Vanilla+**, **Neon**, **Minimal**.
Alles wird prozedural gezeichnet (`Theme.java`), es werden keine GUI-Texturen benötigt.
Einziges Asset: `assets/itemtweaks/icon.png` (Mod-Icon für Mod Menu / Modrinth).
