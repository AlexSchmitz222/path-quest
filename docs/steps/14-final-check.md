<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Paket 14: Abschlussprüfung

**Modell:** Opus, Effort xhigh, für alle Teile (vom Inhaber so entschieden). **Vorher nötig:** 13c. **Lies nur** diese Datei, `CLAUDE.md`,
`docs/STATUS.md`, `docs/api.md` und was ein Punkt nennt. Es ist viel, deshalb vier Sitzungen: Teil 1 bis 3, Teil 4 bis 6, Teil 7 und 8,
Teil 9.

## Ziel
Die App ist bereit für den ersten Release-Versuch. Jeder Punkt wird **angesehen**, nicht aus dem Code geschlossen. Was nicht geht
oder nicht geprüft wurde, kommt nach `docs/STATUS.md`. **Tests auf einem Handy gibt es nicht**, sie werden auch nicht vorgeschlagen; was nur
ein Handy zeigt, steht dort als ungeprüft. Kleine Fehler gleich beheben; was das Verhalten ändert, nennen statt raten.

## Handgriffe
`adb` heißt hier immer `tools/emu.sh adb`, `P` ist `io.github.alexschmitz222.pathquest`. Die Befehle zu
Speicher, „Keine Reaktion“, Kachel, PIN und TalkBack sind schon ausprobiert.
- **Testdaten sichern**, bevor ein Punkt sie verändert: `adb exec-out run-as P tar c files/data shared_prefs > build/appdata.tar`. Zurück:
  App beenden, Datei nach `/data/local/tmp` schieben, mit `run-as P` die alten Ordner löschen und auspacken.
- **Zwei Emulatoren:** `pq_test` (Android 14, ohne TalkBack) und `pq_test37` (Android 17, mit TalkBack):
  `RQ_AVD=pq_test37 tools/emu.sh start`. Immer nur einer, beide auf demselben Port.
- **Wegedaten in `pq_test37`:** Der Debug-Bau erreicht `tools/emu.sh roads` dort nicht (`ACCESS_LOCAL_NETWORK` fehlt). `index-DE-1.json`,
  `09162.roads.gz` und `09182.roads.gz` aus `~/.cache/path-quest/de/` mit `run-as` nach `files/roads/` kopieren.
- **Volles Ziel für den Export:** `adb shell sm set-virtual-disk true` gibt eine kleine Karte, die sich füllen lässt; danach `false`.
- **TalkBack und `ui`:** `tools/emu.sh ui` schaltet TalkBack kurz ab; dabei `shot` nehmen. `input tap` geht an TalkBack vorbei.
- **Dateiauswahl:** `tools/emu.sh ui` bricht dort oft ab; dann `shot` und Koordinaten.
- **Wegwerf-Bau:** Änderungen nur zum Ausprobieren, am besten in einer Kopie des Projekts unter `build/` (`rsync` ohne `build`, `.git`,
  `.gradle`); sonst danach zurücknehmen, `git diff` zeigt nichts mehr davon. Am Ende ist die richtige App wieder installiert. Mit
  `applicationIdSuffix` im Debug-Bau laufen mehrere nebeneinander, und das Warten fällt nur einmal an.
- **Positionen im Hintergrund:** Geht die App bei einer Aufnahme nach hinten, liefert der Emulator 90 bis 160 s lang nichts (Bündelung). Erst
  warten, bis `dumpsys location` für sie kein `maxUpdateDelay` mehr zeigt, dann die Fahrt abspielen, sonst fehlt ein Stück.
- **Kein Empfang:** `adb shell appops set com.android.shell android:mock_location allow`, dann `cmd location providers add-test-provider gps`
  und `set-test-provider-enabled gps true`: ein Empfänger, der nie eine Position hat. Danach `remove-test-provider gps`, `appops … default`.
- **Ohne Bewegungssensor** gibt es bei einer Aufnahme von Hand keine Pause. Für den Emulator im Wegwerf-Bau `canWake` und `awaitMotion` auf
  `BuildConfig.DEBUG` setzen.

## Teil 0: Großes Review der Pakete 12 bis 13c (erledigt am 28.12.2026)
Umgesetzt in `5a0f756`; was gilt, steht in `docs/STATUS.md`. Die Liste mit allen 66 Punkten: `git show 5a0f756:docs/steps/14-review.md`.
Was dort ungeprüft blieb, steckt in den Teilen unten.

