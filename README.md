# Item Tweaks (Fabric, Minecraft 26.3)

Client-Mod: Boden-Item-Animation, Drop-Richtung, Drop-Blocker, Texturen-Verwaltung, Item-Größe, GUI (Taste **O**) und HUD.

## Voraussetzungen
- JDK 25 (z. B. Temurin 25)
- Gradle 9.6.x (nur einmalig, um den Wrapper zu erzeugen)

## Bauen
```
gradle wrapper --gradle-version 9.6.0
./gradlew build          # Windows: gradlew.bat build
```
Fertige Mod: `build/libs/itemtweaks-1.0.0.jar` (NICHT die `-sources.jar`).
Test im Spiel: `./gradlew runClient`

## Installieren
1. Fabric Loader 0.19.5+ für Minecraft 26.3 installieren
2. Fabric API `0.161.0+26.3` (oder neuer für 26.3) in `.minecraft/mods/`
3. `itemtweaks-1.0.0.jar` in `.minecraft/mods/`

## Texturen
Beim ersten Start entsteht `.minecraft/resourcepacks/ItemTweaks-Texturen`.
Aktiviere es unter Optionen > Ressourcenpakete, importiere PNGs in der GUI (Tab "Texturen")
und klicke "Neu laden".
