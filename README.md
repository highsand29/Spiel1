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

Nach einer lila Wand läuft man nach links und die Hindernisse kommen von links. Level und Punkte zählen normal weiter.
Nach einem Zusammenstoß geht es wieder in normaler Richtung los.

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
| 1 | einzelne Blöcke |
| 2 | Doppelblöcke |
| 3 | schwebende Balken (unten durchlaufen) |
| 4 | orange Türme (Doppelsprung) |
| 5 | Treppe aus drei Blöcken |
| 6 | Balken mit Block direkt dahinter |
| 7 | breite, hohe Blöcke (weiter Sprung) |
| 9 | Block gefolgt von einem Turm |

Zusätzlich gibt es die neuen Pfeiler:

| Level | Neu |
|---|---|
| 2 | Pfeiler von oben |
| 3 | blauer Pfeiler zum Draufspringen |
| 4 | lila Wand (Richtungswechsel, selten) |
| 5 | Block unter einem hängenden Pfeiler: durchs „Fenster“ hüpfen |
| 6 | blaue Treppe: niedriger, dann hoher Pfeiler |
| 8 | Block mit hängendem Pfeiler dahinter · blauer Pfeiler mit hängendem darüber |

`FairnessTest` prüft mit einer vollständigen Suche über alle Eingaben, dass jedes Muster und jede Zweier-Kombination
auch bei Höchsttempo und kleinstem Abstand schaffbar ist.

## Projektaufbau

| Datei | Inhalt |
|---|---|
| `app/src/main/java/de/spiel1/neonhop/GameWorld.kt` | Komplette Spiellogik (Physik, Hindernisse, Punkte), ohne Android-Abhängigkeiten |
| `app/src/main/java/de/spiel1/neonhop/GameScreen.kt` | Darstellung (Compose Canvas), Eingabe, Spielschleife, Rekord |
| `app/src/main/java/de/spiel1/neonhop/MainActivity.kt` | Einstiegspunkt, Vollbild |
| `app/src/test/.../GameWorldTest.kt` | Unit-Tests der Spiellogik |
| `app/src/test/.../ScreenshotTest.kt` | Rendert Spielszenen als Bilder (Paparazzi) |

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
