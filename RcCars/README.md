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

Gefahren wird ein einzelnes Rennen, ein **Zeitfahren gegen den eigenen Geist**, eine
von **vier Meisterschaften** (Strecken 1–4, Strecken 5–8, alle acht oder vier zufällige) oder im
**Mehrspieler** mit bis zu vier Handys gegeneinander – im selben WLAN, ohne Router über ein Netz, das ein
Handy aufspannt, oder über einen eigenen Server, der im Docker-Container läuft. Jede Strecke gibt es **normal, rückwärts, gespiegelt**
und gespiegelt-rückwärts, bei **Sonne, Regen** (Pfützen, weniger Grip) oder am **Abend** mit
Scheinwerfern. Mit dem **Preisgeld aus der Meisterschaft** werden in der **Werkstatt** Reifen, Motor
und Akku verbessert – auch zwischen den Rennen einer Meisterschaft; Auto und Gestaltung stehen dagegen
für die ganze Meisterschaft fest. Nach dem letzten Rennen gibt es eine **Siegerehrung** im
Abendstadion. 15 **Erfolge** schalten jeweils ein passendes **Sonderdesign** frei. Nach jedem Rennen
gibt es eine **Wiederholung**, und im **Streckeneditor** baut man beliebig viele eigene Strecken aus
Kreisen und Geraden – mit Titel und dem eigenen Namen als Autor. Im Mehrspieler lassen sich eigene Strecken
**freigeben**, der Gastgeber kann sie auswählen, und wer darf, speichert sie bei sich.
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

Alles (Grafik, Musik, Sound, Strecken) wird im Code erzeugt: Die Rennwelt ist eine echte 3D-Szene auf
dem Grafikchip (OpenGL ES 3.0) – Boden, Wasser, Bauten, Requisiten, Tiere und Autos sind Modelle, die beim
Laden einer Strecke aus dem Code gebaut werden, mit Sonnenschatten, Lichtern und Nachbearbeitung. Es gibt
keine Bilddateien außer dem App-Icon und keine Bibliotheken.
Alle Strecken, Autos und Grafiken sind eigene Entwürfe.

![Rennen](docs/race.jpg)

![Mehrspieler: Wege zum Mitspielen, Lobby des Gastgebers, Rennen mit Namensschild über dem Auto des anderen, Ergebnis](docs/multiplayer.jpg)

![Name beim ersten Start; Streckenliste des Editors mit eigenen und gespeicherten Strecken; Strecken teilen; Lobby mit geteilter Strecke und Tuning; Mein Tuning; gespeicherte fremde Strecke im Menü](docs/library.jpg)

![Extras als Symbole auf der Strecke, Extra-Knopf mit Stapelzähler und Turbo-Knopf mit Ladering](docs/items.jpg)

![Rakete mit Fadenkreuz auf dem verfolgten Auto; Explosion](docs/missile.jpg)

![Menü in Schritten: Modus, Auto, Strecke mit fahrendem Auto, Meisterschaft mit Tabelle](docs/menu.jpg)

![Menü-Hintergründe: Rennstrecke, Werkstatt, Lackierhalle, Ruhmeshalle, Rennstrecke am Abend, Stadion](docs/backdrops.jpg)

![Siegerehrung nach der Meisterschaft; Werkstatt während der Meisterschaft (Auto fest)](docs/ceremony.jpg)

![Regen und Abend](docs/weather.jpg)

![Werkstatt, Editor, Zeitfahren mit Geist (blasses Auto), Meisterschaft mit Preisgeld](docs/modes.jpg)

![Lackiererei: Lackierung, selbst malen, Teile, Sonderdesigns aus Erfolgen](docs/design.jpg)

![Die vier Autos als 3D-Modelle (Monstertruck, Stadium Truck, Baja Bug, Buggy), von oben nach unten sauber, schlammig, nass](docs/cars.jpg)

![Licht: Abend mit Scheinwerfern, Nacht mit Miniatur-Look, Podest nach dem Rennen](docs/light.jpg)

