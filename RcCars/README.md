# RC Flitzer

Ein Android-Rennspiel mit ferngesteuerten Spielzeugautos in schräger Draufsicht (2,5D):
Vier kleine RC-Flitzer – Monstertruck, Stadium Truck, Baja Bug und Buggy – rasen über acht Strecken:
als Acht um den Seerosenteich, quer über eine Baustelle, über einen Bauernhof, durch den Garten (mit
einer riesigen Katze), über den verschlungenen Kurvenring, über Minigolfbahnen um einen Teich mit
Meerjungfrau, nachts über einen Spukfriedhof und durch die Sprung-Arena, in der man über andere
Streckenabschnitte springt. Mit Sprungschanzen, Brücken, Tunneln, versteckten Abkürzungen, Schotter,
Schlamm, Sand, Wasser und Glibber, mit Tieren und beweglichen Hindernissen, die einem in die Quere
kommen, mit einer **Turbo-Anzeige**, die sich beim Fahren auflädt, und mit Extras, die als schwebende
**Symbole** auf der Fahrbahn liegen: Turbo, zielsuchende Rakete, Bombe, Blitz, Ölfleck, Schutzschild,
Magnet, Sprungfeder, Störsender und Geist.

Gefahren wird ein einzelnes Rennen, ein **Zeitfahren gegen den eigenen Geist** oder eine
von **vier Meisterschaften** (Strecken 1–4, Strecken 5–8, alle acht oder vier zufällige). Jede Strecke gibt es **normal, rückwärts, gespiegelt**
und gespiegelt-rückwärts, bei **Sonne, Regen** (Pfützen, weniger Grip) oder am **Abend** mit
Scheinwerfern. Mit dem **Preisgeld aus der Meisterschaft** werden in der **Werkstatt** Reifen, Motor
und Akku verbessert – auch zwischen den Rennen einer Meisterschaft; Auto und Gestaltung stehen dagegen
für die ganze Meisterschaft fest. Nach dem letzten Rennen gibt es eine **Siegerehrung** im
Abendstadion. 15 **Erfolge** schalten jeweils ein passendes **Sonderdesign** frei. Nach jedem Rennen
gibt es eine **Wiederholung**, und im **Streckeneditor** baut man eigene Strecken aus Kreisen und Geraden.
Jedes Menü hat einen eigenen, räumlichen **Hintergrund** aus mehreren Ebenen, die sich gegeneinander
verschieben: die Rennstrecke mit Tribüne, die Werkstatt, die Lackierhalle, die Ruhmeshalle und das Stadion.

Die Strecken sind frei geschwungene Rundkurse wie echte Rennstrecken – ohne starres Raster, mit Geraden,
schnellen Bögen, Haarnadeln, Schikanen und Doppelkurven mit ganz unterschiedlichen Radien – und werden von
Strecke 1 bis 8 immer anspruchsvoller. Auch die **Fahrbahnbreite** wechselt: breite Abschnitte zum
Überholen und **Nadelöhre**, am Seerosenteich großzügig, auf dem Geisterfriedhof und in der Arena eng.
Jede Strecke hat eine **versteckte Abkürzung**, die nicht auf der Minikarte steht und sich in die
Umgebung einfügt (ein Trampelpfad über Baumstämme, eine Lücke in der Hecke, ein Weg zwischen
Heuballen …). Jede Fahrbahn ist durchgehend eingefasst (Holzpalisaden, Strohballen, Reifenstapel,
Betonbaken, Mauern, Hecken, Eisenzaun …), und dazwischen stehen dicht an dicht Bäume, Büsche, Kisten,
Fässer und andere Deko.
Wasser glitzert und kräuselt sich, Schilf wiegt sich im Wind, Fahnen wehen, Warnlampen blinken,
Wolkenschatten ziehen über die Strecke, nachts wabert Nebel; alle Elemente werfen Schatten, und auf
dem Boden liegen Reifenspuren.

Den eigenen Flitzer kann man in der **Lackiererei** selbst gestalten: neun Lackierungen (Streifen,
Flammen, Punkte, Karo, Blitz, Tarnung …) in 16 Farben mit Startnummer, oder man **malt selbst** mit
dem Pinsel auf ein Raster, das um das ganze Auto läuft. Dazu Reifen (Standard, Slicks, Stollen, breit),
Felgen, Spoiler, Antenne (mit Fähnchen, mit Zielflagge oder ganz normal), Helm für den Buggy-Fahrer, Unterbodenlicht, Turboflamme und
Scheinwerferfarbe.

Alles (Grafik, Musik, Sound, Strecken) wird im Code erzeugt: Boden, Wasser, Schatten, 3D-Autos und
Requisiten werden beim Laden einer Strecke berechnet und als Bildkacheln vorbereitet. Die Autos werden
mit einem kleinen Software-Renderer (Z-Puffer, weiche Normalen, Glanzlicht, Umgebungsspiegelung) aus
48 Blickwinkeln vorgerendert (Drehteller im Menü: 96), Räder inklusive. Es gibt keine Bilddateien
außer dem App-Icon und keine Bibliotheken.
Alle Strecken, Autos und Grafiken sind eigene Entwürfe.

![Rennen](docs/race.jpg)

![Extras als Symbole auf der Strecke, Extra-Knopf mit Stapelzähler und Turbo-Knopf mit Ladering](docs/items.jpg)

![Rakete: Zielmarke vor dem Abschuss, rotes Fadenkreuz auf dem verfolgten Auto](docs/missile.jpg)

![Menü in Schritten: Modus, Auto, Strecke mit fahrendem Auto, Meisterschaft mit Tabelle](docs/menu.jpg)

![Menü-Hintergründe: Rennstrecke, Werkstatt, Lackierhalle, Ruhmeshalle, Rennstrecke am Abend, Stadion](docs/backdrops.jpg)

![Siegerehrung nach der Meisterschaft; Werkstatt während der Meisterschaft (Auto fest)](docs/ceremony.jpg)

![Regen und Abend](docs/weather.jpg)

