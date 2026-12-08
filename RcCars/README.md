# RC Flitzer

Ein Android-Rennspiel mit ferngesteuerten Spielzeugautos in der Draufsicht: Vier kleine
RC-Flitzer rasen durchs Kinderzimmer, den Garten, die Garage und die Küche, über Teppich,
Gras, Ölflecken und glatte Fliesen, vorbei an Bauklötzen, Gartenzwergen und Stuhlbeinen.

Alles (Grafik, Sound, Strecken) wird im Code erzeugt. Es gibt keine Bilddateien außer dem
App-Icon und keine Bibliotheken. Die APK ist etwa 180 KB groß.

![Rennen](docs/race.png)

## Spielen

**Fertige APK:** [`apk/RcFlitzer.apk`](apk/RcFlitzer.apk) aufs Handy kopieren und öffnen
(dafür einmal „Installation aus unbekannten Quellen“ erlauben). Ab Android 5.0, Querformat.

| Steuerung | Touch | Tastatur / Gamepad |
|---|---|---|
| Lenken | ◀ ▶ links unten (oder Handy neigen, Option „Lenken: Neigen“) | ← → / A D / Steuerkreuz |
| Gas | GAS rechts unten | ↑ / W / R2 / A |
| Bremse / Rückwärts | BREMSE (gedrückt halten fährt rückwärts) | ↓ / S / L2 / X |
| Pause | ❚❚ oben rechts oder Zurück-Taste | Esc / P / Start |

* **4 Strecken:** Kinderzimmer (Teppich-Rallye), Garten (Teich, Pfützen, Gartenzwerge),
  Garage (Achterstrecke mit Kreuzung und Ölflecken), Küche (rutschige Fliesen, Tisch- und Stuhlbeine, Milchpfütze)
* **3 Autos:** *Blitz* (schnell, rutschig), *Buggy* (beschleunigt stark, fährt gut im Gelände),
  *Brummi* (schwer, griffig, schiebt andere weg) – jeweils in 8 Farben
* **3 computergesteuerte Gegner**, Schwierigkeit Leicht / Mittel / Schwer, 2, 3 oder 5 Runden
* **Turbo-Blitze** auf der Strecke, Hindernisse zum Wegschubsen (Bälle, Hütchen, Dosen, Obst …)
* Bestzeiten (Runde und Rennen) und Siege werden pro Strecke gespeichert
* Motor-, Reifen- und Effektsounds werden live synthetisiert; Vibration bei harten Treffern
* Runden zählen nur, wenn alle Sektoren durchfahren wurden (Abkürzen lohnt nicht)

## Bauen

### Variante 1: `build.sh` (ohne Gradle)

Benötigt ein JDK (17 oder neuer) und die Android-Build-Tools (`aapt2`, `dx` oder `d8`,
`zipalign`, `apksigner`) plus eine `android.jar`. Unter Debian/Ubuntu reicht:

```sh
sudo apt install openjdk-17-jdk-headless android-sdk android-sdk-platform-23 zip
./build.sh            # -> apk/RcFlitzer.apk
```

Mit einem normalen Android-SDK wird `$ANDROID_HOME` verwendet (neueste build-tools und Plattform).

### Variante 2: Android Studio / Gradle

Den Ordner `RcCars` in Android Studio öffnen oder `./gradlew assembleDebug` ausführen
(AGP 8.7, compileSdk 35, minSdk 21). Beide Varianten signieren mit demselben Schlüssel aus
`keystore/debug.jks`, damit sich die Versionen gegenseitig aktualisieren können.
Der Schlüssel (Passwort `android`) ist nur zum Ausprobieren gedacht, nicht für den Play Store.

## Testen ohne Handy

Der Spielkern (`app/src/main/java/de/rccars/flitzer/core`) ist reines Java ohne Android-Abhängigkeiten
und zeichnet über eine kleine `Gfx`-Schnittstelle. Unter `desktop/` gibt es dafür eine Java2D-Umsetzung:

```sh
./build.sh play    # Spiel im Desktop-Fenster (Pfeiltasten, Enter, Esc; Maus = Finger)
./build.sh test    # prüft alle Strecken (Kurvenradien, Abstände, Hindernisse) und lässt
                   # 4 KI-Autos auf allen Strecken und Schwierigkeiten komplette Rennen fahren
./build.sh shots   # Screenshots nach build/shots (Standard 2400x1080)
./build.sh icons   # App-Icons neu erzeugen
```

## Aufbau

```
app/src/main/java/de/rccars/flitzer/
  MainActivity, GameView, AndroidGfx, AndroidImage, AndroidAudio   Android-Anbindung
  core/Game, MenuScreen, RaceScreen, Ui                            Bildschirme und Bedienung
  core/Race, Car, CarSpec, AiDriver                                Rennen, Fahrphysik (120 Hz), KI
  core/Track, TrackDef, TrackDefs, Obstacle                        Strecken (Spline), Hindernisse
  core/TrackPainter, TrackTiles, CarPainter, ObstaclePainter,
       Particles, SkidMarks                                        Grafik
  core/Synth, Sfx                                                  Sound-Synthese
desktop/src/de/rccars/flitzer/desktop/                             Desktop-Fenster, Tests, Screenshots, Icons
```

Eine neue Strecke ist eine Liste von Kontrollpunkten in `TrackDefs` (geschlossener Catmull-Rom-Spline)
plus Hindernisse, Zonen (Wasser/Öl) und Deko. `./build.sh test` meldet zu enge Kurven oder
Hindernisse auf der Fahrbahn und legt Vorschaubilder unter `build/preview` ab.
