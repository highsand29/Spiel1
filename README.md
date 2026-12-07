# Neon Hop

Ein minimalistischer Endless Runner für Android im Neon- bzw. Synthwave-Stil. Er ist mit Kotlin und Jetpack Compose gebaut, alle Grafiken werden im Code gezeichnet.

![Screenshot](docs/screenshot.png)

**Steuerung:** Tippen = Springen, Halten = höher springen, nochmal tippen in der Luft = Doppelsprung.
Sammle Münzen (je +25 Punkte). Der Rekord wird lokal gespeichert.

| Farbe | Hindernis | Was tun? |
|---|---|---|
| Magenta | Block | drüberspringen |
| Orange | Turm | nur mit Doppelsprung |
| Cyan | Balken / Pfeiler von oben (mit Zacken) | drunter durch, nicht hineinspringen |
| Blau (heller Deckel) | Pfeiler von unten | draufspringen und darauf laufen, nur seitlich tödlich |
| Lila (mit ‹ ›) | Wand | kehrt die Laufrichtung um, kostet kein Leben |

| Gelb (⇅) | Schwerkraft-Portal | danach läuft man kopfüber an der Decke, das nächste Portal dreht zurück |
| Schwarzes Loch im Boden | Abgrund | drüberspringen (wer hineinfällt, verliert ein Leben) |
| Violett-goldene Münze „10“ | 10er-Münze | zählt 10 Münzen; hängt hoch – nur mit perfektem Doppelsprung erreichbar |
| Felsplatte oben am Rand mit goldener Lichtsäule | Versteckte Höhle | erscheint nur beim **Fliegen**: durch den Eingang nach oben fliegen – die Kamera fährt hoch in eine Kristallhöhle voller **10er-Münzen**; am Ausgang geht es wieder hinunter und die Kamera fährt zurück. Die Höhle ist nie tödlich. |
| Rot (Kugel) | Geschoss des Endbosses | ausweichen |
| Grün (Kugel) | Energiekugel des Endbosses | anspringen, dann fliegt sie zurück und trifft den Boss |

Nach einer lila Wand läuft man nach links und die Hindernisse kommen von links. Level und Punkte zählen normal weiter.
Nach einem Zusammenstoß geht es wieder in normaler Lage los.

### Goodies

Alle **20 Münzen** gibt es ein zufälliges Goodie. Es erscheint als runde Taste **unten links** und wird ausgelöst,
wann du willst. Jedes Goodie wirkt **10 Sekunden** und blinkt in den letzten 2 Sekunden.

| Goodie | Symbol | Wirkung |
|---|---|---|
| Fliegen | Flügel | Finger auf dem Display halten: der Spieler fliegt auf die Höhe des Fingers. Ohne Finger sinkt er langsam. |
| Unverwundbar | Schild | Zusammenstöße schaden nicht, die Hindernisse zerplatzen. |
| Münzmagnet | Magnet | Münzen in der Nähe fliegen zum Spieler. |

Ein noch nicht ausgelöstes Goodie bleibt bei einem Zusammenstoß erhalten und wird mitgespeichert.

### Welten