![Werkstatt, Editor, Zeitfahren mit Geist, Meisterschaft mit Preisgeld](docs/modes.jpg)

![Lackiererei: Lackierung, selbst malen, Teile, Sonderdesigns aus Erfolgen](docs/design.jpg)

![Autos von oben nach unten: Monstertruck, Stadium Truck, Baja Bug, Buggy mit Lackierungen und Teilen; unten verschiedene Gegner](docs/cars.jpg)

![Licht: Abend mit Scheinwerfern, Nacht mit Miniatur-Look, Siegerehrung](docs/light.jpg)

![Shader-Effekte: Wasser, Regen, Abend, Nacht – links ohne, rechts mit](docs/shaders.jpg)

![Die acht Strecken: Seerosenteich, Baustelle, Bauernhof, Garten (mit Katze), Kurvenring, Minigolf, Geisterfriedhof, Sprung-Arena](docs/tracks.jpg)

## Spielen

**Fertige APK:** [`apk/RcFlitzer.apk`](apk/RcFlitzer.apk) aufs Handy kopieren und öffnen
(dafür einmal „Installation aus unbekannten Quellen“ erlauben). Ab Android 5.0, Querformat.

| Steuerung | Touch | Tastatur / Gamepad |
|---|---|---|
| Lenken | ◀ ▶ links unten, stufenloser Daumen-Joystick oder Handy neigen (Optionen → Lenkung) | ← → / A D / Steuerkreuz |
| Gas | GAS rechts unten | ↑ / W / R2 / A |
| Bremse / Rückwärts | BREMSE (gedrückt halten fährt rückwärts) | ↓ / S / L2 / X |
| Extra auslösen | Extra-Knopf links über der Lenkung | E / Umschalt / L1 / B / Y |
| Turbo zünden | Turbo-Knopf links neben dem Extra-Knopf (der Ring zeigt die Ladung) | T / Strg / R1 |
| Pause | ❚❚ oben rechts oder Zurück-Taste | Esc / P / Start |

* **8 Strecken** (eigene Entwürfe), nach Schwierigkeit geordnet – das Menü zeigt die Stufe an:
  * **Seerosenteich** (leicht) – eine Acht, die sich einmal flach kreuzt (Vorsicht, Gegenverkehr!),
    breite Fahrbahn und weite Bögen um den Teich, Furt durch den Bach, Sumpf, Frösche und Enten;
    versteckt: ein Pfad über Baumstämme
  * **Baustelle** (leicht) – Überführung, **Schotterbett** auf der Diagonale (bremst stark – am besten
    mit Turbo drüber), Betonrohr-Tunnel, Sprungschanze, Abrissbirne und Walze, Schlamm und Sand;
    versteckt: ein Weg über Bretter
  * **Bauernhof** (mittel) – Durchfahrt durch die Scheune, Bach-Furt am Ententeich, Bodenwellen,
    Reifenschaukeln, Maulwürfe und Hühner; versteckt: ein Weg zwischen den Heuballen am Feldrand
  * **Garten** (mittel) – Tunnel unter dem Gartentisch, Sprungschanze, Pool, Sandkasten, Pfützen, Hund an
    der Hundehütte und **drei riesige Katzen**, die nach jedem Auto schlagen, das ihnen zu nahe kommt;
    versteckt: eine Lücke in der Hecke quer über den Rasen
  * **Kurvenring** (schwer, neu) – eine verschlungene Rennstrecke, deren Abschnitte dicht nebeneinander
    und gegenläufig laufen: Haarnadeln, S-Kurven, Randsteine, Kiesbetten, Reifenstapel, Tribünen,
    Werbebanden und Flutlicht; versteckt: eine Servicestraße durch eine Haarnadel
  * **Minigolf** (schwer) – ein Teich in der Mitte mit einer **Meerjungfrau** auf dem Stein, Windmühle
    (Flügel abpassen!), Schanze über das Wasserhindernis, rollende Golfbälle und Leuchttürme;
    versteckt: ein Bunker hinter der Hecke
  * **Geisterfriedhof** (Profi) – Nadelöhre, Glatteis und Glibber in den Kehren, Gruft-Tunnel,
    Sensenpendel, Fallgruben, Hände aus dem Boden, Geister und Fledermäuse, nachts mit Laternen und
    Nebel; versteckt: ein Durchschlupf in der Hecke
  * **Sprung-Arena** (Profi, neu) – zwei große **Sprünge über andere Streckenabschnitte**, Buckelpiste,
    Schlamm, Reifenwände, Tribünen rundherum und Flutlicht; versteckt: eine Lücke zwischen den Heuballen
* **4 Autos:** *Monstertruck* (Riesenräder, schwer, schiebt alles weg), *Stadium Truck* (ausgewogen,
  federt Sprünge weg), *Baja Bug* (schnell, driftet gern), *Buggy* (zieht stark, kann Gelände) –
  jeweils in 8 Farben
* **3 computergesteuerte Gegner**, Schwierigkeit Leicht / Mittel / Schwer, 2, 3 oder 5 Runden; auf den
  leichten Strecken fahren die Gegner etwas gemütlicher, und die Begrenzungen bremsen beim Anstreifen weniger
* **Menü in Schritten:** erst den **Modus** wählen (Meisterschaft, Einzelrennen, Zeitfahren), dann
  das **Auto** (Drehteller, Werte, Farbe, Tuning, Gestalten), dann die **Strecke** mit Variante, Wetter,
  Gegnern und Runden – bzw. in der Meisterschaft die Übersicht mit Streckenauswahl, nächstem Rennen
  und Tabelle. Die Knöpfe Weiter und Zurück reagieren jetzt zuverlässig. Die
  Streckenvorschau fliegt über die Strecke, und dein eigenes Auto fährt darin eine Runde mit (mit
  Schatten, Sprüngen und Tunneln). Zurück geht es jeweils einen Schritt mit ◀ oder der Zurück-Taste.
