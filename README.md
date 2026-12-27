# Item Tweaks 1.8.0 (Fabric, Minecraft 26.3)

Taste **O** öffnet das Kachel-Menü (Suche oben, globale Aktionen unten). Ein Klick auf eine Karte öffnet die Einstellungen dieser Funktion, **Esc** führt zurück.

- **Gedroppte Items:** Drehen, Schweben, Liegen, "Schaut mich an" (Aus / Nur Yaw / Komplett, optional mit Reichweite), Standard-Größe; Unterseiten "Einzelne Größen" und "Boden-Filter" (Items am Boden ausblenden)
- **Hand-Größen:** Mainhand und Offhand getrennt (Ego-Ansicht)
- **Drop-Blocker:** Items sperren oder nur bestimmte erlauben
- **Item Highlighter:** Slot-Hintergrundfarbe pro Item/Tag, Farbfelder + Deckkraft
- **Inventar-Übersicht:** Übersicht links, angepinnte Items rechts
- **Inventar & Sortierung:** Layout speichern/anwenden/löschen (dauerhaft pro Konto in config/itemtweaks_layouts.json) und Presets (Reihenfolge aus Items, #Tags und Kategorien), Button unter dem Inventar, optionaler Keybind
- **Look & HUD:** Akzentfarbe, Stil, Deckkraft, HUD

## Bauen
GitHub Actions (`.github/workflows/build.yml`) oder lokal `gradle build` (JDK 25, Gradle 9.6).
Fertige Datei: `build/libs/itemtweaks-1.0.0.jar` (Name bleibt absichtlich gleich; Mod-Version 1.8.0).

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

## Inventar-Layout (Snapshot)
"Layout speichern" legt Slot, Item-ID und Komponenten (Verzauberungen, Namen, ...) des Inventars in
`config/itemtweaks_layouts.json` ab (pro Spieler-UUID). "Nach Layout sortieren" tauscht deine Items auf diese Slots;
fehlende Items werden übersprungen, es wird nur getauscht (nichts dupliziert oder gelöscht).

## Blickrichtung gedroppter Items
Rein clientseitig. Die Ausrichtung wird im Render-State berechnet (funktioniert ohne Pose-Eingriff); nur die
Neigung ("Komplett") nutzt zusätzlich einen Hook in ItemEntityRenderer#submit.

## Modul Spieler-Inventar (Invsee)
Kachel "Spieler-Inventar" im Hauptmenü (O). Zwei Teile in derselben Jar:

- **Client:** erkennt Spieler im einstellbaren Radius (nächster oder der, den du anschaust), zeigt "Ziel: Name (3.4m)"
  und sendet bei **G** den Befehl `/invsee <Name>` (Befehl in der Kachel änderbar, z. B. `inv {player}`).
  **V** wählt das nächste Ziel und sperrt es. Beide Tasten: Steuerung > Item Tweaks.
- **Server:** echter Befehl `/invsee <Spieler>` mit Rechte-Check (Standard: Gamemaster) und 9x6-Fenster
  (Rüstung, Offhand, Hotbar, Inventar), standardmäßig nur ansehen. Config: `config/itemtweaks-server.json`
  (`enableCommand`, `commandName`, `permission`, `readOnly`, `allowSelf`). Spieler brauchen dafür keine Mod.

Item Tweaks läuft jetzt auf Client UND Server (`environment: "*"`). Auf einem Dedicated Server ist nur der Server-Teil aktiv;
alle Client-Mixins werden dort nicht geladen.