| Welt | Aussehen | Endgegner |
|---|---|---|
| 1 Neon-Stadt | Synthwave-Sonne, Gitterboden | der Wächter |
| 2 Urwald | Palmen, Lianen, Glühwürmchen | die Würgeblume |
| 3 Antarktis | Polarlicht, Eisberge, Schneefall | der Frostkristall |
| 4 Mond | Erde am Himmel, Krater | das Mutterschiff (UFO) |
| 5 Candyland | Zuckerwatte, Lutscher, Zuckerstangen-Boden | der Zuckerkönig (Cupcake) |
| 6 Klotzland | alles aus Würfeln: Stufenhügel, eckige Sonne, Gras- und Erdblöcke | der Klotz-Golem |
| 7 Sturm-Insel | Abendhimmel, violette Sturmwand mit Blitzen, Kisten am Fallschirm | das Sturmauge |
| 8 Kronen-Arena | Burgtürme mit Fahnen, Zuschauertribüne, Steinboden | der Turmriese |
| 9 Blocksturz | Spielfeld-Gitter, bunte Blockformen stapeln sich, eine fällt | der Block-Turm |
| 10 Palmenstadt | Sonnenuntergang, Hochhäuser, Neonschilder, Palmen, Straße mit Lichtspuren | der Kampfhubschrauber |
| 11 Kartrennbahn | Tribüne, Zielflaggen-Banner, Reifenstapel, Asphalt mit Randstein | das Turbo-Kart |
| 12 Ententeich | Teich mit Schilf, Seerosen und Gummienten, Holzsteg | die Riesen-Gummiente |
| 13 Dorfsportplatz | Flutlichtmasten, Vereinsheim, Werbebanden, Rasen mit Linien | der Flutlicht-Roboter |
| 14 Meisterstadion | Stadion mit roten Lichtbändern, Fanblöcke mit rot-weißen Fahnen, Feuerwerk | der Meister-Pokal |
| 15 Brainrot-Chaos | wechselnde Farben, Glupschaugen-Wolken, tanzende Pylonen, Glitch | der Brainrot-König |
| 16 Lavaland | Vulkane mit Lavaströmen, aufsteigende Glut, Lavasee | der Magma-Golem |
| 17 Drachental | Nebelberge, Pagoden, rote Laternen, Kirschblüten | der Glücksdrache |
| 18 Klo-Palast | Fliesenwand, Spiegel, Klopapierrollen, Seifenblasen, Schachbrettboden | der Klopapier-Riese |
| 19 Traumland | Mondsichel, weiche Wolken, Schäfchen springen über den Zaun, Zzz | der Wecker |
| 20 Weihnachtsdorf | verschneite Häuser, Tannen mit Lichterketten, Geschenke, Schneefall | der Riesen-Schneemann |

Die Welten 6–15 sind eigene Designs im Stil bekannter Spiele, Vereine und Internet-Trends. Sie verwenden
bewusst keine Namen, Figuren, Logos oder Grafiken anderer – das wäre eine Markenverletzung und würde im
Play Store abgelehnt. (Name/Logo eines Vereins nur mit dessen Erlaubnis.)

Jede Welt hat Level 1–10 und danach ihren Endgegner. **Alle Welten sind gleich schwer**: gleiche Hindernisse,
gleiche Effekte, gleiche Boss-Angriffe, nur das Aussehen ist anders. Die Signalfarben (orange, blau, cyan, lila,
gelb, türkis, rote/grüne Kugeln) sind überall gleich. Nach einem Sieg geht es in der nächsten Welt weiter.
Münzen, Leben, Punkte und Goodie werden mitgenommen. Nach Welt 20 ist das Spiel gewonnen.

Auf dem Startbildschirm startet ein Tipp **kein** Spiel: Man wählt eine Welt aus dem Raster (4 Reihen à 5)
oder setzt ein gespeichertes Spiel über „Weiterspielen“ fort. Erreichte Welten lassen sich direkt starten. **In der Debug-APK sind alle Welten freigeschaltet**
(zum Ausprobieren), in der Store-Version nur die bereits erreichten.

### Pause, Highscores und Spielende

- **Pause:** Taste oben rechts (neben den Punkten), die Zurück-Taste oder das Wechseln in eine andere App.
  Der Pausebildschirm zeigt Punkte, Münzen im Spiel, Leben, Welt/Level und das Münzkonto. Dazu gibt es die Knöpfe
  **Weiter**, **Shop** (einkaufen während der Pause) und **Spiel abbrechen** (mit Rückfrage), daneben die Highscore-Tabelle.
- **Highscores:** die 10 besten Spiele mit Punkten, erreichter Welt/Level und Datum. Auch abgebrochene Spiele zählen.
  Auf der Startseite öffnet der Knopf **REKORDE** die Tabelle.
- **Nach einem Spiel** (Game Over oder Gewonnen) erscheint erst das Ergebnis, ein Tipp führt dann zurück zum
  Startbildschirm.

### Shop und Münzkonto

Jede eingesammelte Münze landet zusätzlich auf dem **Münzkonto**. Der Kontostand steht auf der Startseite neben dem
Shop-Symbol (oben links) und im Shop. Im Spiel zählen die Münzen weiter für Leben und Goodies, das Konto wird nur
durch Einkäufe weniger.

Der Shop hat drei Abteilungen. Die Artikel stehen in einem Raster, das man nach oben und unten scrollt:

| Abteilung | Artikel | Gilt |
|---|---|---|
| **Skins** (21) | Neon-Würfel (gratis), Grüne Tasse, Erdwürfel, Kürbis, Roboter, Diamant, Fußball, Basketball, Pizzastück, Donut, Katze, Panda, Alien, Gespenst, Ninja, Astronaut, Melone, Erdbeere, Spielwürfel, Frosch, Pinguin | einmal kaufen, jederzeit wählbar |
| **Schweife** (21) | Neon-Schatten (gratis), Blau, Sterne, Feuer, Herzen, Alle Farben, Goldstaub, Seifenblasen, Blitz, Schnee, Herbstlaub, Musiknoten, Pixel, Rauch, Konfetti, Laser, Lila Flamme, Eiskristalle, Punkte, Funken, Rot-Weiß | einmal kaufen, jederzeit wählbar |
| **Extras** (8) | Schnelligkeit, Mini, +2 Leben, Start-Goodie, Doppelte Münzen, **Dreifachsprung**, **Startschild** (8 s unverwundbar beim Start und nach jedem Neustart), **Glücksklee** (10er-Münzen 3× so oft) | die nächsten **4 Spiele**, nochmal kaufen verlängert |

Ein „Spiel“ beginnt bei einem neuen Start (nicht beim Weiterspielen am Speicherpunkt oder in der nächsten Welt).
Aktive Extras werden im Spiel oben links als kleine Symbole angezeigt. Der Schweif folgt der echten Flugbahn
der Figur. Die Fairness-Prüfung läuft auch mit „Schnelligkeit“ und „Mini“.

### Endboss

Nach Level 10 jeder Welt erscheint ihr Endgegner. Er schießt **genau einmal pro Sekunde**. Jeder dritte Schuss
(ab Welt 11 jeder vierte) ist eine **grüne Kugel**: anspringen, dann fliegt sie zurück und trifft den Boss.
Ab Welt 3 ist die grüne Kugel **bewacht** (tiefe rote Kugel darunter), sobald der Boss nur noch die Hälfte seiner
Lebenspunkte hat, ab Welt 11 immer. Wer getroffen wird, beginnt den Kampf von vorn.

| Schuss | ab Welt | Was tun? |
|---|---|---|
| rote Kugel tief | 1 | drüberspringen |
| rote Kugel hoch | 1 | unten bleiben |
| schnelle Kugel (orange, Feuerschweif) | 1 | früher springen |
| hüpfende Kugel | 2 | springen, wenn sie unten ist |
| Tor (tief + hoch übereinander) | 3 | mit einem **kurzen Hüpfer** durch die Lücke |
| bewachte grüne Kugel | 3 | genau im richtigen Moment springen |
| Wellen-Kugel | 4 | Timing an der Welle ausrichten |
| Doppelschuss (zwei tiefe Kugeln) | 5 | weit springen |
| schnelle hohe Kugel | 7 | rechtzeitig unten bleiben |

**Die Bosse sind sehr schwer und werden mit jeder Welt noch schwerer:** 8 → 15 Lebenspunkte, deutlich schnellere
Schüsse und mehr Schussarten. Je angeschlagener ein Boss ist, desto schneller schießt er und desto öfter kommen die
schwierigen Angriffe. Die Fairness-Prüfung testet jede Folge zweier Schüsse in jeder Welt.

Optik: Bosse atmen, wackeln bei Treffern, bekommen pro Treffer einen Riss und rauchen, wenn sie fast besiegt sind.
Vor dem Schuss zieht sich ein Lade-Ring zusammen, dann folgt ein Mündungsblitz. Der Sieg endet mit einer Explosion
mit Druckwellen. Name und Lebensbalken stehen oben in der Mitte.

### Sound

Musik und Soundeffekte werden komplett im Code erzeugt (`Synth.kt`), es gibt also keine Audiodateien und keine Lizenzfragen.
Es gibt einen Synthwave-Titel fürs Spiel und einen schnelleren Titel für den Bosskampf.
Über das Lautsprecher-Symbol (oben rechts in Menü und Pause) lässt sich der Ton ausschalten.
`./gradlew testDebugUnitTest` legt alle Klänge zum Probehören unter `app/build/audio-preview/` ab.

### Leben, Münzen und Speicherpunkte