* **Spielmodi** (der Geist fährt nur im Zeitfahren mit):
  * **Einzelrennen** – gegen drei Computergegner, Variante, Wetter, Gegnerstärke und Runden frei wählbar
  * **Zeitfahren** – allein, ohne Extras; die beste Runde fährt als durchsichtiger **Geist** mit, die
    Anzeige zeigt nach jeder Runde den Abstand zum Geist
  * **Meisterschaft** – vier zur Wahl: **Strecken 1–4**, **Strecken 5–8**, **alle Strecken** oder
    **4 zufällige** (vier verschiedene Strecken, in der Reihenfolge ihrer Schwierigkeit). Die Rennen
    haben festes Wetter (Sonne, Regen, Abend), Punkte 10/6/4/2; wer mindestens Dritter wird, schaltet das nächste Rennen frei. Auto, Farbe und
    Gestaltung werden beim Start festgelegt und bleiben bis zum Ende gleich – zwischen den Rennen kann
    man in der Werkstatt nur tunen. Nach dem letzten Rennen folgt die **Siegerehrung** im Abendstadion:
    Die Kamera fährt auf die Bühne zu, der Dritte, der Zweite und zuletzt der Sieger landen auf dem
    Podest, dann Konfetti, Feuerwerk und Pokal und zum Schluss Endstand und Preisgeld (Tippen
    überspringt). Der Stand wird gespeichert.
* **Streckenvarianten:** normal, rückwärts, gespiegelt oder beides – mit eigenen Rekorden und Geistern
* **Wetter und Tageszeit:** Sonne; Regen mit Regenschleiern, Pfützen (spritzen und bremsen) und
  weniger Grip; Abendrennen in der Dämmerung mit Scheinwerfern und Rücklichtern
* **Lenkhilfe** (Aus / Leicht / Stark): lenkt sanft zur Ideallinie und bremst vor engen Kurven – gut
  für Kinder und Einsteiger
* **Preisgeld und Werkstatt:** Münzen gibt es nur in der **Meisterschaft**: pro Rennen 60 / 40 / 25
  für Platz 1 / 2 / 3 und am Ende für den Gesamtplatz 250 / 150 / 90 / 40 – mal 0,8 (Leicht), 1 (Mittel)
  oder 1,3 (Schwer). Einzelrennen und Zeitfahren bringen kein Geld. In der **Werkstatt** (Autoauswahl →
  Tuning oder in der Meisterschaft zwischen den Rennen) lassen sich pro Auto **Reifen** (Grip, Lenkung),
  **Motor** (Spitzentempo), **Akku** (Beschleunigung, längerer Turbo) und **Turbolader** (stärkerer
  Turbo-Schub) in drei Stufen verbessern.
  Bereits gesammelte Münzen bleiben erhalten.
* **Erfolge:** 15 Herausforderungen (z. B. saubere Runde ohne Wandkontakt, alle Abkürzungen in einem
  Rennen, im Regen gewinnen, eine Sekunde Flugzeit, Geist schlagen, Meister werden). Jeder Erfolg
  schaltet ein **Sonderdesign** frei, das zu ihm passt – etwa „Lorbeer“ für den ersten Sieg,
  „Zielscheibe“ für einen Volltreffer, „Regenbogen“ für den Regensieg, „Spuk“ für den Geisterjäger,
  „Goldstück“ für den Meistertitel oder „Nachtfalke“ für den Profi-Sieg. Die Sonderdesigns liegen in der
  Lackiererei unter „Sonder“ und lassen sich danach weiter verändern.
* **Wiederholung:** Nach dem Rennen lässt sich das Rennen noch einmal ansehen (Kamera folgt dir)
* **Streckeneditor:** Kreise auf einem Gartenplan setzen, verschieben, vergrößern und die Kurvenrichtung
  umschalten – die Strecke läuft als Band um die Kreise, die Geraden ergeben sich als Tangenten. Pro
  Kreis lässt sich die **Fahrbahnbreite** wählen (schmal, normal, breit), dazu eines von acht Themen
  (auch Rennstrecke und Arena). Die **Extras** setzt der Editor **automatisch** oder man legt sie **von
  Hand** auf die Fahrbahn (antippen setzt oder entfernt ein Symbol). Der Editor prüft, ob die Strecke
  fahrbar ist (Rand, enge Kurven, Berührungen), und legt Begrenzungen, Deko passend zum Thema und
  Bodenwelle automatisch an. Drei Speicherplätze; gespeicherte Strecken stehen im Menü hinter den acht
  festen und lassen sich in allen Modi fahren.
* **Optionen:** Ton, Musik, Lenkung (Tasten / Joystick / Neigen), Lenkhilfe, Grafikqualität
  (Niedrig / Mittel / Hoch), **Shader-Effekte** (nur bei Grafik „Hoch“ und ab Android 13),
  **Miniatur-Look** (Tilt-Shift-Unschärfe oben und unten, nur bei Grafik „Hoch“ und ab Android 12)
  und Akkusparmodus (30 Bilder pro Sekunde, weniger Effekte); dazu der **Leistungstest** (2D und 3D im
  Vergleich, siehe unten)
* **Lackiererei** (Autoauswahl → Gestalten): Lackierung, Akzentfarbe, Startnummer, Zufallsdesign; selbst
  malen mit Pinsel, Radierer und Füllen; Reifen, Felgen, Spoiler, Antenne, Helm, Unterbodenlicht,
  Turboflamme, Scheinwerfer; freigeschaltete Sonderdesigns. Gespeichert pro Auto, die Gegner fahren eigene Lackierungen mit Aufklebern.