![Shader-Effekte: Regen, Abend, Nacht, Explosion – links ohne, rechts mit](docs/shaders.jpg)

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
* **Menü in Schritten:** erst den **Modus** wählen (Meisterschaft, Einzelrennen, Zeitfahren, Mehrspieler), dann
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
  * **Mehrspieler** – bis zu vier Handys fahren gegeneinander, freie Plätze füllen auf Wunsch
    Computer-Autos (siehe unten)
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
  Bodenwelle automatisch an. Der Editor beginnt mit der **Liste aller eigenen Strecken** (so viele man
  will, als Kärtchen mit Plan, Titel und Thema); **Neue Strecke** fragt nach dem **Titel** (umbenennen geht
  über das Stift-Feld oben). Jede Strecke speichert ihren **Autor**; ein Schild zeigt, ob sie **EIGENE** ist
  oder **VON …** jemand anderem (im Mehrspieler gespeichert). Fremde Strecken lassen sich fahren, aber nicht
  ändern – **Kopie** macht daraus eine eigene. Fertige Strecken stehen im Menü hinter den acht festen und
  lassen sich in allen Modi fahren; Rekorde bleiben bei ihrer Strecke, auch wenn andere gelöscht werden.
  Die drei Speicherplätze älterer Versionen werden beim ersten Start übernommen.
* **Name:** Beim allerersten Start fragt das Spiel nach dem Namen. Er steht bei den eigenen Strecken und
  ist der Name im Mehrspieler (ändern lässt er sich dort). Erlaubt sind nur Buchstaben (auch Umlaute und
  Akzente), Ziffern, Leerzeichen und `- _ .`, höchstens 16 Zeichen.
* **Optionen:** Ton, Musik, Lenkung (Tasten / Joystick / Neigen), Lenkhilfe, Grafikqualität
  (Niedrig / Mittel / Hoch), **Shader-Effekte** (nur bei Grafik „Hoch“),
  **Miniatur-Look** (Tilt-Shift-Unschärfe oben und unten, nur bei Grafik „Hoch“)
  und Akkusparmodus (30 Bilder pro Sekunde, weniger Effekte); dazu der **Leistungstest** (Bildrate,
  CPU- und GPU-Last, siehe unten)
* **Lackiererei** (Autoauswahl → Gestalten): Lackierung, Akzentfarbe, Startnummer, Zufallsdesign; selbst
  malen mit Pinsel, Radierer und Füllen; Reifen, Felgen, Spoiler, Antenne, Helm, Unterbodenlicht,
  Turboflamme, Scheinwerfer; freigeschaltete Sonderdesigns. Gespeichert pro Auto, die Gegner fahren eigene Lackierungen mit Aufklebern.
* **Grafik:**
  * 3D-Autos mit lenkenden, federnden Rädern, Glanz, wackelnder Antenne mit Fähnchen, Startnummern,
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
  * **Shader-Effekte** (OpenGL-Shader, Grafik „Hoch“):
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

## Mehrspieler

Bis zu **vier Handys** fahren dasselbe Rennen. Im Menü die Karte **Mehrspieler** wählen, das Auto
aussuchen (mit der eigenen Gestaltung; Tuning nur, wenn der Gastgeber es erlaubt, siehe unten) und dann
einen der drei Wege:

* **Im selben WLAN:** Ein Handy tippt auf **Spiel eröffnen**. Die anderen sehen das Spiel unter
  „Offene Spiele in der Nähe“ und tippen auf **Beitreten**. Taucht es nicht auf (manche Router lassen die
  Suche nicht durch), steht beim Gastgeber die Adresse, die man mit **Adresse eingeben** eintippt.
* **Ohne Router (Wi-Fi Direct):** Ein Handy tippt auf **WLAN aufspannen**. Es macht ein eigenes WLAN auf
  und zeigt dessen Namen und Passwort an; das Spiel ist darin schon eröffnet. Die anderen verbinden sich in
  den WLAN-Einstellungen des Handys mit diesem Netz und tippen dann auf das gefundene Spiel. Dafür fragt
  Android einmal nach der Erlaubnis für Geräte in der Nähe und den Standort (Wi-Fi Direct braucht sie). Genauso
  geht es mit dem **Hotspot** eines Handys: Hotspot an, die anderen verbinden sich, dann wie im WLAN.
* **Über einen Server:** Adresse des Servers eingeben (z. B. `rennen.example.de` oder `1.2.3.4:47800`) und
  **Verbinden**. Auf dem Server gibt es **Räume**: Einer tippt auf **Raum eröffnen** und sagt den anderen
  den **Code aus vier Buchstaben**; die anderen tippen auf den Raum in der Liste oder auf **Code eingeben**.