- Du startest mit **5 Leben**. Alle **10 Münzen** gibt es ein Extraleben (höchstens 9).
- Zweimal pro Level läufst du durch ein **grünes Tor**, einen Speicherpunkt.
- Bei einem Zusammenstoß verlierst du ein Leben und startest am letzten Speicherpunkt neu.
  **Münzen und Punkte bleiben erhalten.**
- Erst wenn alle Leben weg sind, ist das Spiel vorbei (Game Over).
- Wenn du die App schließt, wird der Spielstand gesichert. Beim nächsten Start geht es am letzten Speicherpunkt weiter.
  Über „Neues Spiel“ fängst du von vorne an.
- Während des Spiels gibt es keine Texte mitten im Bild, nur kleine Anzeigen am Rand (Leben, Münzen, Level, Punkte).

### Level

Alle ca. 220 Punkte steigt das Level (maximal 10). Mit jedem Level wird es schneller, die Abstände werden kürzer und neue Hindernisse kommen dazu:

| Level | Neu |
|---|---|
| 1 | einzelne Blöcke mit Münzbögen, Doppelblöcke, Pfeiler von oben |
| 2 | schwebende Balken, blaue Pfeiler zum Draufspringen, lila Wand (Richtungswechsel) |
| 3 | orange Türme (Doppelsprung), gelbes Schwerkraft-Portal |
| 4 | Treppe aus drei Blöcken |
| 5 | Balken mit Block dahinter, Block unter hängendem Pfeiler |
| 6 | blaue Treppe, breite hohe Blöcke |
| 7 | Block mit hängendem Pfeiler dahinter, blauer Pfeiler mit hängendem darüber |
| 8 | Block gefolgt von einem Turm |
| nach 10 | Endboss |

Richtungswechsel (links/rechts und Schwerkraft oben/unten) kommen ab Level 2 regelmäßig, beide Arten etwa
gleich oft und selten dieselbe Art zweimal hintereinander. Die Hindernisse stehen eng beieinander.
Es gibt über 30 Hindernis-Muster; ein Muster kommt erst wieder, wenn mindestens zwei andere dazwischen waren.

**Im Takt:** Jedes Hindernis kommt genau auf einem Achtel-Schlag der Musik (112 BPM) beim Spieler an, die Sprünge
fallen so in den Takt. Die Spiel-Uhr folgt der echten Abspielposition der Musik, die bei jedem Rundenstart von vorn
beginnt. Sprungtöne werden auf den gerade gespielten Akkord gestimmt (Doppelsprung eine Quinte höher).

`FairnessTest` prüft mit einer vollständigen Suche über alle Eingaben, dass jedes Muster und jede Zweier-Kombination
auch bei Höchsttempo und kleinstem Abstand schaffbar ist. Das gilt auch für alle Angriffsfolgen der Endbosse in allen Welten.

## Projektaufbau

| Datei | Inhalt |
|---|---|
| `app/src/main/java/de/spiel1/neonhop/GameWorld.kt` | Komplette Spiellogik (Physik, Hindernisse, Punkte), ohne Android-Abhängigkeiten |
| `app/src/main/java/de/spiel1/neonhop/GameScreen.kt` | Darstellung (Compose Canvas), Eingabe, Spielschleife, Rekord |
| `app/src/main/java/de/spiel1/neonhop/MainActivity.kt` | Einstiegspunkt, Vollbild |
| `app/src/test/.../GameWorldTest.kt` | Unit-Tests der Spiellogik |
| `app/src/test/.../ScreenshotTest.kt` | Rendert Spielszenen als Bilder (Paparazzi) |

## Tests

- `./gradlew testDebugUnitTest` – Spiellogik, Fairness-Suche, Shop/Highscores, Screenshots (Paparazzi)
  und Klick-Tests mit echtem Android-Code (Robolectric, `app/src/test/.../device/`).
- Robolectric wird über den Google-Spiegel von Maven Central geladen (siehe `settings.gradle.kts`),
  weil repo1.maven.org dessen große Dateien pro IP drosselt.

## Bauen

Voraussetzungen: JDK 17 oder neuer und das Android SDK (am einfachsten über Android Studio).

```bash
./gradlew testDebugUnitTest      # Tests
./gradlew assembleDebug          # APK zum direkten Installieren: app/build/outputs/apk/debug/app-debug.apk
./gradlew recordPaparazziDebug   # Screenshots neu rendern -> app/src/test/snapshots/images
./gradlew bundleRelease          # App Bundle (.aab) für den Play Store
```