## Teil 1: Breite Bildschirme (`MainScreen.kt`, `Theme.kt`) (erledigt am 28.12.2026)
- `ExpandedWidth = 840.dp`, `PageWidth = 720.dp`. Ab 840 dp Fensterbreite (`LocalWindowInfo.current.containerSize`)
  `NavigationRail` links statt `NavigationBar`, sonst unverändert.
- Alle Seiten außer der Karte bekommen höchstens `PageWidth`, zentriert, an **einer** Stelle in `MainScreen`; ebenso die Karten
  unten auf der Kartenseite und die Einführung.
- Ansehen: Handy quer, `adb shell wm size 1600x2560` mit `wm density 320` hoch und quer, geteilter Bildschirm. Danach
  `wm size reset`, `wm density reset`. Keine neue Abhängigkeit.

## Teil 2: Aufräumen (erledigt am 28.12.2026)
- `tools/build.sh lint` ohne unbenutzte Symbole, Texte und Farben. Unbenutztes löschen, nicht unterdrücken.
- Bleiben dürfen in der Design-Galerie: „Collect a sample“ (8) und „Crash“ (13b). Beide nur im Debug-Bau: im Release-Bau mit
  `grep` über die entpackte APK prüfen, dass ihre Texte fehlen (`tools/build.sh release` nur, wenn der Inhaber es erlaubt; sonst
  als ungeprüft nennen).
- Überall suchen und klären: `page_empty`, `TODO`, `Log.`. In Protokollen stehen keine Orte, Kreise, Längen oder Dateinamen.
- Manifest: nur die Rechte aus `docs/plan.md` 5.2, nichts exportiert außer Startsymbolen, Kachel und Widget; `allowBackup=false`.

## Teil 3: Jede Seite (erledigt am 28.12.2026)
Seiten: Karte (weit, mittel, nah), Aufnehmen (bereit, läuft, unterbrochen, Zusammenfassung), Strecken und eine Strecke, Regionen
und ein Kreis, Fortschritt, Gebiete, Plakettenheft, Rang, jede Einstellungsseite, Einführung, Absturzbericht, Widget. Eine Tabelle
im Bericht, je Seite abgehakt:

| Prüfung | So |
|---|---|
| Deutsch und Englisch | Sprache in der App wechseln; nichts abgeschnitten, keine gemischten Sprachen |
| 200 % Schrift | `adb shell settings put system font_scale 2.0`, danach `1.0`; alles erreichbar, Zahlen nie gekürzt |
| Hell, dunkel, dynamische Farben | Kontrast von Text und Zuständen; kein Zustand nur über Farbe |
| Beschriftungen | `tools/emu.sh ui`: Jedes antippbare Element (`*`) hat einen Text; Ziele ab 48 dp |
| Animationen aus | `settings put global animator_duration_scale 0`, danach `1`: alles bedienbar, keine Bewegung |
| Drehen, App im Hintergrund beenden (`am kill`) | Zustand bleibt, laufende Aufnahme geht weiter |

Dazu einzeln ansehen, das hat bisher niemand gesehen:
- **Karte:** Ziehen mit `adb shell input swipe`, eine Kreisgrenze mitten im Bild (09162 und 09184). Kreis mit über
  10 000 gesammelten Linien: Backup mit 15 000 erfundenen kurzen Linien in 09162 erzeugen und importieren (Format: `DataBundle`).
  Zeit, bis die Linien nach einem Sprung stehen, für München messen.
- **Strecken:** Karte einer Strecke mit Online-Karte. Liste mit 300 Strecken (ebenfalls als Backup): Zeit bis sie steht, auch nach
  einer Änderung.
- **Regionen:** „Alle laden“, „Aktualisieren“ (siehe Teil 4), „Jetzt löschen“ der wartenden Punkte.
- **Gebiete:** ohne Index (App beenden, `run-as P rm -r files/roads`): Kennungen statt Namen; Sortierung mit Umlaut am Anfang.
- **Einstellungen:** die Schalter für Online-Karte, Update-Suche und automatisches Laden; das (i) bei Schienen; Genauigkeit während
  einer Aufnahme ändern (gilt erst ab der nächsten); Widget und Rang als App-Symbol nach „App zurücksetzen“.
- **Einführung:** Drehen auf jeder Seite, „Nein“ bei Benachrichtigungen und bei „immer“, Import mitten in der Einführung, Konfetti bei
  „Los geht's“.
- **Teilen** bis in eine Ziel-App (in `pq_test` gibt es Gmail, Nachrichten und Fotos): Bild, Strecke als GPX, Absturzbericht. Nur bis zum
  Entwurf, nichts absenden, kein Konto anmelden.