In der **Lobby** sieht man alle Spieler mit Auto und Status (in der Lobby, lädt, bereit, fährt, im Ziel).
Der Gastgeber wählt Strecke, Variante, Wetter, Runden, Extras an/aus, wie viele **Computer-Autos** die
freien Plätze auffüllen und wie stark sie sind, und startet das Rennen. Alle laden die Strecke, und die
Ampel springt bei allen im selben Moment an. Über den anderen Autos steht der **Name** des Spielers.
**Pause** hält das Rennen nicht an: Die anderen fahren weiter, das eigene Auto rollt aus. **Aufgeben**
führt zurück in die Lobby, **Spiel verlassen** ins Hauptmenü. Wer das Spiel verlässt oder die Verbindung
verliert, scheidet aus: Sein Auto wird durchsichtig und rutscht ans Ende. Kommt eine App nach kurzer Zeit
aus dem Hintergrund zurück, fährt ihr Auto wieder mit. Nach dem Ziel zeigt die Ergebnisliste, wer noch
fährt; mit **Zur Lobby** geht es zum nächsten Rennen. Preisgeld und Erfolge gibt es im Mehrspieler nicht,
der eigene Rundenrekord zählt aber.

**Eigene Strecken teilen:** Eigene Strecken werden **nur übertragen, wenn man sie ausdrücklich freigibt** –
der Gastgeber blättert sonst nur durch die acht festen. In der Lobby führt **Strecken teilen** zur Liste
der eigenen Strecken; **Freigeben** schickt eine an alle im Raum (höchstens acht gleichzeitig), der
zweite Knopf legt fest, ob die anderen sie **speichern** dürfen („Speichern erlaubt“) oder nur mitfahren
(„Nur fahren“, so ist es nach dem Freigeben eingestellt). Das können Gastgeber **und Gäste**. Rechts
stehen die Strecken, die die anderen freigegeben haben, mit **Speichern**, wenn es erlaubt ist (ein
gelber Punkt am Knopf zählt sie). Der Gastgeber blättert mit den Pfeilen durch die festen und danach
durch alle geteilten Strecken; die Lobby zeigt sie mit Plan, Autor und Schild (EIGENE / VON …), und Gäste
können die gewählte direkt mit **Strecke speichern** übernehmen. Gespeichert wird sie bei den eigenen
Strecken (als fremde, mit ihrem Autor). Nimmt jemand die Freigabe zurück oder verlässt den Raum, wählt
der Gastgeber automatisch wieder die feste Strecke von vorher. Eine Strecke, die nicht gespeichert werden
darf, ist nach dem Rennen wieder weg.

**Tuning:** Der Gastgeber legt mit **Tuning: Aus / Erlaubt** fest, ob getunte Autos fahren. **Mein
Tuning** (in der Lobby oder bei der Autowahl) stellt Reifen, Motor, Akku und Turbolader frei auf Stufe 0
bis 3 – unabhängig vom Preisgeld und von dem, was in der Werkstatt gekauft wurde, für jedes Auto getrennt.
Ist Tuning aus, fahren alle Autos wie ab Werk; die Lobby zeigt „getunt“ bei den Spielern.

**Sicherheit:** Alles, was von anderen kommt, wird geprüft, bevor es benutzt oder angezeigt wird. Namen
und Streckentitel werden auf erlaubte Zeichen gekürzt (keine Steuer-, Richtungs- oder unsichtbaren
Zeichen, höchstens 16 bzw. 24 Zeichen) – auf dem Handy und auf dem Server. Eine geteilte Strecke ist
reiner Text (höchstens 4 KB), der nur als Kreis- und Zahlenliste gelesen wird; sie muss sich lesen lassen
und dieselbe Prüfung wie im Editor bestehen (endliche Zahlen, innerhalb des Plans, fahrbar), sonst wird
sie abgewiesen. Pro Spieler zählen höchstens acht Strecken, und eingehende Listen werden höchstens alle
0,3 Sekunden ausgewertet. Der Server speichert pro Spieler höchstens 2 KB Profil und pro Raum 512 Byte
Einstellungen und nimmt Raumcodes nur aus A–Z und 0–9 an.

**So funktioniert es:** Jedes Handy rechnet sein eigenes Auto (der Gastgeber auch die Computer-Autos)
und schickt 30-mal pro Sekunde Ort, Tempo und Zustand. Die anderen zeigen es eine Zehntelsekunde
verzögert und gleiten weich zwischen den Meldungen; fehlt eine, fährt das Auto kurz in seiner Richtung
weiter. Benutzte Extras werden als Ereignis geschickt: Jedes Handy lässt die Rakete, die Bombe oder den
Blitz selbst fliegen, und **ob ein Auto getroffen wird, entscheidet das Handy, das es fährt** – so
fühlt sich das eigene Auto nie verzögert an. Zusammenstöße schieben nur das eigene Auto (das andere
Handy rechnet den Stoß für sein Auto selbst). Eine gemeinsame Uhr (vom Gastgeber bzw. Server, mit dem
schnellsten Ping abgeglichen) legt den Start fest, und die Rennzeit aller Handys läuft nach ihr – deshalb
stimmen Zielzeiten und Reihenfolge überall überein.