* **Grafik:**
  * vorgerenderte Autos mit weichem Licht und Glanz, wackelnder Antenne mit Fähnchen, Startnummern,
    Fahrer mit Helm; Schlamm bleibt am Auto kleben und wird im Wasser wieder abgewaschen, im Regen
    perlen Tropfen auf dem Lack
  * Sonnenstand je nach Tageszeit (Mittag, Regen ohne harte Schatten, tiefe Abendsonne, Mondlicht),
    Kontaktschatten an Mauern, Bäumen und Requisiten
  * Abend und Nacht mit echter Lichtkarte: Scheinwerferkegel erhellen die Fahrbahn, Laternen werfen
    Lichtpfützen, Explosionen und Blitze leuchten, Unterbodenlicht, Rück- und Bremslichter
  * Regen: dunkle, glänzende Fahrbahn mit gespiegeltem Himmel, gespiegelte Autos und Lichter, Gischt
  * bleibende Spuren: Furchen im Schlamm, platt gefahrenes Gras, Kratzer an Wänden, Bugwellen im Wasser
  * Wasser mit Spiegelbildern der Bäume, Schaum am Ufer und Lichtnetzen auf dem Grund
  * Schilf biegt sich vor den Autos zur Seite, Blätter fallen, Schmetterlinge, Libellen und nachts
    Glühwürmchen; jeder Baum hat eigene Form und Farbe mit Licht- und Schattenseite
  * dynamische Kamera (zoomt bei Tempo heraus, bei Sprüngen heran, schaut in Kurven voraus),
    Startbrücke mit Ampel, Siegerehrung auf dem Podest mit Pokal und Konfetti
  * Menü mit Kameraflug über die Strecke und Auto auf beleuchtetem Drehteller; Anzeige mit rundem
    Tacho, animierten Platzwechseln und Minikarte in den Farben der Strecke
  * **Menü-Hintergründe** in Zentralperspektive statt Draufsicht, aus 3–5 Ebenen, die sich beim
    Blättern und leicht von selbst gegeneinander verschieben (Tiefeneffekt): Hauptmenü und Auswahl an
    der Rennstrecke mit Tribüne, Werbebanden und vorbeifahrendem Auto, Tuning in der Werkstatt
    (Werkbank, Werkzeugwand, Reifenregal, Funkenflug), Gestaltung in der Lackierhalle (Farbregal,
    Lackierstand, Farbnebel, Lüfter), Erfolge in der Ruhmeshalle (Vitrinen mit Pokalen, Spots),
    Meisterschaft und Siegerehrung im Stadion bei Nacht (Flutlicht, LED-Wand, Lichtkegel, Blitzlichter,
    Feuerwerk), Optionen an der Strecke am Abend. Die Ebenen werden im Hintergrund einmal gemalt und
    vor dem Rennen wieder freigegeben
  * Scheinwerfer sitzen auch bei Sprüngen, im Tunnel und an Steigungen richtig vor dem Auto
  * Autos auf Rampen werden nicht mehr kurz von der Rampe verdeckt
  * Rotes **Fadenkreuz** auf dem Auto, das eine Rakete verfolgt (enger, sobald sie es erfasst hat);
    mit einer Rakete im Gepäck zeigt eine helle Zielmarke, wen sie treffen würde
  * **Shader-Effekte** (GPU-Programme in AGSL, ab Android 13, Grafik „Hoch“):
    * bewegte Wellen auf dem Wasser, die den Grund brechen, den Himmel spiegeln und in der Sonne
      glitzern
    * im Regen Tropfenringe auf der nassen Fahrbahn und Regentropfen auf der „Kameralinse“
    * Glühen um helle Lichter (Scheinwerfer, Laternen, Explosionen)
    * Farbstimmung je Wetter und Tageszeit: satter Mittag, entsättigter Regen, violett-warmer Abend,
      blaue Nacht
    * Druckwelle, die bei Explosionen das Bild verzerrt
    * Vignette am Bildrand
* **Turbo:** Jedes Auto hat eine **Turbo-Anzeige**, die sich während des Rennens auflädt (beim Driften
  und Springen schneller). Erst wenn sie voll ist, zündet der Turbo-Knopf; dann brennt der Turbo, bis die
  Anzeige leer ist. Der **Turbolader** aus der Werkstatt macht den Schub stärker – auf der höchsten Stufe
  so stark wie das Turbo-Extra.
* **Extras:** Die Extras schweben als leuchtende **Symbole** über der Fahrbahn – einzeln oder höchstens
  zu zweit nebeneinander, sodass man ihnen auch ausweichen kann. Man sieht vorher, was man bekommt. Ein
  neues Extra ersetzt das alte; dasselbe Extra noch einmal **stapelt sich bis 3×** (die Anzeige zeigt
  „x2“, „x3“). Ausgelöst wird mit dem Extra-Knopf:
  * **Turbo** – kurzer, kräftiger Schub nach vorn (so stark wie der voll getunte eingebaute Turbo)
  * **Rakete** – folgt der Strecke und sucht sich das nächste Auto vor dir, Explosion wirft es in die Luft
  * **Bombe** – wird nach hinten geworfen, tickt kurz und explodiert (auch bei Berührung)
  * **Blitz** – Blitze schlagen in alle Autos in der Nähe ein und machen sie einige Sekunden lang langsam
  * **Ölfleck** – bleibt hinter dir auf der Fahrbahn liegen, wer drüberfährt, dreht sich
  * **Schutzschild** – eine Blase hält einige Sekunden Raketen, Bomben, Blitze, Öl und Störsender ab
  * **Magnet** – zieht dich an das Auto vor dir heran (Windschatten-Sog)
  * **Sprungfeder** – katapultiert dich in die Luft, über Hindernisse und Gegner hinweg
  * **Störsender** – Funkstörung für alle Autos in der Nähe: Lenkung zuckt, Gas setzt aus
  * **Geist** – einige Sekunden durchscheinend und unverwundbar: keine gegnerische Waffe trifft, und
    nichts bremst – weder Pfützen, Schlamm, Sand und Schotter noch Öl oder die Krallen der Katze

  Die Computergegner setzen die Extras ebenfalls ein. Explosionen hinterlassen Brandflecken.
