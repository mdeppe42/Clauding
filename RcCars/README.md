# RC Flitzer

Ein Android-Rennspiel mit ferngesteuerten Spielzeugautos in schräger Draufsicht (2,5D):
Vier kleine RC-Flitzer rasen über sechs Strecken – am Seerosenteich, quer über eine Baustelle,
über einen Bauernhof, durch einen Hinterhof, über Minigolfbahnen und nachts über einen Spukfriedhof.
Mit Sprungschanzen, Brücken, Tunneln, Abkürzungen, Schlamm, Sand, Wasser und Glibber, mit
Tieren und beweglichen Hindernissen, die einem in die Quere kommen, und mit Extras aus
Überraschungskisten: zielsuchende Rakete, Bombe, Blitz, Ölfleck und Turbo.

Die Strecken sind eng gewundene Serpentinenkurse auf kleinem Raum: Jede Fahrbahn ist durchgehend
eingefasst (Holzpalisaden, Strohballen, Reifenstapel, Betonbaken, Mauern, Hecken, Eisenzaun …), und
zwischen den Kurven stehen dicht an dicht Bäume, Büsche, Kisten, Fässer und andere Deko.
Wasser glitzert und kräuselt sich, Schilf wiegt sich im Wind, Fahnen wehen, Warnlampen blinken,
Wolkenschatten ziehen über die Strecke, nachts wabert Nebel; alle Elemente werfen Schatten, und auf
dem Boden liegen Reifenspuren.

Alles (Grafik, Musik, Sound, Strecken) wird im Code erzeugt: Boden, Wasser, Schatten, 3D-Autos und
Requisiten werden beim Laden einer Strecke berechnet und als Bildkacheln vorbereitet. Es gibt keine
Bilddateien außer dem App-Icon und keine Bibliotheken.

![Rennen](docs/race.jpg)

![Extras](docs/items.jpg)

![Menü](docs/menu.jpg)

![Strecken](docs/tracks.jpg)

## Spielen

**Fertige APK:** [`apk/RcFlitzer.apk`](apk/RcFlitzer.apk) aufs Handy kopieren und öffnen
(dafür einmal „Installation aus unbekannten Quellen“ erlauben). Ab Android 5.0, Querformat.

| Steuerung | Touch | Tastatur / Gamepad |
|---|---|---|
| Lenken | ◀ ▶ links unten (oder Handy neigen, Option „Lenken: Neigen“) | ← → / A D / Steuerkreuz |
| Gas | GAS rechts unten | ↑ / W / R2 / A |
| Bremse / Rückwärts | BREMSE (gedrückt halten fährt rückwärts) | ↓ / S / L2 / X |
| Extra auslösen | Extra-Knopf rechts über BREMSE/GAS | E / Strg / Umschalt / R1 / L1 / B / Y |
| Pause | ❚❚ oben rechts oder Zurück-Taste | Esc / P / Start |

* **6 Strecken** (eigene Entwürfe):
  * **Seerosenteich** – Holzsteg über den Teich, Bach mit Sprungschanze, Abkürzung durch die Schilf-Furt,
    Frösche hüpfen über die Strecke, Enten auf dem Teich
  * **Baustelle** – Achterkurs mit Rampenbrücke über die Kreuzung, Betonrohr-Tunnel, Sprungschanze,
    Abrissbirnen, Walze, Hütchen und Fässer, Baustellenbaken mit Warnlampen
  * **Bauernhof** – Bach-Furt, Durchfahrt durch die Scheune, Bodenwellen, Schlamm-Abkürzung über die Weide,
    Reifenschaukeln, Maulwürfe, die Autos hochwerfen, und Hühner
  * **Hinterhof** – Tunnel unter dem Gartentisch, Sandkasten-Abkürzung, Sprungschanze,
    Hund an der Hundehütte (Achtung, er schnappt!), Katzen, Planschbecken
  * **Minigolf** – Kunstrasenbahn durch die Windmühle (die Flügel drehen sich), Brücke über den Teich,
    Abkürzung durch den Bunker, Schanze über das Wasserhindernis, rollende Golfbälle
  * **Geisterfriedhof** – nachts mit Laternenlicht und Nebel: Gruft-Tunnel, Sensenpendel, Fallgruben,
    Hände aus dem Boden, Geister, Fledermäuse und Glibber-Pfützen
* **3 Autos:** *Blitz* (schnell, rutschig), *Buggy* (beschleunigt stark, fährt gut im Gelände),
  *Brummi* (schwer, griffig, schiebt andere weg) – jeweils in 8 Farben