## Teil 4: Alte Daten und Updates (erledigt am 28.12.2026)
- Der Test mit dem alten Datensatz (`core/src/test/resources/storage-v1`) ist grün und unverändert.
- Vor Beginn die Debug-APK des Stands vor diesem Paket beiseitelegen. Mit ihr sammeln, die neue darüber installieren: gleiche
  Zahlen, Plaketten, Einstellungen, Regionen.
- Export aus dem alten Stand in eine frische Installation: gleiche Zahlen.
- Neue Wegedaten: `tools/roads` einen Kreis mit geändertem Datum neu bauen lassen, „Aktualisieren“, Gesammeltes bleibt.
- **„Neu in dieser Version“:** Wegwerf-Bau mit höherer Version (`versionName`, `versionCode`) und einem Testabschnitt in beiden
  Changelogs über den jetzigen Stand installieren. Einmal normal, einmal während eine unterbrochene Aufnahme wartet: Dann kommt die Seite
  erst beim nächsten Mal.
- **Update über einen Stand vor 13c** (Debug-APK aus `071c699` in einem eigenen `git worktree` unter `build/` bauen): Die volle Einführung kommt,
  Zahlen und Einstellungen bleiben.

## Teil 5: Ein ganzer Tag, simuliert (erledigt am 28.12.2026, statt über einer Stunde nur kurz, siehe `docs/STATUS.md`)
`journeyGpx` (9) mit `tools/emu.sh gps`: Auto über eine Kreisgrenze mit fehlendem Kreis, Pause über 2 Minuten, Bahn mit Tunnel, zu
Fuß. Automatisch laden an: Nach der Aufnahme lädt die App den fehlenden Kreis. Prüfen: neue Wege plausibel, nichts doppelt gefragt,
Plaketten erst nach „Behalten“, Verwerfen lässt nichts zurück (`run-as … ls -R files cache`), `tools/emu.sh log` leer. Flugmodus: Alles außer
Laden, Online-Karte und Update-Suche geht.

Weil kein Handy zur Verfügung steht, im Emulator so nah wie möglich heran:
- Eine Aufnahme über eine Stunde bei dunklem Bildschirm und erzwungenem Ruhezustand (`adb shell dumpsys deviceidle force-idle`, danach
  `unforce`): Sie läuft weiter, und der Empfänger ist in der Pause aus (`adb shell dumpsys location`).
- Speicher mit drei Wegenetzen, München dabei: `adb shell dumpsys meminfo P` vorher, währenddessen und danach.

Automatisch aufnehmen (11c), auslösen mit `tools/emu.sh move`:
- Dieselbe Fahrt bei geschlossener App und nach einem Neustart; beim nächsten Öffnen Konfetti für die behaltene Aufnahme.
- Während einer Suche von Hand starten: Es gibt genau eine Aufnahme, und sie gilt als eine von Hand.
- Während einer automatischen Aufnahme ausschalten: Sie endet sofort und bleibt als „letzte Aufnahme“.
- Standort oder „immer“ in den Systemeinstellungen entziehen (bisher nur mit `pm revoke`): kein Dienst, die App sagt, was fehlt.
- Nur ungefährer Standort (`pm revoke P android.permission.ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` bleibt): Von Hand
  kommt `location_needed_title`, automatisch läuft kein Dienst, und der Schalter sagt, was fehlt.
- Danach ausschalten: kein Dienst, kein Recht mehr nötig, von Hand geht alles weiter.

## Teil 6: Lange Fristen, verkürzt (erledigt am 28.12.2026)
Ein Wegwerf-Bau, in dem Stunden Minuten sind; die Regeln selbst haben Tests in `core/`, hier geht es um Dienst, Wecker und
Benachrichtigung. Immer nur die Frist einer Zeile auf 1 bis 3 min kürzen, sonst kommt eine andere ihr zuvor. `REST_MILLIS` (2 min,
Titel „Pause“) bleibt; `PAUSE_MILLIS` deshalb nicht unter 3 min:

| Konstante | Sonst | Ansehen |
|---|---|---|
| `Recorder.END_MILLIS` | 2 h | Aufnahme von Hand endet, Benachrichtigung `recording_ended`, Zusammenfassung stimmt |
| `Recorder.NO_RECEPTION_MILLIS` | 30 min | ohne Position kommt die Pause, der Empfänger ist aus, `move` weckt sie |
| `Recorder.PAUSE_MILLIS` | 20 min | Pause mit richtigem Titel danach; eine automatische Aufnahme endet stattdessen |
| `AutoStart.SEARCH_MILLIS`, `FIRST_REST_MILLIS`, `LONGEST_REST_MILLIS` | 5, 2, 15 min | vergebliche Suche, Ruhe, nächste Suche |
| `AutoStart.HOLD_MILLIS` | 20 min | nach „Stopp“ Ruhe, danach startet wieder eine |
| `INTERRUPTED_MILLIS` (`PathQuestApp.kt`) | 24 h | eine alte unterbrochene Aufnahme wird beim Öffnen beendet |
| `UPDATE_MILLIS` (ebenda) | 24 h | zweite Update-Suche im selben Prozess, sichtbar an einer Log-Zeile nur in diesem Bau |

## Teil 7: Fehler und Grenzfälle (erledigt am 28.12.2026)
- **Voller Speicher:** freie MB mit `adb shell df -k /data`, dann `adb shell fallocate -l <frei minus 5>M /data/local/tmp/fill`; danach
  **immer** `rm /data/local/tmp/fill`. Ansehen: Import (`import_partial`; mit Platz noch einmal: nichts doppelt), Strecken behalten,
  Wegedaten laden, Einstellung ändern. Export: Ein halb geschriebenes Backup wird entfernt, mit `export_failed`. `/sdcard/Download` nimmt trotz
  vollem Speicher womöglich noch etwas an; lässt sich der Fehler so nicht auslösen, als ungeprüft nennen.
- **Keine Reaktion:** `adb shell "run-as P kill -STOP $(adb shell pidof P)"`, auf die App tippen, im Dialog „App schließen“. Beim nächsten
  Start steht der Bericht da.
- **Abstürze** (`adb shell am crash P`): während einer Aufnahme (danach geht sie weiter oder ist als unterbrochen da), und ein ungelesener
  Bericht, während eine Aufnahme läuft. Absturz gleich beim Start: Wegwerf-Bau mit `error("test")` in
  `AppActivity.onCreate`, danach den richtigen darüber: Der Bericht kommt.
- **Verlauf im Bericht:** Nach Aufnahme, Laden und Import stehen „recording block“, „recording finished“, „road data loading“, „road data
  loaded“ und „import“ darin, ohne Orte, Kreise oder Dateinamen.
- **Kachel und Sperrbildschirm:** `adb shell cmd statusbar add-tile P/.RecordingTile`, `expand-settings`, `click-tile`, `remove-tile`. Mit PIN
  (`adb shell locksettings set-pin 1234`, danach `locksettings clear --old 1234`): Bei gesperrtem Bildschirm startet die Kachel nichts ohne
  Entsperren; „Stopp“ in der Benachrichtigung geht, und sie nennt keine Orte.
- **Release-Bau,** vom Inhaber zum Prüfen erlaubt am 28.12.2026 (zusammen mit Teil 2, nichts veröffentlichen): Er startet, sammelt und zeigt
  einen lesbaren Absturzbericht. `tools/build.sh release` geht dafür nicht: `keystore.properties` und der Abschnitt 0.1.0 im CHANGELOG
  fehlen, und die APK ist nur für arm64. Deshalb in einer Kopie (siehe „Wegwerf-Bau“) `:app:assembleRelease` mit dem Debug-Schlüssel und
  `x86_64` in `abiFilters`. Wegedaten kommen dort nicht vom lokalen Server; ohne Netz als ungeprüft nennen oder in der Kopie umstellen.

## Teil 8: TalkBack und Android 17 (`pq_test37`) (erledigt am 28.12.2026)
**Einmal durch alle Seiten** aus Teil 3 mit den Hauptwegen: Einführung, Aufnahme von Hand und automatisch, Import und Export, Widget, Teilen.