* Hindernisse zum Wegschubsen (Hütchen, Fässer, Bälle, Kürbisse …)
* **Untergründe:** Schlamm bremst, Sand ebenso, loser Schotter noch mehr, Wasser spritzt, Eis/Glibber ist rutschig, tiefes Wasser heißt „Platsch!“
* Bestzeiten (Runde und Rennen) werden pro Strecke und Variante gespeichert, Siege pro Strecke
* **Musik:** Jede Strecke hat ein eigenes, passendes Stück (eigene Kompositionen, live synthetisiert):
  Seerosenteich – gemütlicher Swing mit Marimba, Baustelle – Rock mit Powerchords und Amboss,
  Bauernhof – Bluegrass mit Banjo und Fiddle, Garten – Surf-Pop, Kurvenring – schneller Synth-Rock,
  Minigolf – Bossa Nova, Geisterfriedhof – Gruselwalzer mit Cembalo, Orgel und Theremin,
  Sprung-Arena – stampfender Big Beat mit Klatschen und Pfiff; dazu Menümusik.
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
./build.sh test    # prüft alle Strecken in allen vier Varianten und die Startstrecke des Editors
                   # (Kurvenradien, Abstände, Hindernisse) und lässt 4 KI-Autos auf allen Strecken
                   # und Schwierigkeiten komplette Rennen fahren
./build.sh shots   # Screenshots nach build/shots (Standard 2400x1080): Menü, Rennen, alle Extras,
                   # Siegerehrung, Wiederholung, Optionen, Garage, Lackiererei, Erfolge, Editor, Regen,
                   # Abend, Nacht mit Miniatur-Look, Geist, Meisterschaft, alle Strecken; mit
                   # Shader-Effekten (auf der CPU nachgerechnet), dazu *_plain.png ohne
./build.sh icons   # App-Icons neu erzeugen
```

## Aufbau

```
app/src/main/java/de/rccars/flitzer/
  MainActivity, GameView, AndroidGfx, AndroidImage, AndroidAudio   Android-Anbindung
  core/Game, MenuScreen, RaceScreen, Ui                            Bildschirme (Menü in Schritten), Preisgeld, Laden
  core/OptionsScreen, GarageScreen, ChallengesScreen               Optionen, Tuning, Erfolge
  core/Bench, Perf; GpuStats, GlTimer                              Leistungstest (Ablauf, Ergebnisseite; Messwerte auf Android)
  core/Backdrop, BackdropArt, ScenePainter, RoomArt, StadiumArt    Menü-Hintergründe in Ebenen (Strecke, Werkstatt, Lackierhalle, Ruhmeshalle, Stadion)
  core/CeremonyScreen                                              Siegerehrung nach der Meisterschaft
  core/Design, DesignScreen, SpecialDesigns                        Lackierungen, Malraster, Teile, Lackiererei, Sonderdesigns
  core/CarBaker, CarSprites                                        Software-Renderer für die Autos, Sprite-Sätze
  core/Shaders, Fx                                                 GPU-Programme (AGSL) und ihre Einstellungen je Bild
  core/Editor, EditorScreen                                        Streckeneditor (Modell, Prüfung, Bildschirm)
  core/Settings, Challenges, Ghost, Replay, Variants               Speicherstand, Erfolge, Geist, Wiederholung, Varianten
  core/Race, Car, CarSpec, AiDriver, Critter                       Rennen, Fahrphysik (120 Hz), Sprünge, KI, Tiere
  core/Track, TrackDef, TrackDefs, Path, Obstacle                  Strecken (Spline), Brücken, Tunnel, Abkürzungen
  core/Proj, G3, Noise                                             Schrägprojektion, 3D-Grundformen, Rauschen
  core/GroundPainter                                               Boden pro Pixel (Gras, Erde, Wasser, Schlamm …)
  core/PropPainter, CarRenderer, CritterPainter, StructurePainter  Requisiten, 3D-Autos, Tiere, Brücken/Tunnel
  core/WallPainter, Ambient                                        Streckenbegrenzungen, Animationen (Wasser, Lampen, Wolken, Nebel)
  core/Scenery, TrackTiles, WorldRenderer                          Tiefensortierung, Bildkacheln, Bildaufbau
  core/Items, ItemPainter                                          Extras als Symbole (Turbo, Rakete, Bombe, Blitz, Ölfleck, Schild, Magnet, Feder, Störsender, Geist)
  core/Particles, SkidMarks, Wakes, Synth, Sfx, Music              Effekte, Spuren, Bugwellen, Sound-Synthese, Musik
  AndroidGl, GlGameView                                            OpenGL-ES-3-Anbindung und GL-Ansicht (3D-Grafik)
  core/gl/Gl, GlGfx, GlPost, GlProgram, GlMesh, Mat4               GL-Schnittstelle, 2D-Zeichnen auf der GPU, Nachbearbeitung
  core/World3D, Scene3, Ground3, Struct3, Obj3, Mesh3              3D-Welt: Kamera, Licht, Schatten, Boden, Bauten, Hindernisse
  core/Car3D, CarModel, Crit3                                      3D-Autos (Lackatlas, Schlamm, Nässe, Reifenprofil), Tiere
desktop/src/de/rccars/flitzer/desktop/                             Desktop-Fenster, Tests, Screenshots, Icons,
                                                                   SoftShaders (Shader auf der CPU für Screenshots)