* **3 computergesteuerte Gegner**, Schwierigkeit Leicht / Mittel / Schwer, 2, 3 oder 5 Runden
* **Extras:** Wer durch eine Überraschungskiste fährt, bekommt per Glücksrad ein Extra, das mit dem
  Extra-Knopf ausgelöst wird (wer hinten liegt, bekommt eher die starken Extras):
  * **Rakete** – folgt der Strecke und sucht sich das nächste Auto vor dir, Explosion wirft es in die Luft
  * **Bombe** – wird nach hinten geworfen, tickt kurz und explodiert (auch bei Berührung)
  * **Blitz** – Blitze schlagen in alle Autos in der Nähe ein und machen sie einige Sekunden lang langsam
  * **Ölfleck** – bleibt hinter dir auf der Fahrbahn liegen, wer drüberfährt, dreht sich
  * **Turbo** – kurzer Schub nach vorn

  Die Computergegner setzen die Extras ebenfalls ein. Explosionen hinterlassen Brandflecken.
* Hindernisse zum Wegschubsen (Hütchen, Fässer, Bälle, Kürbisse …)
* **Untergründe:** Schlamm bremst, Sand ebenso, Wasser spritzt, Eis/Glibber ist rutschig, tiefes Wasser heißt „Platsch!“
* Bestzeiten (Runde und Rennen) und Siege werden pro Strecke gespeichert
* **Musik:** Jede Strecke hat ein eigenes, passendes Stück (eigene Kompositionen, live synthetisiert):
  Seerosenteich – gemütlicher Swing mit Marimba, Baustelle – Rock mit Powerchords und Amboss,
  Bauernhof – Bluegrass mit Banjo und Fiddle, Hinterhof – Surf-Pop, Minigolf – Bossa Nova,
  Geisterfriedhof – Gruselwalzer mit Cembalo, Orgel und Theremin; dazu Menümusik.
  Musik und Ton lassen sich im Menü getrennt abschalten.
* **Sound:** summender Elektromotor mit Getriebesingen und Fahrtregler-Pfeifen (abhängig von Tempo und
  Gas), Reifengeräusch je nach Untergrund (Asphalt, Erde, Sand, Gras, Wasser, Schlamm …), Rutschen,
  Fahrtwind, vorbeifahrende Gegner mit Doppler-Effekt, Raumhall; Vibration bei harten Treffern
* Runden zählen nur, wenn alle Sektoren durchfahren wurden – die eingebauten Abkürzungen sind erlaubt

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
  core/Game, MenuScreen, RaceScreen, Ui                            Bildschirme, Laden im Hintergrund
  core/Race, Car, CarSpec, AiDriver, Critter                       Rennen, Fahrphysik (120 Hz), Sprünge, KI, Tiere
  core/Track, TrackDef, TrackDefs, Path, Obstacle                  Strecken (Spline), Brücken, Tunnel, Abkürzungen
  core/Proj, G3, Noise                                             Schrägprojektion, 3D-Grundformen, Rauschen
  core/GroundPainter                                               Boden pro Pixel (Gras, Erde, Wasser, Schlamm …)
  core/PropPainter, CarRenderer, CritterPainter, StructurePainter  Requisiten, 3D-Autos, Tiere, Brücken/Tunnel
  core/WallPainter, Ambient                                        Streckenbegrenzungen, Animationen (Wasser, Lampen, Wolken, Nebel)
  core/Scenery, TrackTiles, WorldRenderer                          Tiefensortierung, Bildkacheln, Bildaufbau
  core/Items, ItemPainter                                          Extras (Rakete, Bombe, Blitz, Ölfleck, Turbo)
  core/Particles, SkidMarks, Synth, Sfx, Music                     Effekte, Reifenspuren, Sound-Synthese, Musik-Sequenzer
desktop/src/de/rccars/flitzer/desktop/                             Desktop-Fenster, Tests, Screenshots, Icons
```

Eine neue Strecke wird in `TrackDefs` aus Kreisen und ihren Tangenten gelegt (`belt(...)`, daraus ein geschlossener Spline)
plus Brücken, Tunnel, Rampen, Abkürzungen, Zonen (Wasser, Schlamm, Sand, Eis), Tiere, Hindernisse und Deko.
`./build.sh test` meldet zu enge Kurven, zu nahe Streckenteile oder Hindernisse auf der Fahrbahn und legt
Plan- und Vorschaubilder unter `build/preview` ab.