Im WLAN läuft der „Server“ unsichtbar auf dem Handy des Gastgebers (TCP-Port 47800, die Suche über
UDP-Port 47801). Der eigenständige Server ist derselbe Programmteil (`core/net`), nur ohne Spiel.

## Mehrspieler-Server (Docker)

Der Server kennt nur Räume und reicht die Daten der Spieler weiter; gerechnet wird auf den Handys. Er
braucht kaum Leistung (etwa 25 MB Speicher) und nur **einen offenen TCP-Port, 47800**.

```sh
cd RcCars
docker compose -f server/docker-compose.yml up -d     # bauen und starten
docker compose -f server/docker-compose.yml logs -f   # Protokoll: wer kommt, welche Räume
```

oder ohne Compose:

```sh
docker build -f server/Dockerfile -t rcflitzer-server .
docker run -d --name rcflitzer -p 47800:47800 --restart unless-stopped rcflitzer-server
```

Einstellungen über Umgebungsvariablen: `SERVER_NAME` (steht in der App über der Raumliste),
`PORT` (Standard 47800), `MAX_ROOMS` (200), `MAX_CONNECTIONS` (400) und `LAN_DISCOVERY=1`, wenn der Server
im selben Netz wie die Handys steht und von deren Suche gefunden werden soll (dann mit
`--network host`, weil die Suche über UDP-Rundruf läuft). Der Container läuft als normaler Benutzer und
meldet seinen Zustand über einen eingebauten Healthcheck. Für Spiele übers Internet muss Port 47800 am
Router bzw. in der Firewall freigegeben sein; die Verbindung ist nicht verschlüsselt (es werden nur
Spielernamen und Fahrdaten übertragen).

Ohne Docker startet `./build.sh server` denselben Server direkt mit Java.

**Ab Version 5.2 nach dem Update neu bauen** (`docker compose -f server/docker-compose.yml up -d --build`):
Das Protokoll hat sich geändert (Version 2), ein alter Server weist neue Apps ab und umgekehrt.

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
und zeichnet über eine kleine `Gfx`-Schnittstelle, die Welt über die GL-Schnittstelle `core/gl/Gl`. Unter
`desktop/` läuft derselbe Kern mit OpenGL über LWJGL (die Jars lädt `build.sh` beim ersten Aufruf nach
`build/lwjgl`; ohne Bildschirm über `xvfb-run`):

```sh
./build.sh play [einstellungen.txt]
                   # Spiel im Desktop-Fenster (Pfeiltasten, Enter, Esc/Rücktaste; Maus = Finger);
                   # mit eigener Einstellungsdatei laufen zwei Fenster als zwei Spieler
./build.sh test    # prüft alle Strecken in allen vier Varianten und die Startstrecke des Editors
                   # (Kurvenradien, Abstände, Hindernisse) und lässt 4 KI-Autos auf allen Strecken
                   # und Schwierigkeiten komplette Rennen fahren
./build.sh shots   # Screenshots nach build/shots (1600x720): Menü, Rennen, alle Extras,
                   # Name beim ersten Start, Siegerehrung, Wiederholung, Optionen, Garage, Lackiererei,
                   # Erfolge, Streckenliste und Editor, Regen,
                   # Abend, Nacht mit Miniatur-Look, Geist, Meisterschaft; mit Shader-Effekten,
                   # dazu *_plain.png ohne; zum Schluss der Mehrspieler (20_… bis 24_…)
./build.sh nettest # Mehrspieler: Server und zwei Spiele im selben Prozess – Suche im WLAN, Beitritt,
                   # Einstellungen, gemeinsamer Start, Fahrzeuge am richtigen Ort, Extras, gleiche
                   # Zielzeiten und Reihenfolge auf beiden Seiten, ein Spieler fällt aus, Räume und Codes;
                   # Namen mit unerlaubten Zeichen, Übernahme alter Editor-Plätze, Strecken nur nach
                   # Freigabe, Speichern mit/ohne Erlaubnis, kaputte Freigaben, Rennen auf der Strecke
                   # eines Gasts mit Tuning
./build.sh nettest rennen.example.de:47800
                   # dasselbe Rennen über einen laufenden Server, z. B. den Docker-Container
./build.sh server  # Mehrspieler-Server ohne Docker starten
./build.sh bench   # Leistungstest ohne Fenster, Ergebnis nach build/bench
./build.sh icons   # App-Icons neu erzeugen
```