**TalkBack** bedienen; was es spricht, steht als Text unten im Bild (`shot`; im AVD schon eingeschaltet, in den
Einstellungen von TalkBack heißt es `pref_tts_overlay`):
```
adb shell settings put secure enabled_accessibility_services \
  com.google.android.marvin.talkback/com.google.android.marvin.talkback.TalkBackService
adb shell settings put secure accessibility_enabled 1      # aus: delete secure enabled_accessibility_services, dann 0
```
`input swipe` bewegt den Fokus nicht, wohl aber die Konsole des Emulators. Dieses Skript außerhalb des Projekts ablegen, Aufruf mit
`next`, `back` oder `double` (Doppeltippen, löst das Element im Fokus aus):
```python
import pathlib, socket, sys, time
console = socket.create_connection(("127.0.0.1", 5580), 5)
def send(line, wait=0.012):
    console.sendall((line + "\n").encode()); time.sleep(wait)
time.sleep(0.2)
send("auth " + (pathlib.Path.home() / ".emulator_console_auth_token").read_text().strip(), 0.2)
if sys.argv[1] == "double":
    for _ in range(2):
        send("event mouse 540 1200 0 1", 0.04); send("event mouse 540 1200 0 0", 0.08)
else:
    a, b = (200, 800) if sys.argv[1] == "next" else (800, 200)
    for i in range(9): send(f"event mouse {a + (b - a) * i // 8} 1200 0 1")
    send(f"event mouse {b} 1200 0 0")
time.sleep(0.2)
```
Je Seite: Reihenfolge sinnvoll, jedes Element mit Name und Art, Zustand wird gesagt (an, aus, ausgewählt, offen), nichts doppelt, kein Bild
ohne Text, Überschriften als Überschrift. Besonders Karte und ihre Karten unten, Plakettenheft, Dialoge, laufende Aufnahme.

**Android 10** (älteste unterstützte Version), vom Inhaber erlaubt am 28.12.2026
(`RQ_AVD=pq_test29 tools/emu.sh start`; Abbild und AVD sind da, die App startet dort, mehr ist nicht angesehen): Rechte für den Standort,
Aufnahme, automatisches Aufnehmen, Widget, Farben ohne dynamische, Dateiauswahl, Absturzberichte (Android 10 merkt sich keine Abstürze). Sonst
in `docs/STATUS.md` als ungeprüft nennen.

## Teil 9: Texte des Projekts (erledigt am 28.12.2026)
- README: „in development“ durch eine kurze Einleitung ersetzen, Funktionen, „Planned“ streichen, Grenzen aktualisieren. **Es
  bleibt stehen**, dass Akkuverbrauch, Kartentempo auf einem Handy und eine echte Fahrt ungemessen sind.
- Screenshots nach `docs/screenshots/` (`01-map.png` …): Karte weit und nah, Aufnahme, Fortschritt, wachsende Karte; hell und dunkel,
  Englisch. Das Leuchten nicht, es ist eine versteckte Überraschung (Inhaber, 28.12.2026). **Nur simulierte Fahrten aus `journeyGpx` im
  Emulator, nie echte Wege des Inhabers.** Vorher die Uhrzeit und Symbole der Statusleiste über den Demo-Modus vereinheitlichen, Metadaten
  der Bilder entfernen.
- `CHANGELOG.md` und `CHANGELOG.de.md`: „Unreleased“ für Leser ordnen, die die App noch nicht kennen.
- `docs/api.md` gegen den Code prüfen: Jede genannte Signatur gibt es noch.

## Danach, nur mit dem Inhaber
Nichts davon von selbst tun; im Bericht als nächste Schritte nennen:
1. Review mit Opus, Effort xhigh: Dienst, Rechte, Datenschutz, Speicher. **Erledigt am 28.12.2026**, Ergebnis in `docs/STATUS.md`.
2. Name „Path Quest“ gründlich prüfen (Plan, Abschnitt 11). **Erledigt am 29.12.2026:** Deutsch jetzt
   „Wegeatlas“, Englisch bleibt „Path Quest“. Ein Blick in die Markenregister ist freiwillig.
3. Repo `path-quest-roads` mit Index und allen Kreisen veröffentlichen: ohne es lädt der Release-Bau keine Wegedaten.
   **Erledigt am 29.12.2026:** Release `DE-2026-12-27`, Ergebnis in `docs/STATUS.md`.
4. Repo `path-quest`, Version 0.1.0, Tag, Release. **Erledigt am 29.12.2026.**
5. Was erst danach geht: Wegedaten vom echten Server samt Weiterleitung, Update-Suche beim Start und die Karte dazu, „Auf GitHub
   ansehen“, der Quellcode-Link, „Problem melden“ und ein Absturzbericht mit gefülltem Formular auf GitHub.
   **Erledigt am 29.12.2026** bis auf das Formular nach der Anmeldung, Ergebnis in `docs/STATUS.md`.

## Fertig wenn
Alle Teile abgehakt oder in `docs/STATUS.md` als ungeprüft genannt, `tools/build.sh test` und `lint` grün, `docs/STATUS.md` aktuell. Nicht committen.