Zum Ausprobieren auf dem Handy: die Debug-APK aufs Gerät kopieren und installieren
(„Installation aus unbekannten Quellen“ erlauben) oder `adb install app-debug.apk` verwenden.

Jeder Push baut automatisch über GitHub Actions. Die APK liegt dann unter *Actions → Build → Artifacts*.

## Veröffentlichung im Google Play Store

### 1. Upload-Schlüssel erstellen (einmalig, gut aufbewahren!)

```bash
keytool -genkeypair -v -keystore upload-keystore.jks -keyalg RSA -keysize 2048 \
        -validity 10000 -alias upload
```

Lege dann im Projektordner eine Datei `keystore.properties` an. Sie wird nicht committet.

```properties
storeFile=upload-keystore.jks
storePassword=DEIN_PASSWORT
keyAlias=upload
keyPassword=DEIN_PASSWORT
```

Danach erzeugt `./gradlew bundleRelease` ein signiertes `app/build/outputs/bundle/release/app-release.aab`.

**Alternativ über GitHub Actions:** Lege unter *Settings → Secrets and variables → Actions* diese Secrets an:
`KEYSTORE_BASE64` (Ausgabe von `base64 -w0 upload-keystore.jks`), `KEYSTORE_PASSWORD`, `KEY_ALIAS` und `KEY_PASSWORD`.
Dann baut jeder Push zusätzlich das signierte `.aab` als Artifact.

### 2. Vor dem ersten Upload prüfen

- **`applicationId`** in `app/build.gradle.kts` (derzeit `de.spiel1.neonhop`): Sie muss weltweit eindeutig sein und lässt sich nach dem ersten Upload **nie mehr ändern**. Nimm am besten eine Domain, die dir gehört, oder deinen Namen, z. B. `de.deinname.neonhop`.
- Bei jedem Update `versionCode` um 1 erhöhen und `versionName` anpassen.

### 3. Play Console

1. Entwicklerkonto auf <https://play.google.com/console> anlegen (einmalig 25 USD, Identitätsprüfung nötig).
2. *App erstellen* → Name „Neon Hop“, Typ *Spiel*, *Kostenlos*.
3. Pflichtangaben unter *App-Inhalte*:
   - **Datenschutzerklärung (URL):** Das Spiel sammelt keine Daten. Eine URL ist trotzdem Pflicht, eine kurze Seite (z. B. über GitHub Pages) genügt.
   - **Datensicherheit:** „Es werden keine Nutzerdaten erhoben oder geteilt.“
   - Altersfreigabe (IARC-Fragebogen), Zielgruppe, Werbung: „enthält keine Werbung“.
4. *Store-Eintrag*: Kurz- und Langbeschreibung, App-Icon 512×512 px, Feature-Grafik 1024×500 px und mindestens 2 Screenshots.
5. *Testen → Geschlossener Test*: das `.aab` hochladen. **Wichtig für neue private Entwicklerkonten:** Google verlangt vor der Produktion einen geschlossenen Test mit mindestens 12 Testern über 14 Tage.
6. Danach *Produktion* → Release erstellen → zur Prüfung einreichen.

Play App Signing ist Standard: Google verwaltet den endgültigen App-Schlüssel, du signierst nur mit deinem Upload-Schlüssel.

## Grafik-Details

Kamera folgt hohen Sprüngen leicht nach oben, der Hintergrund bewegt sich mit Parallaxe, Staubwölkchen beim Laufen,
matte Spiegelung der Figur im Boden, Randlicht an Hindernissen, Lichtstrahlen in der Farbe der jeweiligen Welt und
Geschwindigkeitsstreifen bei hohem Tempo.

## Laufende Wesen

Ab Level 2 laufen Wesen passend zur Welt über die Strecke – manche rennen einem entgegen, andere laufen langsam in
Laufrichtung mit. **Nicht berühren**, sondern drüberspringen! Sie kommen genau im Takt an, wie stehende Hindernisse.

