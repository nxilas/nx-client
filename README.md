# Nx Client

Eigener Client mit Launcher für **Minecraft Java 1.21.11** (Windows). Du brauchst ein gekauftes Minecraft und den offiziellen Minecraft Launcher.

## 1. Launcher bauen (kostenlos über GitHub)

1. Entpacke die ZIP-Datei.
2. Melde dich auf https://github.com an und erstelle ein neues, leeres Repository, z. B. `nx-client`.
3. Klicke auf **uploading an existing file** und ziehe den **Inhalt** des entpackten Ordners hinein. Der Ordner `.github` muss dabei sein.
4. Klicke auf **Commit changes**.
5. Öffne **Actions** und warte auf den grünen Haken.
6. Klicke den Lauf an und lade unten bei **Artifacts** `Nx-Launcher` herunter. Entpacke die Datei.

Rotes X? Lade dort `fehler-log` oder `fehler-log-launcher` herunter und schick die Datei an Claude.

Kein Lauf unter Actions? Dann fehlt `.github`. Klicke auf **Add file > Create new file**, nenne die Datei `.github/workflows/build.yml` und füge den Inhalt der gleichnamigen Datei aus der ZIP ein.

Fertige Versionen zum Weitergeben an Freunde: https://github.com/nxilas/nx-client/releases/latest

## 2. Spielen

1. Schließe den Minecraft Launcher.
2. Öffne `Nx-Launcher.exe` und klicke auf **SPIELEN**, oder bei einem Server auf **Beitreten**.
3. Der Minecraft Launcher öffnet sich. Klicke links auf **Minecraft: Java Edition**, wähle unten links **Nx Client** und klicke auf **Spielen**.

Windows warnt vielleicht vor einer unbekannten App, weil die Datei nicht signiert ist.

Der Nx Client hat einen eigenen Ordner: `%appdata%\.nxclient`. Deine normalen Welten in `.minecraft` bleiben unverändert. Weitere Mods kommen in `%appdata%\.nxclient\mods`, Welten in `%appdata%\.nxclient\saves`.

### Direktstart: mit einem Klick ins Spiel

1. Klicke im Nx Launcher auf **Direktstart einrichten** und installiere den kostenlosen Prism Launcher von https://prismlauncher.org
2. Klicke noch einmal auf **Direktstart einrichten**, melde dich in Prism einmal mit deinem Microsoft-Konto an und schließe Prism.
3. Ab jetzt startet **SPIELEN** das Spiel sofort, und **Beitreten** geht direkt auf den Server.

## 3. Tasten

| Taste | Funktion |
| --- | --- |
| Rechte Umschalttaste | Menü öffnen |
| V halten | Zoom |
| N | Auto-Builder, in der Vorschau: Drehen |

## Funktionen

- **49 Capes, 40 Skins, 40 Flügel, 40 Hüte und 45 Auren:** alles kostenlos. Capes und Skins im Launcher, der Rest im Spiel unter Nx Menü > Kosmetik.
- **Farbe, Sprache und automatische Updates:** im Launcher unter Einstellungen.
- **Launcher:** Schnell beitreten mit Spielerzahl und Ping (bis zu 6 Server), Mods von Modrinth suchen, installieren, ein- und ausschalten, Arbeitsspeicher einstellen.
- **HUD:** FPS, Koordinaten, Ping, Tastenanzeige, Rüstung, Tränke. Mit „HUD ordnen“ verschiebst du alles mit der Maus.
- **Optik:** Zoom, Fullbright, eigener Startbildschirm. Frag auf Servern nach, ob Fullbright erlaubt ist.
- **Shulker-Vorschau:** Zeig im Inventar auf eine Shulker-Box und du siehst alles, was drin ist.
- **Shader:** im Nx Menü unter Shader. Neun eigene mit Schatten, Spiegelungen im Wasser, Sonnenstrahlen und eigenem Himmel, dazu bekannte Packs wie Complementary und BSL (lädt Iris und Sodium von Modrinth, danach einmal neu starten).
- **Item-Designs:** im Nx Menü unter Farben, z. B. Galaxie, Lava oder Regenbogen, bewegt und pro Gegenstand wählbar.
- **Auto-Builder:** mit N oder im Nx Menü unter Bauen. Elf fertige Baupläne (bis 1001 x 1001 Blöcke) und eigene Dateien (.litematic, .schem, .nbt) mit Vorschau, Tempo und Rückgängig. Nur in deiner eigenen Einzelspielerwelt.
- **Low Fire:** Wenn du brennst, ist das Feuer nur unten im Bild.
- **CurseForge:** im Launcher unter Mods. Öffnet die Webseite passend zum Spiel und baut ein, was du dort lädst.
- **Partikel:** Totem, Totem-Animation, Raketen, Explosionen, Treffer und Tränke einzeln ausschalten.
- **Schnelle Trichter (nur in deiner eigenen Einzelspielerwelt):** im Nx Menü unter Welt, 2x, 4x, 8x oder 64x.
- **Bewegung und Kampf (nur in deiner eigenen Einzelspielerwelt):** Fliegen, Speed, Hoch springen, Kein Fallschaden, Unsterblich, Mehr Reichweite, Mace durch Netze, Schnell abbauen.