desktop/gl/                                                        GL-Anbindung über LWJGL, Testbögen (Autos, Tiere, Requisiten)
```

Eine neue Strecke wird in `TrackDefs` wie ein Band um eine Kette frei platzierter Kreise gelegt (`belt(...)`:
Kreisradius und Vorzeichen bestimmen Kurvenradius und -richtung, die Tangenten dazwischen sind die Geraden;
daraus wird ein geschlossener Spline; `path(...)` legt pro Kreis die Fahrbahnbreite fest). Dazu kommen
Sprünge über andere Abschnitte (`jump(...)`), versteckte Abkürzungen (`hidden(...)`), Extra-Symbole (`pickups(...)`), Brücken, Tunnel, Rampen, Abkürzungen, Zonen (Wasser,
Schlamm, Sand, Eis), Tiere, Hindernisse und Deko sowie die Schwierigkeit (`difficulty(stufe, kiTempo, weicheWände)`).
`./build.sh test` meldet zu enge Kurven, zu nahe Streckenteile oder Hindernisse auf der Fahrbahn und legt
Plan- und Vorschaubilder unter `build/preview` ab.

## Rennkommentator mit Sprachausgabe: Bewertung

**Kurz: machbar, ohne Bibliotheken und ohne Internet – als abschaltbare Option empfehlenswert, mit
ein paar Einschränkungen. Noch nicht eingebaut.**

* **Technik:** Android bringt mit `android.speech.tts.TextToSpeech` eine Sprachausgabe mit, die auf
  fast allen Geräten offline eine deutsche Stimme hat (Google-Sprachdienste oder Herstellerstimme). Das
  passt zur Regel „keine Bibliotheken, keine Dateien“: Die Sätze entstehen im Code, das Gerät spricht sie.
  Auf dem Desktop-Testsystem bliebe der Kommentator stumm (nur Textausgabe für die Tests).
* **Anlässe**, die das Rennen schon kennt: Startampel, Überholmanöver und Führungswechsel, Treffer mit
  Rakete, Bombe oder Blitz, Katze oder Windmühle erwischt jemanden, Abkürzung gefunden, großer Sprung,
  Turbo gezündet, letzte Runde, knappe Zieleinfahrt, Rundenrekord, Sieg in der Meisterschaft.
* **Umsetzung (Aufwand etwa 1–2 Tage):** eine Schnittstelle `Speech` im Kern (Android: TextToSpeech,
  Desktop: leer), ein `Commentator`, der die Ereignisse des Rennens bewertet und pro Anlass mehrere
  Satzvarianten mit Fahrernamen kennt („Turbo-Tina zieht vorbei!“), Prioritäten (Führungswechsel vor
  Hütchen umgefahren) und eine Pause von ein paar Sekunden zwischen zwei Sätzen, damit er nicht
  dauernd redet. Während er spricht, wird die Musik leiser. Eine Option „Kommentator: Aus / Wenig / Viel“.
* **Einschränkungen:**
  * Die Gerätestimme klingt sachlich und etwas roboterhaft, nicht wie ein aufgeregter Sportreporter;
    Tonhöhe und Tempo lassen sich anheben, Begeisterung nur begrenzt.
  * Der erste Satz kommt mit etwas Verzögerung (Stimme laden), danach meist nach 0,1–0,3 s. Für
    schnelle Ereignisse wie Überholmanöver reicht das, für ein „Jetzt!“ genau im Moment nicht.
  * Ist keine deutsche Stimme installiert, bleibt der Kommentator stumm (die Option zeigt das an).
  * Bei 3 Gegnern und kurzen Runden passiert viel – ohne strenge Auswahl wird es schnell zu viel
    Gerede. Die Satzlisten brauchen genug Abwechslung, sonst wiederholt es sich.
* **Alternative:** vorher aufgenommene Sprachschnipsel klingen lebendiger, widersprechen aber der
  Regel „keine Dateien“ und vergrößern die App; Sprachsynthese im eigenen Code (wie bei der Musik)
  wäre kaum verständlich. Darum: Geräte-Sprachausgabe.

## 3D-Grafik (OpenGL ES 3, Zweig `3d`)

Auf diesem Zweig wird das Rennen nicht mehr aus vorberechneten Bildern zusammengesetzt, sondern als
echte 3D-Welt auf dem Grafikchip gezeichnet (OpenGL ES 3.0, ab Android 5 mit passendem Gerät).
Die Spielmechanik, die Strecken und die feste Schrägansicht bleiben gleich.

* **Welt:** perspektivische Kamera mit flachem Blickwinkel, Boden als Kacheln mit Detailtextur und
  Licht pro Pixel, Sonnenschatten aus einer Schattenkarte (bei „Hoch“ 2048², weich gefiltert),
  Wasser mit eigenem Shader (Wellen, Tiefe, Spiegelung des Himmels, Glanzlichter), Brücken, Rampen, Tunnel und Mauern als
  Modelle, alle 57 Hindernisarten, Bäume, Büsche und Deko als 3D-Modelle (Laub wiegt sich im Wind).
* **Tiere und Gefahren** (Frosch, Huhn, Maulwurf, Hund, Katze, Enten, Pendel, Walze, Windmühle,
  Geist, Grube …) sind animierte 3D-Modelle aus Einzelteilen; Extras, Rakete und Bombe ebenso.
* **Autos** sind Netze aus denselben Flächen wie die alten Autobilder; Räder lenken, drehen und federn
  einzeln, die Lackierung (Muster, eigenes Malbild, Startnummer, Aufkleber) liegt als Atlas auf dem Netz.
  Dazu Glanz und Umgebungsspiegelung, Reifenprofil, **Schlamm** (Band unten und Spritzer, auf den
  Reifen mitdrehend) und bei Regen **Wassertropfen** mit Glanzpunkten.
* **Licht:** Sonne je Tageszeit, Himmels- und Bodenlicht, bis zu acht Punktlichter (Laternen,
  Scheinwerfer, Explosionen, Geist), Dunst in der Ferne.
* **Nachbearbeitung** (nur bei Grafik „Hoch“ mit Shader-Effekten): Glühen um helle Stellen,
  Farbstimmung je Wetter und Tageszeit, Vignette, Druckwellen bei Explosionen, Tropfen auf der Linse,
  Miniatur-Unschärfe oben und unten. Kantenglättung mit 4× MSAA, wo das Gerät es kann.
* **Qualitätsstufen:** „Niedrig“ ohne Dunst, „Niedrig“ und „Mittel“ mit kleinerer, einfacher
  gefilterter Schattenkarte und gröberen Bodenkacheln, „Hoch“ mit allem. Streckenteile außerhalb
  des Bildes werden nicht gezeichnet.
* **Optionen → 3D-Grafik An/Aus** schaltet zwischen 3D und den vorberechneten Bildern um. Scheitert
  OpenGL auf einem Gerät, schaltet sich die 3D-Grafik selbst ab (mit Hinweis), ein laufendes Rennen
  beginnt dann im Menü neu; über die Option lässt sie sich später wieder einschalten.

Getestet ist die 3D-Grafik bisher nur auf dem Desktop (Mesa llvmpipe, OpenGL ES 3.2 über LWJGL),
**noch nicht auf einem echten Handy** – Bildrate, Wärme und Treiberfehler müssen dort noch geprüft
werden. Desktop-Test (LWJGL-Jars im Klassenpfad):

```sh
java -Dgl=1 -cp build/deskgl:<lwjgl-jars> de.rccars.flitzer.desktop.Screens build/gl 1600 720 [tracks]
java -cp build/deskgl:<lwjgl-jars> de.rccars.flitzer.core.CarGallery build/cars    # Autos sauber, schlammig, nass
java -cp build/deskgl:<lwjgl-jars> de.rccars.flitzer.core.CritGallery build/crits  # Tiere
java -cp build/deskgl:<lwjgl-jars> de.rccars.flitzer.core.PropGallery build/props  # Hindernisse und Deko
```

## Leistungstest (Optionen → Leistungstest)

Der Test lässt das Spiel ohne Eingriff zweimal laufen, zuerst mit der 2D-Grafik (vorberechnete
Bilder), dann mit der 3D-Grafik, jeweils in zwei Abschnitten:

1. **Ruhig, 15 s:** Seerosenteich bei Sonne, nur das eigene Auto, keine Extras.
2. **Aufwändig, 25 s:** Geisterfriedhof bei Nacht und Regen, vier Autos mit Waffen, dazu alle 0,9 s
   eine Explosion neben der Fahrbahn, alle 1,7 s ein Blitz und laufend neue Raketen und Bomben.

Das Auto fährt per Autopilot, Startampel und Ladezeit zählen nicht mit (die Ladezeit steht extra in der
Tabelle). Gemessen wird mit der Grafikstufe aus den Optionen; der Akkusparmodus ist während des Tests aus
und wird danach wiederhergestellt, ebenso die gewählte Grafik (2D oder 3D). Abbrechen über „Abbrechen“,
die Zurück-Taste oder durch Verlassen der App.

| Wert | Woher |
|---|---|
| Bilder/s, langsamste 1 % | Abstand zwischen zwei Bildern des Spiels |
| Rechenzeit je Bild | Zeit für Spiellogik und Zeichenbefehle eines Bildes |
| CPU-Last, Kerne belegt | Rechenzeit des ganzen App-Prozesses (alle Threads) je Sekunde, geteilt durch die Kernzahl |
| Spiel-Thread ausgelastet | Rechenzeit des Threads, der Spiel und Zeichnen ausführt |
| GPU-Zeit je Bild | 3D: Zeitmessung auf dem Grafikchip (`GL_EXT_disjoint_timer_query`); 2D: Android-Bildstatistik (ab Android 12) |
| GPU-Last | Auslastungswert des Grafiktreibers, wenn lesbar (Adreno/Qualcomm, viele Mali- und MediaTek-Geräte); sonst geschätzt als GPU-Zeit × Bilder/s (mit „≈“ markiert) |

Die Ergebnisseite zeigt die Tabelle und den Verlauf je halbe Sekunde (Bilder/s, CPU-Last, GPU-Last);
„Teilen“ schickt die Zusammenfassung mit allen Messpunkten als Text (CSV mit `;`). Nicht jedes Handy
gibt alle Werte heraus, fehlende Werte stehen als „–“ da. Auf dem Desktop läuft der Test mit

```sh
java [-Dgl=1] -cp build/deskgl:<lwjgl-jars> de.rccars.flitzer.desktop.BenchRun build/bench 1280 576
```

## Grafikbeschleunigung (3D): Bewertung

*(Frühere Einschätzung für die Bilder-Grafik; auf diesem Zweig ist der Umbau auf OpenGL umgesetzt, siehe oben.)*

**Kurz: Die Grafikkarte wird bereits genutzt; ein Umbau auf OpenGL lohnt sich nicht. Gezielte
GPU-Effekte schon, und die sind eingebaut.**

* **Was schon auf der GPU läuft:** Das Spiel zeichnet in eine `View` mit Hardware-Beschleunigung.
  Android setzt jeden Canvas-Befehl (Bildkacheln, Sprites, Verläufe, Pfade, Ebenen, Blend-Modi) intern
  in OpenGL ES/Vulkan um. Die teuren Teile – Boden pro Pixel, Requisiten, 3D-Autos – werden einmal beim
  Laden auf der CPU berechnet und dann nur noch als Bilder gezeichnet. Pro Bild bleiben ein paar Dutzend
  Kacheln, die Sprites und einige hundert einfache Formen; das schafft die GPU auch auf günstigen
  Handys mit 60 Bildern pro Sekunde.
* **Kompletter Umbau auf OpenGL ES / Vulkan (echtes 3D):** würde Kamerafahrten aus beliebigen
  Winkeln, echte Echtzeit-Schatten und Reflexionen erlauben, hieße aber: Renderer, alle Modelle,
  Boden, Wasser, Requisiten und Effekte neu schreiben, Shader für alle Materialien, ein eigenes
  Desktop-Testsystem und deutlich mehr Akku- und Wärmelast. Für die feste Schrägansicht eines
  RC-Rennspiels gewinnt man wenig, was die vorberechneten Bilder nicht schon zeigen. **Nicht empfohlen.**
* **Empfohlener Mittelweg (umgesetzt):**
  * Autos werden mit eigenem Z-Puffer-Renderer aus 48 Winkeln **vorgerendert** (weiches Licht, Glanz,
    Umgebungsspiegelung) und als Bild gezeichnet – sieht aus wie 3D, kostet wie 2D.
  * **Ebenen und Blend-Modi** (Canvas `saveLayer`, `PorterDuff` SCREEN / DST_OUT) für die Lichtkarte
    am Abend und in der Nacht: läuft komplett auf der GPU.
  * **Miniatur-Look** mit echter GPU-Unschärfe über `RenderNode` + `RenderEffect` (ab Android 12,
    per Reflection angesprochen, damit die App weiter ab Android 5 läuft). Ältere Geräte zeigen das
    Bild einfach scharf.
  * **Shader** (`RuntimeShader`, AGSL, ab Android 13; Quelltext in `core/Shaders`):
    * Ablauf: Der Boden wird in einen `RenderNode` gezeichnet und durch das Programm GROUND
      gezeichnet. Dafür gibt es eine beim Laden berechnete Karte (Wasser, Tiefe, Fahrbahn).
    * Die ganze Szene wird ebenso aufgenommen. BRIGHT, Unschärfe und SCREEN-Blending ergeben das
      Glühen, GRADE danach Farbstimmung, Druckwellen, Linsentropfen und Vignette.
    * Alles ist eine `RenderEffect`-Kette auf der GPU. Die Anzeige (HUD) bleibt unberührt.
    * Kompiliert ein Programm auf einem Gerät nicht, schaltet das Spiel die Shader still ab und
      zeigt das bisherige Bild.
    * Auf älteren Android-Versionen gibt es die Effekte nicht; die Option zeigt das an.
    * Das Desktop-Testsystem rechnet dieselbe Mathematik auf der CPU nach
      (`desktop/SoftShaders`), damit die Screenshots zeigen, was das Handy zeigt.
* **Vorgerendert oder live? (Messung, Version 4.0.1)** Gemessen mit dem Desktop-Testsystem, Rennen
  mit vier Autos:

  | | Live als Vektorgrafik | Vorgerendert |
  |---|---|---|
  | Zeichenbefehle pro Auto | ca. 107 Flächen | 1–2 Bilder + Antenne (ca. 9) |
  | Anteil der Autos an allen Befehlen eines Rennbilds | ca. 15 % | ca. 2 % |
  | Rechenzeit pro Auto und Bild (Java, PC) | 22 µs | 2 µs |
  | Speicher | – | ca. 3–4 MB pro Auto im Rennen, ca. 15 MB fürs Drehteller-Auto |
  | Ladezeit | – | ca. 0,25 s pro Auto am PC (Handy: einige Sekunden, im Hintergrund) |
  | Lackierung (Muster, Malerei, Nummern) | nur eine Farbe pro Fläche | pixelgenau |
  | Licht | flach pro Fläche, frei änderbar | weich, Glanz, Spiegelung; Sonnenrichtung eingebacken |

  Ergebnis: Der Geschwindigkeitsgewinn ist spürbar, aber nicht riesig, weil der Rest des Bildes
  (Requisiten, Effekte) ohnehin die meisten Befehle braucht. Entscheidend ist die Optik: Ohne
  Vorrendern wären Muster, Malerei und Startnummern aus der Lackiererei kaum zu sehen. Darum bleibt es
  dabei. Die Fehler aus 4.0 sind behoben:
  * Die Räder sind jetzt Teil des Bildes, sodass die Karosserie sie richtig verdeckt.
  * Zwischen zwei Blickwinkeln wird überblendet.
  * Die Winkelkorrektur sitzt auf halber Höhe; der Rest-Versatz liegt im Menü unter 1 Pixel statt
    bei ±2,6 Pixeln.
  * Jedes Bild ist auf seinen Inhalt zugeschnitten, das spart etwa 60 % Speicher.
  * Seit 4.5.1 zappelt das Auto auf dem Drehteller auch dann nicht mehr, wenn seine Bilder noch im
    Hintergrund gerechnet werden (nach einem Autowechsel oder einem Rennen): Es wird zwischen den
    nächsten fertigen Bildern überblendet, neue Bilder werden weich eingeblendet, und gerechnet wird
    zuerst eine grobe Runde ab dem sichtbaren Winkel, dann die Winkel, zu denen sich das Auto als Nächstes
    dreht. Gemessen (am PC nachgestellt, ein Bild pro 0,1–0,25 s): Die Räder springen von Bild zu Bild
    nur noch halb so weit, im Mittel ist die Bewegung etwa doppelt so ruhig.

  Was vorgerenderte Autos nicht von selbst können, ist Licht aus wechselnder Richtung (z. B. eine
  Explosion, die nur eine Seite anstrahlt). Das löst seit 4.2 die Normalen-Karte (nächster Punkt).
* **Live-Licht auf den vorgerenderten Autos (Version 4.2, nur Qualität „Hoch“ mit Shadern):**
  * Beim Vorrendern entsteht pro Winkel zusätzlich eine **Normalen-Karte** in halber Auflösung.
    Sie speichert, in welche Richtung jeder Pixel zeigt (im Blickrahmen der Kamera) und aus welchem
    Material er ist: matt, Lack, Glas oder Lampe. Das kostet etwa 20 % mehr Speicher pro Auto,
    nicht das Doppelte.
  * Das AGSL-Programm CAR_LIGHT setzt jeden Pixel auf halber Autohöhe in 3D zurück und beleuchtet ihn
    mit bis zu **vier Lichtern** in der Nähe: weiches Streulicht plus Glanzpunkte je nach Material.
    Lampen leuchten selbst und bleiben unverändert.
  * Lichtquellen: Explosionen (orange), Blitze (blauweiß, flackernd), Raketenflammen, Turboflammen;
    am Abend und in der Nacht auch Scheinwerfer und Rück- bzw. Bremslichter der anderen Autos (nur in
    ihre Richtung), Laternen und Kürbisse. Pro Auto zählen die vier stärksten.
  * Die Lichter werden in den Winkel des jeweiligen Bildes gedreht. Darum passt die Beleuchtung auch
    beim Überblenden zwischen zwei Winkeln.
  * Ohne Shader-Unterstützung werden keine Normalen-Karten gebacken; die Autos sehen aus wie bisher.
  * Das Desktop-Testsystem rechnet das Licht auf der CPU nach (`SoftShaders.carLight`). Die Screens
    erzeugen dafür zusätzlich `*_unlit.png` zum Vergleich.

  ![Live-Licht: oben links ohne, rechts mit (Scheinwerfer am Abend); darunter ohne Licht, dann Licht von links, rechts, vorne und hinten (orange Explosion, blauer Blitz)](docs/carlight.jpg)