## Aufbau

```
app/src/main/java/de/rccars/flitzer/
  MainActivity, AndroidGfx, AndroidImage, AndroidAudio             Android-Anbindung
  core/Game, MenuScreen, RaceScreen, Ui                            Bildschirme (Menü in Schritten), Preisgeld, Laden
  core/OptionsScreen, GarageScreen, ChallengesScreen               Optionen, Tuning, Erfolge
  core/Bench, Perf; GpuStats, GlTimer                              Leistungstest (Ablauf, Ergebnisseite; Messwerte auf Android)
  core/Backdrop, BackdropArt, ScenePainter, RoomArt, StadiumArt    Menü-Hintergründe in Ebenen (Strecke, Werkstatt, Lackierhalle, Ruhmeshalle, Stadion)
  core/CeremonyScreen                                              Siegerehrung nach der Meisterschaft
  core/Design, DesignScreen, SpecialDesigns                        Lackierungen, Malraster, Teile, Lackiererei, Sonderdesigns
  core/CarBaker, Fx                                                Lackierung der Autos (Atlas), Effekt-Einstellungen je Bild
  core/Editor, EditorScreen                                        Streckeneditor (Modell, Prüfung, Liste, Bildschirm)
  core/TrackLib, TrackSketch, NameScreen                           Eigene Strecken (Titel, Autor, eigene/fremde), Mini-Plan, Name beim ersten Start
  core/Settings, Challenges, Ghost, Replay, Variants               Speicherstand, Erfolge, Geist, Wiederholung, Varianten
  core/Race, Car, CarSpec, AiDriver, Critter                       Rennen, Fahrphysik (120 Hz), Sprünge, KI, Tiere
  core/Track, TrackDef, TrackDefs, Path, Obstacle                  Strecken (Spline), Brücken, Tunnel, Abkürzungen
  core/Proj, G3, Noise                                             Schrägprojektion, 3D-Grundformen, Rauschen
  core/GroundPainter                                               Boden pro Pixel (Gras, Erde, Wasser, Schlamm …)
  core/PropPainter, CarRenderer, CritterPainter, StructurePainter  Requisiten, 3D-Autos, Tiere, Brücken/Tunnel
  core/WallPainter, Ambient                                        Streckenbegrenzungen, Animationen (Wasser, Lampen, Wolken, Nebel)
  core/Scenery, TrackArt, WorldRenderer                            Tiefensortierung, Streckenübersicht, Bildaufbau
  core/Items, ItemPainter                                          Extras als Symbole (Turbo, Rakete, Bombe, Blitz, Ölfleck, Schild, Magnet, Feder, Störsender, Geist)
  core/Particles, SkidMarks, Wakes, Synth, Sfx, Music              Effekte, Spuren, Bugwellen, Sound-Synthese, Musik
  AndroidGl, GlGameView                                            OpenGL-ES-3-Anbindung und GL-Ansicht
  core/gl/Gl, GlGfx, GlPost, GlProgram, GlMesh, Mat4               GL-Schnittstelle, 2D-Zeichnen auf der GPU, Nachbearbeitung
  core/World3D, Scene3, Ground3, Struct3, Obj3, Mesh3              3D-Welt: Kamera, Licht, Schatten, Boden, Bauten, Hindernisse
  core/Car3D, CarModel, Crit3                                      3D-Autos (Lackatlas, Schlamm, Nässe, Reifenprofil), Tiere
  core/NetPlay, MultiScreen                                        Mehrspieler: Raum, Rennstart, Abgleich der Autos und Extras; Bildschirm
  core/net/Proto, Relay, RelayMain, NetClient, Discovery           Protokoll, Server (auch auf dem Handy), Verbindung, Suche im WLAN
  AndroidNet                                                       WLAN-Sperren, Texteingabe, Wi-Fi Direct
server/Dockerfile, docker-compose.yml                              Mehrspieler-Server als Container
desktop/src/de/rccars/flitzer/desktop/                             Tests, Screenshots, Leistungstest, Icons
desktop/src/de/rccars/flitzer/core/NetTest, NetShots               Mehrspieler-Test und -Screenshots
desktop/gl/                                                        GL-Anbindung über LWJGL, Desktop-Fenster (GlWindow),
                                                                   Testbögen (Autos, Tiere, Requisiten)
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

## 3D-Grafik (OpenGL ES 3)

Seit Version 5.0 wird das Rennen nur noch als echte 3D-Welt auf dem Grafikchip gezeichnet (OpenGL ES 3.0,
ab Android 5 mit passendem Gerät). Die frühere 2D-Grafik aus vorberechneten Bildern ist entfernt; der
Leistungstest hatte gezeigt, dass die 3D-Grafik flüssiger läuft. Die Spielmechanik, die Strecken und die
feste Schrägansicht sind gleich geblieben.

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
* **Ohne OpenGL ES 3.0** zeigt die App beim Start einen Hinweis, dass das Gerät nicht reicht. Fällt
  OpenGL im Betrieb aus (Treiberfehler), erscheint ein Hinweis mit der Fehlermeldung und der Bitte,
  die App neu zu starten.

Weitere Testbögen auf dem Desktop (LWJGL-Jars im Klassenpfad):

```sh
java -cp build/deskgl:<lwjgl-jars> de.rccars.flitzer.core.CarGallery build/cars    # Autos sauber, schlammig, nass
java -cp build/deskgl:<lwjgl-jars> de.rccars.flitzer.core.CritGallery build/crits  # Tiere
java -cp build/deskgl:<lwjgl-jars> de.rccars.flitzer.core.PropGallery build/props  # Hindernisse und Deko
```

## Leistungstest (Optionen → Leistungstest)

Der Test lässt das Spiel etwa eine Minute ohne Eingriff laufen, in zwei Abschnitten:

1. **Ruhig, 15 s:** Seerosenteich bei Sonne, nur das eigene Auto, keine Extras.
2. **Aufwändig, 25 s:** Geisterfriedhof bei Nacht und Regen, vier Autos mit Waffen, dazu alle 0,9 s
   eine Explosion neben der Fahrbahn, alle 1,7 s ein Blitz und laufend neue Raketen und Bomben.

Das Auto fährt per Autopilot, Startampel und Ladezeit zählen nicht mit (die Ladezeit steht extra in der
Tabelle). Gemessen wird mit der Grafikstufe aus den Optionen; der Akkusparmodus ist während des Tests aus
und wird danach wiederhergestellt. Abbrechen über „Abbrechen“,
die Zurück-Taste oder durch Verlassen der App.

| Wert | Woher |
|---|---|
| Bilder/s, langsamste 1 % | Abstand zwischen zwei Bildern des Spiels |
| Rechenzeit je Bild | Zeit für Spiellogik und Zeichenbefehle eines Bildes |
| CPU-Last, Kerne belegt | Rechenzeit des ganzen App-Prozesses (alle Threads) je Sekunde, geteilt durch die Kernzahl |
| Spiel-Thread ausgelastet | Rechenzeit des Threads, der Spiel und Zeichnen ausführt |
| GPU-Zeit je Bild | Zeitmessung auf dem Grafikchip (`GL_EXT_disjoint_timer_query`) |
| GPU-Last | Auslastungswert des Grafiktreibers, wenn lesbar (Adreno/Qualcomm, viele Mali- und MediaTek-Geräte); sonst geschätzt als GPU-Zeit × Bilder/s (mit „≈“ markiert) |

Die Ergebnisseite zeigt die Tabelle und den Verlauf je halbe Sekunde (Bilder/s, CPU-Last, GPU-Last);
„Teilen“ schickt die Zusammenfassung mit allen Messpunkten als Text (CSV mit `;`). Nicht jedes Handy
gibt alle Werte heraus, fehlende Werte stehen als „–“ da. Auf dem Desktop läuft der Test mit
`./build.sh bench`.

## Frühere 2D-Grafik

Bis Version 4.5 setzte das Spiel jedes Bild aus vorberechneten Bildern zusammen: Bodenkacheln, auf der
CPU vorgerenderte Autos aus 48 Blickwinkeln (mit Normalen-Karten für Live-Licht) und AGSL-Shader ab
Android 13. Version 5.0 hat diesen Weg entfernt. Geblieben sind die Maler für Boden, Requisiten, Bauten,
Tiere und Lackierung (`GroundPainter`, `PropPainter`, `StructurePainter`, `CritterPainter`, `CarBaker`):
Sie liefern heute Texturen, Formen und Farben für die 3D-Modelle, die Streckenübersicht und die
Bodenschicht der 3D-Welt.