| Welt | Wesen | Welt | Wesen |
|---|---|---|---|
| Neon | Drohne | Palmenstadt | Sportwagen |
| Urwald | Wildschwein | Kartrennbahn | Gokart |
| Antarktis | Pinguin | Ententeich | Ente |
| Mond | Krabbel-Alien | Dorfsportplatz | Hund |
| Candyland | Gummibärchen | Meisterstadion | Fußball mit Feuerschweif |
| Klotzland | Stein-Golem | Brainrot-Chaos | Augapfel auf Turnschuhen |
| Sturm-Insel | Krabbe | Lavaland | Magma-Käfer |
| Kronen-Arena | Widder | Drachental | Löwentanz-Kopf |
| Blocksturz | laufender Winkelblock | Klo-Palast | Klopapierrolle |
| Traumland | Schaf | Weihnachtsdorf | **Rentier** mit roter Nase |

## Viele Hindernisse, einfache zuerst

41 verschiedene Hindernis-Muster. Am Anfang einer Welt kommen vor allem die einfachen, gegen Level 10 vor allem die
schweren (Gewichtung nach Schwierigkeit). Die Abstände sind im Schnitt kürzer – es gibt also viel mehr Hindernisse,
der kleinste Abstand (den die Fairness-Prüfung testet) bleibt aber gleich.

## Skins mit Fähigkeiten

Je teurer ein Skin, desto **höher springt** und desto **schneller läuft** er – bis zu +17 % Sprunghöhe und +6 % Tempo
beim teuersten Skin. Die Werte stehen im Shop auf jeder Karte. Auch mit dem teuersten Skin plus Turbo ist jedes
Hindernis-Paar schaffbar.

## iPhone-Version

Das Spiel läuft auch auf dem iPhone – **mit genau demselben Code**: Spiellogik, Grafik, Menüs, Shop, Bosse, Musik
und Sounds liegen im gemeinsamen Modul `shared` (Kotlin + Compose Multiplatform). Neue Funktionen kommen damit
automatisch auf beide Plattformen.

| Teil | Wo |
|---|---|
| Gemeinsames Spiel (Android + iPhone) | `shared/src/commonMain` |
| Android-Eigenheiten (Speichern, Sound, Zurück-Taste) | `shared/src/androidMain` |
| iPhone-Eigenheiten (NSUserDefaults, AVAudioPlayer, Einstieg) | `shared/src/iosMain` |
| Android-App (Activity, Icon, Play Store) | `app` |
| iPhone-App (dünne SwiftUI-Hülle, Icon, Info.plist) | `iosApp` |

**Bauen ohne eigenen Mac:** Bei jedem Push baut GitHub Actions (`.github/workflows/ios.yml`) die iPhone-App auf einem
Mac in der Cloud, startet sie im iPhone-Simulator und lädt einen Screenshot und die Simulator-App als Artefakt
`neonhop-ios` hoch.

**Mit eigenem Mac:** Xcode installieren, dann

```bash
brew install xcodegen
cd iosApp && xcodegen generate && open NeonHop.xcodeproj
```

und in Xcode auf ▶ drücken (Simulator oder angeschlossenes iPhone; für ein echtes iPhone in Xcode unter
*Signing & Capabilities* das eigene Apple-Konto wählen).

**App Store:** braucht ein Apple-Entwicklerkonto (99 $/Jahr). Sobald es da ist, kommen Signierung und
TestFlight-/App-Store-Upload in den Workflow dazu.

## Web-Version (iPhone über Safari)

Aus demselben gemeinsamen Code (`shared`) entsteht auch eine Browser-Version (Kotlin/Wasm mit Compose).
So lässt sich Neon Hop ohne Apple-Entwicklerkonto auf dem iPhone spielen:

```
./gradlew :shared:wasmJsBrowserDistribution
# Ergebnis: shared/build/dist/wasmJs/productionExecutable/ (index.html, neonhop.js, *.wasm)
```

Den Ordner auf einen beliebigen Webserver legen (zum Testen: `python3 -m http.server` im Ordner).
Auf dem iPhone die Seite in Safari öffnen → Teilen → „Zum Home-Bildschirm“: dann startet das Spiel
im Vollbild wie eine App. Spielstände liegen im `localStorage` des Browsers, die Klänge erzeugt
derselbe Synthesizer wie in den Apps und spielt sie über Web-Audio ab (`index.html`).
Mit `?alle` an der Adresse sind wie in der Debug-App alle Welten offen.
