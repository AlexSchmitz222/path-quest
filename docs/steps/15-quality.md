<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Paket 15: Qualität nach dem Vergleich mit Plate Quest

Geschrieben am 29.12.2026 nach einem gemessenen Vergleich (Stand `fe6f664`) für die Claude-Sitzungen in diesem Repo. Abgenommen wird in einer
eigenen Kontroll-Sitzung, die mit eigenen Werkzeugen nachmisst.

## So wird gearbeitet

- Ein Teilpaket je Sitzung, in der Reihenfolge der Tabelle. Start: „Arbeite Paket 15a aus `docs/steps/15-quality.md` ab“.
- **Lies nur** `CLAUDE.md`, `docs/api.md`, diesen Abschnitt, „Entscheidungen“, den Abschnitt deines Teilpakets und die Dateien, die er nennt.
- Wartet ein Teilpaket auf eine Entscheidung, beginnt es erst, wenn der Inhaber die Spalte „Entschieden“ gefüllt hat.
- Zuerst den Befund nachstellen. Gelingt das nicht: melden und aufhören.
- Am Ende: `tools/build.sh test` und `lint` grün, beide Sprachen, `CHANGELOG.md` und `CHANGELOG.de.md` (Unreleased), `docs/api.md`, `docs/STATUS.md`. Dann hier
  den Stand auf `bereit` setzen und unter „Bericht“ eintragen: was gelaufen ist, mit Zahlen, und was **nicht** geprüft wurde. `abgenommen`
  setzt nur die Kontroll-Sitzung.
- Nicht committen, taggen, pushen oder veröffentlichen, solange der Inhaber es nicht verlangt. `../plate-quest` nur lesen.

| Teil | Inhalt | Modell, Effort | Wartet auf | Wann | Stand |
|---|---|---|---|---|---|
| 15g | Umzug auf ein neues Gerät (als Erstes) | Opus, high | – (E3 entschieden) | vor 0.1.0 | abgenommen |
| 15a | Bedienung angleichen, Release-Skript | Sonnet, medium | – | vor 0.1.0 | abgenommen |
| 15b | Karte: Ortssuche, Zoomknöpfe, Erklärung | Opus, high | – (E1 entschieden) | vor 0.1.0 | abgenommen |
| 15c | GPX aus anderen Apps öffnen | Sonnet, high | – | vor 0.1.0 | abgenommen |
| 15d | Zu Fuß bei schlechtem Empfang | Opus, xhigh | – | vor 0.1.0 | abgenommen |
| 15e | Wegedaten aktuell halten | Sonnet, medium | Repo mit den Wegedaten | vor 0.1.0 | abgenommen |
| 15f | Verbreitung | Opus, xhigh | – (E2 entschieden: nur Teil 1) | vor 0.1.0 | abgenommen |

Stand: `offen`, `in Arbeit`, `bereit`, `abgenommen`, `zurück` (Grund unter „Bericht“). **Inhaber, 29.12.2026:** Das ganze Paket 15 wird vor 0.1.0
abgeschlossen. Die Wegedaten sind veröffentlicht (`DE-2026-12-27`), 15e kann also beginnen.

## Entscheidungen (Inhaber)

| | Frage | Empfehlung | Entschieden |
|---|---|---|---|
| E1 | Was findet die Suche auf der Karte? | Kreise und Gemeinden aus dem Index: ganz Deutschland, ohne Netz, nichts verlässt das Gerät. Keine Straßennamen: Die gibt es nur für geladene Kreise. | Wie empfohlen (29.12.2026) |
| E2 | Nur GitHub oder auch Google Play? | Erst nur GitHub, aber die App bei Google anmelden (15f, Teil 1). | Wie empfohlen (29.12.2026): nur Teil 1, Teil 2 ruht |
| E3 | Zieht die Sammlung mit auf ein neues Gerät? | Ja, mit der direkten Übertragung von Android, ohne Cloud. | Ja (Inhaber, 29.12.2026) |

## 15g: Umzug auf ein neues Gerät

**Lies** `data_extraction_rules.xml`, `AndroidManifest.xml`, `core/DataStore.kt` (Aufbau des Ordners), `core/RoadBook.kt` (`needed`), `RegionsPage.kt`, `RoadLoader.kt`,
`GpxImport.kt` (`MissingRoads`), `BackupPage.kt`, `PathQuestApp.kt`, `docs/plan.md` nur Zeilen 60 bis 90, `docs/STATUS.md` nur „Review vor dem Release“.

Bisher galt: Android überträgt nichts, auch nicht auf ein neues Gerät. Das hat der Inhaber am 29.12.2026 geändert (E3). Eine Cloud gibt es weiterhin nicht.

1. **Regeln:** `cloud-backup` schließt weiter alle neun Bereiche aus. `device-transfer` nimmt **nur** den Ordner `data` (Bereich `file`) und `settings.xml` (Bereich `sharedpref`)
   mit: gesammelte Wege, Summen, wartende Punkte und, falls gespeichert, Strecken; dasselbe wie ein Backup. Nicht mit gehen Wegedaten (`roads`), Absturzberichte und
   der Zwischenspeicher.
2. `android:allowBackup="true"`: Mit `false` ging die Übertragung auf dem Emulator mit Android 14 zwar, Google verspricht das aber nicht für jedes Gerät. **In derselben Änderung**
   `android:fullBackupContent` für Android 10 und 11, gleiche Dateien, mit `requireFlags="deviceToDeviceTransfer"`. Ohne das ginge dort alles in die Cloud.
3. **Wegedaten nachladen.** Nachgestellt: Nach dem Umzug sind 1.487 km in 20 Kreisen da, aber keine Wegedaten. Die Karte zeigt nur schraffierte Kreise, und „Regionen“ bietet
   nichts an, denn `needed()` kennt nur wartende Punkte; man müsste 20 Kreise einzeln suchen. Dasselbe passiert heute nach dem Einspielen eines Backups. Neu: Kreise mit
   gesammelten Wegen, deren Wegedaten fehlen, stehen auf „Regionen“ in einer eigenen Gruppe mit Anzahl, Größe und „Alle laden“; die Karte weist einmal
   darauf hin. Ist „automatisch laden“ an, geschieht es von selbst, aber nur bei zugestimmtem Server. Wer einen Kreis selbst gelöscht hat, wird nicht erneut gefragt.
4. **Neues Gerät, alte Einstellungen:** Automatisch aufnehmen, Standort, Kachel und „Rang als App-Symbol“ zeigen, was dort wirklich gilt; fehlt ein Recht, ist der Schalter aus
   oder sagt es. Eine offene Aufnahme läuft auf dem neuen Gerät nicht weiter, sondern wird ausgewertet.
5. **Texte:** `README.md` (Data and privacy), `docs/plan.md` (Absatz zu Cloud und Übertragung), `docs/STATUS.md` („Gerätewechsel“), beide `CHANGELOG` (Unreleased, der Satz „kopiert nichts
   … auf ein neues Handy“), der Kommentar in den Regeln und der Tipp in der Einführung.
6. **Prüfen** mit `LocalTransport`; die Befehle stehen in `../plate-quest/docs/plan-quality.md`, Q1, Teil 1. Einmal ohne `is_device_transfer` (nichts darf gehen), einmal mit, dann
   deinstallieren, installieren, `bmgr restore`. Auf Android 14 und den Cloud-Teil auch auf Android 10.

**Fertig wenn:** Nach dem Umzug stimmen Kilometer, Rang, Plaketten und Strecken, die Einführung kommt nicht noch einmal, ein Tipp lädt alle fehlenden Wegedaten, und in die Cloud geht
auf Android 10 und 14 nichts.

## 15a: Bedienung angleichen, Release-Skript

**Lies** `MainScreen.kt`, `MapPage.kt` (Knöpfe ab Zeile 208), `ProgressPage.kt`, `RecordPage.kt` (Kopfzeilen), `Controls.kt` (`InfoButton`, `InfoChip`,
`InfoSheet`), `Theme.kt` (`ExpandedWidth`), `tools/build.sh`; in Plate Quest `Controls.kt` (`InfoButton`) und `App.kt` (Zeilen 130 bis 240).

1. **Einstellungen von jedem Reiter.** Heute führt nur die Karte dorthin. `ToolButton` mit `ic_cog` auch in die Kopfzeilen von „Aufnehmen“ und
   „Fortschritt“, immer an derselben Stelle; Teilen bleibt der letzte Knopf (Regel aus Plate Quest).
2. **Erklärungen überleben das Drehen.** Nachgestellt: „Mehr zu Automatisch aufnehmen“ öffnen, Gerät drehen, das Blatt ist zu.
   `rememberSaveable` statt `remember` in `InfoButton` und `InfoChip`, das Blatt gleich ganz offen (`skipPartiallyExpanded`). Danach alle übrigen
   `remember { mutableStateOf(false) }` durchsehen, die einen Dialog oder ein Blatt halten; Liste in den Bericht.
3. **Seitenleiste ab 600 dp** (`ExpandedWidth` ist 840 dp): So macht es Plate Quest, und so sieht es Material 3 vor. Prüfen bei 411, 600, 700
   und 914 dp Breite, dazu 200 % Schrift. Passt die Karte mit ihren Knöpfen dann nicht mehr, stehen lassen und begründen.
4. **Zurück mit Vorschau.** Unterseiten gleiten in Plate Quest beim Wischen mit (`PredictiveBackHandler`). Gleiches Verhalten in `MainScreen.kt`,
   nur über `Motion`. Ohne Animationen im System kein Gleiten.
5. **`tools/build.sh release`** legt `mapping.txt` als `dist/path-quest-<version>.mapping.txt` dazu. Ohne sie lassen sich die Zeilen in
   Absturzberichten nicht zuordnen. Ist eine der beiden Dateien schon da, abbrechen.
6. **Vorlagen für Meldungen** in `.github/ISSUE_TEMPLATE` nach Plate Quest, Englisch, ohne Fragen nach Orten oder Strecken. Passend zu dem, was
   „Problem melden“ schon ausfüllt.

**Fertig wenn:** Einstellungen auf allen drei Reitern erreichbar; kein Blatt und kein Dialog geht beim Drehen zu; `check_ui.py` nicht höher als 1.

## 15b: Karte: Ortssuche, Zoomknöpfe, Erklärung (nach E1)

**Lies** `MapPage.kt`, `RoadMap.kt`, `RegionsPage.kt` (`SearchField`, Suche), `core/RoadIndex.kt`, `core/Districts.kt`, `core/MapDetail.kt`.

1. **Ortssuche:** `ToolButton` mit `ic_magnify` auf der Karte. Er öffnet das vorhandene `SearchField` mit Treffern als `FilledRow`: Name, darunter Kreis
   oder „Kreis“, höchstens 20. Ein Treffer bewegt die Karte dorthin.
   - Gesucht wird in `core/` (`PlaceSearch`, mit Tests): Groß- und Kleinschreibung egal, ä = ae, „Sankt“ = „St.“, Anfang des Namens vor Mitte, gleiche
     Namen mit ihrem Kreis unterschieden. Der Index hat Namen und Schlüssel, aber **keine Lage** der Gemeinden. Ist der Kreis geladen, zählt der
     Ausschnitt ihrer Wege, sonst der Umriss des Kreises. Kein neues Feld im Index ohne Rückfrage.
   - Fehlt der Index noch: Kreise aus `districts.json`, dazu ein Satz, dass Gemeinden nach dem Laden dazukommen. Nichts wird von selbst geladen.
   - Suchwörter stehen nie im Protokoll und werden nicht gespeichert.
2. **Zoomknöpfe** „Näher“ und „Weiter weg“: Mit TalkBack, mit einer Hand oder mit Schaltersteuerung lässt sich die Karte heute nicht zoomen.
   Die Reihe hat dann mehr Knöpfe, als quer oder bei 200 % Schrift untereinanderpassen: zwei Spalten oder das Paar unten rechts. Bilder in den Bericht.
3. **(i) auf der Karte:** leer, schraffiert, gefüllt; ab wann Wege erscheinen; was „Lücken“ zeigt. Der versteckte Effekt wird **nicht** erwähnt.

**Fertig wenn:** „Miesbach“, „muenchen“, „St. Wendel“ und „Neustadt“ finden das Erwartete, auch ohne geladenen Kreis; mit TalkBack kommt man von ganz Deutschland zu
einer Straße; bei 411 × 731 dp und 200 % Schrift verdeckt nichts etwas anderes.

## 15c: GPX aus anderen Apps öffnen

**Lies** `AndroidManifest.xml`, `AppActivity.kt` (`app.request`), `GpxImport.kt`, `BackupPage.kt`, `core/Gpx.kt`.

1. Eigener, exportierter Eingang (`activity-alias` `.OpenGpx`) für `ACTION_VIEW` und `ACTION_SEND`/`SEND_MULTIPLE` mit `content://`. GPX hat keinen einheitlichen
   Typ: `application/gpx+xml`, `application/gpx`, `application/xml`, `text/xml`, `application/octet-stream`; bei den letzten drei nur mit der Endung
   `.gpx`, sonst steht die App bei jeder Datei in der Auswahl. Kein `file://`.
2. Danach öffnet sich dieselbe Seite wie beim Import, und **es wird immer gefragt** (Fortbewegungsart, Strecke speichern). Nichts wird vorher gesammelt.
   Während der Einführung oder einer Aufnahme wartet die Datei.
3. Der Eingang nimmt nichts anderes an: keine Extras, die eine Aufnahme starten oder eine Seite öffnen. Grenzen für Größe und Tiefe sind die von `GpxImport`.
4. Prüfen mit `adb shell am start`: gültige Datei, kaputte Datei, 200 MB, ein HTML mit Endung `.gpx`, zehn Dateien, entzogenes Leserecht, Drehen in der Frage.

**Fertig wenn:** Teilen aus der Dateien-App führt zur Frage, jede kaputte Datei zu einer verständlichen Meldung, und für ein Foto wird die App nicht angeboten.

## 15d: Zu Fuß bei schlechtem Empfang

**Lies** `core/Matcher.kt`, `core/RoadNetwork.kt`, `core/Accuracy.kt`, `MatchReport.kt` und die Tests des Abgleichs.

Gemessen mit neuen Startwerten, 100 bis 120 simulierte Wege je Zeile (gefunden / davon falsch, in %):

| Zu Fuß | normal, alle 3 s | schlecht, 1 s | schlecht, 3 s | schlecht, 5 s |
|---|---|---|---|---|
| München | 98,0 / 2,5 | 96,1 / **11,1** | 96,1 / **9,2** | 95,8 / **8,5** |
| Ingolstadt | 98,6 / 1,6 | 96,5 / 8,4 | 96,1 / 7,1 | 96,3 / 6,8 |
| Rosenheim | 99,5 / 0,3 | 97,9 / 3,5 | 97,9 / 2,7 | 98,0 / 2,4 |

Auto, Rad und Bahn liegen überall bei höchstens 4,2 % falsch, bei normalem Empfang bei höchstens 1,3 %. Mehr Punkte machen es zu Fuß **schlechter**: Das spricht für Zittern
um eine Linie, das als Hin und Her auf den Nachbarwegen zählt.

1. `MatchReport` bekommt einen Startwert als Argument (heute fest 42). Erst messen, **welche** Wege falsch sind: parallel daneben, kurze Stiche, Querungen.
   Tabelle in den Bericht, dann erst ändern.
2. Aussichtsreich, in dieser Reihenfolge: kurze Stiche aus und zurück weglassen, wenn ihre Länge in der gemeldeten Ungenauigkeit liegt; Stücke nicht zählen, bei denen
   der zweitbeste Weg fast gleich gut passt; bei schlechter Genauigkeit Punkte über einige Sekunden mitteln.
3. Eine echte Runde durch Nebenwege darf nicht verschwinden: eigener Test mit gutem Empfang in einer Siedlung mit Stichstraßen.
4. Nur einmal mit anderen Startwerten gegenprüfen. Die Kontroll-Sitzung nimmt wieder eigene.

**Fertig wenn:** München und Ingolstadt zu Fuß, schlecht, alle 3 s: höchstens 5 % falsch bei mindestens 94 % gefunden; jede andere Zeile höchstens 0,3 Punkte schlechter
als vorher; Rechenzeit je Punkt höchstens doppelt. Geht das nicht, bleibt alles, wie es ist, und der Bericht sagt warum.

## 15e: Wegedaten aktuell halten

**Lies** `tools/roads/`, `docs/data-format.md`, `docs/plan.md` nur Abschnitt „Verteilung“. Beginnt erst, wenn das Repo mit den Wegedaten veröffentlicht ist.

1. Eine Anleitung `tools/roads/README.md` für den Vierteljahreslauf: Auszug holen, bauen, prüfen, veröffentlichen, zurücknehmen. Mit Dauer und Plattenplatz aus einem echten Lauf.
2. Ein Prüfschritt **vor** dem Veröffentlichen: alle Kreise da, Summen je Kreis höchstens 5 % anders als im letzten Stand (sonst Liste zum Ansehen), Prüfsummen, alte App
   liest den neuen Index. Gemessen ist bisher ein Wechsel vom 1.1. zum 24.12.2026: 95 bis 100 % des Gesammelten bleiben.
3. Die App zeigt auf „Regionen“, von wann die Wegedaten sind, falls das noch fehlt.

**Fertig wenn:** Jemand ohne Vorwissen kann den Lauf nach der Anleitung machen, und der Prüfschritt lehnt einen absichtlich kaputten Stand ab.

## 15f: Verbreitung (nach E2)

Stand der Regeln vom 29.12.2026; vor Beginn neu nachlesen.

**Inhaber, 29.12.2026:** Die Anmeldung bei Google kommt später. 15f wartet nicht darauf: Werte und Schritte dafür vorbereiten, die Datenschutzerklärung schreiben.

1. **Auch ohne Google Play sinnvoll:** Ab Januar 2027 führt Google die Prüfung von Entwicklern weltweit ein, zuerst in sieben App-Stores, über mehrere Monate dann für alle
   Quellen (zertifizierte Geräte ab Android 8; ein Datum für Deutschland ist nicht gefunden). Eine APK von GitHub lässt sich weiter installieren: Bei einer
   nicht angemeldeten App schaltet man das einmal in den Entwickleroptionen frei (Neustart, ein Tag Wartezeit, dann für 7 Tage oder dauerhaft); `adb` bleibt frei.
   Solange es nicht freigeschaltet ist, scheitern auch Updates einer nicht angemeldeten App. Angemeldete Apps brauchen das alles nicht.
   Der Inhaber meldet sich in der Android Developer Console an (volles Konto: einmalig 25 $, wahrscheinlich mit Ausweisprüfung; das kostenlose reicht nur für 50
   ausgewählte Geräte). Die Sitzung bereitet Werte und Schritte vor, liest dort nach, wie man Paketname und Schlüssel als eigene nachweist, und trägt selbst
   nichts ein. **Vorher** muss der Paketname endgültig sein.
   Bis dahin erklärt die README die Installation in zwei Sätzen, sobald die Regel in Deutschland gilt.
2. **Nur für Google Play:** Die automatische Aufnahme nutzt den Standort im Hintergrund. Dafür verlangt Google eine Begründung, ein Video, einen deutlichen Hinweis in der
   App und eine Freigabe; eine Datenschutzerklärung muss im Netz stehen. Erst klären, ob die Play-Fassung ohne automatische Aufnahme erscheinen soll.
   Persönliche Konten, die nach November 2023 angelegt sind, brauchen vorher einen Test mit 12 Personen über 14 Tage.
3. Datenschutzerklärung als Seite im Repo, Englisch und Deutsch. Jede Aussage nennt im Bericht die Stelle im Code, die sie belegt.

## Bewusst nicht geplant

- **Gemeinsames Modul mit Plate Quest:** Rund 890 Zeilen sind gleich, sechs Dateien vollständig. Zwei Apps in getrennten Repos bräuchten dafür ein drittes mit eigenen Releases.
  Wer eine dieser Dateien verbessert, nennt sie im Bericht, damit die andere App sie übernimmt: `CelebrationSound`, `LauncherIcon`, `AppLanguages`,
  `Changelog`, `Dates`, `Versions`, `Confetti`, `Controls`, `CrashLog`, `Motion`, `CrashReport`, `Json`.
- **Neue Ränge:** Zwischen 500, 2.000 und 10.000 km liegen lange Strecken. Plaketten bei 1.000 und 5.000 km füllen sie schon.
- **Wegedaten nach „Überspringen“ von selbst laden:** Dass die App erst fragt, ist Absicht und kostet einen Tipp.

## Bericht

Neuestes oben: Teil, Datum, was gelaufen ist mit Zahlen, was nicht geprüft wurde, offene Fragen.

### Kontroll-Sitzung, 29.12.2026 (Stand `a593b4f`)

Die Abnahmen darunter stammen aus Sitzungen des Projekts selbst. Die Kontroll-Sitzung hat unabhängig davon neu gemessen, auch die zwei Änderungen danach (`69d1b9a` Wege von Hand
eintragen, `a593b4f` Titelleiste auf der Karte). **Bestätigt: 15a bis 15g abgenommen.** Nichts geht zurück.

**Bau und Tests:** `core` 514, Python 52, 0 Fehler; `check_ui` 1 (unverändert); `lint` 0 Fehler, 15 Warnungen; Release-Bau in Ordnung. Alle Geräteprüfungen mit dem Release-Bau
(zusätzlich x86_64, Debug-Schlüssel) im Emulator.

| Teil | Selbst gemessen |
|---|---|
| 15g | Android 14: Cloud 0 Dateien; Umzug überträgt nur `data` (20 Kreise, `state.json`) und `settings.xml`; danach Export Byte für Byte gleich, „Alle laden“ holt die Wege vom echten Server. Android 17 mit sichtbarem Widget: 3 von 3; Gegenprobe mit `493a14f` (vor der Korrektur): 0 von 3, Absturz in `RankWidget.onUpdate`. Android 10: Cloud 0 Dateien; Gegenprobe ohne `requireFlags`: 20 Kreise und die Einstellungen gingen hinaus |
| 15a | Einstellungen auf allen Tabs, Erklärung bleibt beim Drehen offen, alle Bedienelemente benannt, bei 200 % Schrift hoch und quer keine Überdeckung. `build.sh release` bricht vor dem Bauen ab ohne Schlüsseldatei, ohne Abschnitt im CHANGELOG und wenn APK oder Mapping schon da sind |
| 15b | „muenchen“, „St. Wendel“, „Neustadt“, „Bad Toelz“ gefunden, Unsinn meldet „nichts gefunden“, der Sprung zum Ort geht |
| 15c | Angeboten für GPX, nicht für Foto, PDF, `.bin` und `file://`; kaputte Datei gibt eine Meldung; Import aus der Dateien-App geht |
| 15d | München, Gehen, schlecht, alle 3 s, vier eigene Startwerte mit je rund 300 Wegen: 4,4 bis 4,9 % falsch, 95,9 bis 96,0 % gefunden. Alle 3 s in Ingolstadt 3,0 bis 4,0 %. Übrige Fortbewegungsarten höchstens 0,3 Punkte schlechter; 61 echte Spuren unverändert (96,1 %) |
| 15e | `release.py` lehnt ein verändertes Byte, eine fehlende Datei und eine falsche Kreisdatei mit passender Prüfsumme ab |
| 15f | Berechtigungen im APK wie in der Datenschutzerklärung; Netz nur an den drei genannten Stellen; Schlüsseldateien Modus 600 und nicht in git |

Kaltstart, abwechselnd gemessen (vor der Korrektur unten): `fe6f664` 197 bis 290 ms, jetzt 174 bis 213 ms. Von Hand eintragen: Entfernen und Rückgängig stellen den Export jeweils Byte für Byte wieder her.

**Gefunden und behoben:** „Rückgängig“ nach „Als gesammelt eintragen“ entfernte alle Stücke des Weges, auch solche, die in diesen Sekunden eine endende Aufnahme oder ein Import gesammelt
hatte. Jetzt nimmt `RoadBook.undo(Marked)` nur zurück, was `mark` neu gebracht hat und seitdem nichts anderes gesammelt hat. Vier neue Tests; drei davon scheitern mit dem alten Verhalten. Danach `core` 518, Python 52,
0 Fehler, `lint` in Ordnung; Eintragen und „Rückgängig“ im Release-Bau auf Android 14 angesehen, der Export ist danach Byte für Byte gleich. Das Zusammentreffen mit einer Aufnahme
ist nur im Test nachgestellt.

**Ebenso behoben, das Gegenstück beim Entfernen:** Wurde ein Weg aus einer noch nicht behaltenen Aufnahme entfernt und die Aufnahme behalten, bevor „Rückgängig“ getippt wurde, kam er nicht
zurück. Jetzt folgt er der Aufnahme: noch wartend, behalten oder mit ihr verworfen. Drei neue Tests, zwei davon scheiterten vorher. Danach `core` 521, Python 52, 0 Fehler, `lint` in Ordnung;
nur mit Tests geprüft, nicht in der App.

**Nicht geprüft:** TalkBack mit Ton; echte Geräte; Android 11 bis 13, 15 und 16; der Umzug selbst auf Android 10 (das Prüfwerkzeug kann ihn dort nicht nachstellen, nur die gelesenen
Regeln stimmen); die Zurück-Vorschau; die 5-%-Grenze von `release.py` und das Veröffentlichen; die Regeln von Google und der eingetragene Fingerabdruck.

### Abnahme von 15f, 29.12.2026

Andere Sitzung als die, die 15f gemacht hat. **Abgenommen: 15f**, damit ist Paket 15 fertig. `test` (509 und 52, 0 Fehler; `check_ui` 1) und `lint` grün; danach nur Texte in
`docs/` und der Datenschutzerklärung geändert.

**Gefunden und in beiden Sprachen berichtigt (Datenschutzerklärung):**
1. Eine geteilte GPX-Datei enthält auch die Fortbewegungsart (`Gpx.kt` `write`, `<type>`).
2. Nur die beiseitegelegte **laufende** Aufnahme wird nach 30 Tagen gelöscht (`DataStore.kt` `applyDeadlines`). Andere beiseitegelegte Dateien, auch die letzte Aufnahme mit dem
   Zeitpunkt ihres Endes, bleiben bis zum Zurücksetzen der App. Am Verhalten ist nichts geändert.

Alle übrigen Aussagen der Erklärung am Code nachgelesen, sie stimmen.

**Mitschnitt mit den echten Servern** (Android 17; Release-Bau mit Wegwerf-Schlüssel, eigener Kennung und zusätzlich x86_64, sonst unverändert; nur die Pakete dieser App):

| Lage | Ergebnis |
|---|---|
| Erster Start; Einführung bis Schritt 6 von 11, Online-Karte und Update-Suche dort eingeschaltet | 0 Pakete |
| Einführung übersprungen, beide an | `api.github.com`, `tiles.versatiles.org` |
| Alles aus, einen Kreis geladen | `github.com`, `release-assets.githubusercontent.com` |
| Alles aus, sieben Seiten geöffnet | 0 Pakete |

Alle Verbindungen verschlüsselt (TCP 443). Namensanfragen stellt das System, sie sind nicht enthalten.

**Release-APK:** Berechtigungen wie in der Erklärung, dazu nur eine interne von AndroidX. `EmojiCompatInitializer` fehlt. Fremde Adressen darin sind nur die Vorgabe von MapLibre
(`demotiles.maplibre.org`, im Mitschnitt nicht aufgerufen) und Verweise in Texten.

**Anmeldung bei Google:** Zeitplan, Kosten, Nachweise und Ablauf am selben Tag auf Googles Seiten nachgelesen, sie stimmen. Dass die Bestätigung in zwei Schritten beim kleinen Konto Pflicht ist, stand auf
keiner der gelesenen Seiten. Schlüssel und `keystore.properties` sind da, nur für den Inhaber lesbar und nicht in git. Der Fingerabdruck ist im README und in der Anleitung derselbe.

**Nicht geprüft:** Ob dieser Fingerabdruck zum Schlüssel gehört: Dafür braucht es das Passwort; beim Release mit `apksigner` vergleichen (Befehl in der Anleitung). Der Inhalt der verschlüsselten Anfragen.
Der Mitschnitt auf Android 10. Eintragen und Hochladen bei Google. Die Links auf das Repo `path-quest`, solange es nicht öffentlich ist (jetzt 404).

### Abnahme, 29.12.2026

Geprüft: Commit `493a14f` und die zwei Korrekturen unten, auf Android 10, 14 und 17. **Abgenommen: 15a bis 15e und 15g.** 15f hat dieselbe Sitzung gemacht, das nimmt eine
andere ab. Die Korrekturen hat ebenfalls diese Sitzung gemacht und geprüft. Danach `test` (509 und 52, 0 Fehler) und `lint` grün. Werkzeuge und Rohdaten: `~/.cache/path-quest/acceptance-15/`.

**Gefunden und behoben:**
1. **15g: Umzug scheiterte auf Android 17, wenn das Widget auf dem Startbildschirm lag.** Android startet die App zum Wiederherstellen ohne `PathQuestApp`. Kam dabei eine Nachricht für
   das Widget, endete die App in `context.app` mit einer `ClassCastException`, und die Sammlung war leer, ohne Meldung. Jetzt fragen `RankWidget`, `StandbyReceiver` und
   `RecordingTile` zuerst `appRuns`. Gleiches Widget, gleiche Sicherung: vorher 0 von 3, nachher 5 von 5. Android 14 war nicht betroffen (alte Fassung 2 von 2). Plate Quest
   greift im Widget nicht auf seine App-Klasse zu (nur im Code gelesen).
2. **15a/15b: „Was die Karte zeigt“ ging beim Drehen ins Querformat zu.** Die Knöpfe der Karte stehen dort in einem anderen Zweig und verloren ihren Zustand. Jetzt hält ihn
   `MapPage`; `InfoTool` bekommt ihn übergeben. 3 von 3 Mal bleibt das Blatt offen. Eine zweite Stelle dieser Art gibt es nicht.

**Nachgemessen:**

| Teil | Ergebnis |
|---|---|
| 15a | Einstellungen auf allen Reitern, bei „Aufnehmen“ und „Fortschritt“ an derselben Stelle, Teilen zuletzt. Leiste ab 600 dp (411, 600, 700 dp, bei 411 und 600 auch 200 % Schrift). Zurück-Geste abgebrochen und losgelassen. `build.sh release` in einer Kopie mit Wegwerf-Schlüssel: APK und `mapping.prt`, alle vier Abbrüche richtig |
| 15b | Suche mit und ohne Index, auch „Bad Toelz“, „muenchen“, „St. Wendel“; Suchwörter weder im Protokoll noch gespeichert. Zoomknöpfe, am Ende gesperrt. Englisch bei 200 % |
| 15c | Elf Dateien aus der Dateien-App geteilt: neun importiert, zwei Meldungen. Datei während Aufnahme und Einführung wartet. Acht kaputte oder gesperrte Fälle ohne Absturz. Angebot wie im Bericht. Dass `octet-stream` beim Teilen angenommen wird, ist nötig und in Ordnung |
| 15d | Ziel erreicht, siehe unten |
| 15e | Guter Stand geht durch, sechs eigene kaputte abgelehnt, mit Kreis und Grund. Befehle und Adressen der Anleitung stimmen. Datum auf „Regionen“, auch Englisch. Der Release-Bau lädt einen Kreis vom echten Server |
| 15g | Cloud: nichts (Android 10, 14, 17). Umzug bytegleich, ohne neue Einführung (14, 17). „Alle laden“ mit einem Tipp (10, 14). Update über eine ältere Installation mit Daten bytegleich (14) |

**15d: Abgleich zu Fuß, schlecht, alle 3 s**, Startwerte 7, 2026 und 90417, je 110 Versuche (gefunden / falsch):

| | vorher | jetzt |
|---|---|---|
| München | 95,5 bis 96,0 / 8,2 bis 8,7 | 95,8 bis 96,2 / 3,9 bis 4,2 |
| Ingolstadt | 95,8 bis 96,6 / 6,6 bis 7,3 | 96,3 bis 97,1 / 2,9 bis 4,0 |
| Stuttgart, Berlin (bisher nie gemessen) | 96,6 bis 97,6 / 6,6 bis 7,3 | 97,0 bis 97,4 / 2,8 bis 3,4 |

- Auto, Rad und Bahn sind gleich. Mehr als 0,3 Punkte schlechter sind nur zwei Zeilen in Berlin (0,5 und 0,4 weniger gefunden bei halb so viel Falschem). Zeit je Punkt nicht höher.
- **Der Preis, mit eigener Simulation** (Zufallswege, die in Sackgassen umkehren; mehr Sackgassen als im Alltag): bei schlechtem Empfang 92,2 statt 95,8 % gefunden, falsch 2,4 statt
  3,0 % (München). Meldet ein Handy 12 m, obwohl der Empfang gut ist, sinkt es von 96,9 auf 90,3 %. Kein Verstoß gegen das Ziel, aber der Inhaber sollte es wissen.

**Nicht geprüft:** TalkBack mit Ton (nur Namen und Reihenfolge im Baum), Android 11 bis 13, 15 und 16, zwei echte Geräte, das Aussehen des Widgets nach einem Umzug auf ein anderes Gerät,
Veröffentlichen und Zurücknehmen der Wegedaten. Ob jemand ohne Vorwissen mit der Anleitung zurechtkommt.

**Für den Emulator:** Auf Android 17 erreicht der Debug-Bau `tools/emu.sh roads` nicht: Mit `targetSdk` 37 sperrt Android das lokale Netz, GitHub ist erreichbar. Wegedaten dort von Hand
nach `files/roads` legen oder Android 10 bzw. 14 nehmen.

### 15f, 29.12.2026

**Gelaufen:** `test` (Kern 509, Python 52, 0 Fehler; `check_ui` 1), `lint`, Debug-Bau, Startprüfung im Emulator (unten).

- **Anmeldung vorbereitet:** `docs/steps/15f-developer-console.md` mit Werten, Schritten und Quellen, Regeln am selben Tag bei Google nachgelesen. Eingetragen
  ist nichts.
- **Zeitplan genauer als oben:** Andere App-Stores folgen „bis März 2027“ (Ziel 1.3.2027). Für direkt installierte APKs in Deutschland nennt Google weiter kein
  Datum. Das README bleibt deshalb, wie es ist; der Satz dafür liegt bereit.
- **Nachweis des Schlüssels ausprobiert:** In einer Kopie mit Wegwerf-Schlüssel gebaut. Die Datei steht in der verkleinerten APK, der Fingerabdruck aus `apksigner`
  ist der aus `keytool`.
- **Datenschutzerklärung:** `PRIVACY.md` und `PRIVACY.de.md`, verlinkt im README.

**Dabei gefunden und behoben:** Compose bringt `EmojiCompatInitializer` mit. Er fragt bei jedem Start den Schriftanbieter des Systems, meist die
Google-Play-Dienste, nach einer Emoji-Schrift, und die können sie herunterladen. Das widersprach „No Play services“ und „nur für drei Dinge ins Internet“. Das Manifest
nimmt ihn jetzt heraus. **Plate Quest** hat ihn auch (in seinem zusammengeführten Manifest nachgesehen, dort nichts geändert).

**Belege für die Datenschutzerklärung** (`app/` und `core/`, Datei und Stelle):

| Aussage | Beleg |
|---|---|
| Kein Konto, keine Werbung, keine Auswertung; der Entwickler bekommt nichts | Alle Netzzugriffe: `RoadServerHttp.kt` `open`, `UpdateCheck.kt` `latestTag`, `RoadMap.kt` `rememberBaseStyle`. In der Release-APK keine weitere Adresse, die benutzt wird, und nichts mit „analytics“, „telemetry“, „firebase“ |
| Gesammelte Wege ohne Zeit, Reihenfolge, Fortbewegungsart | `UserData.kt` `RegionData`; sortiert in `UserDataJson.kt` `lineOrder`; Dateien ohne Datum: `DataStore.kt` `UNDATED` |
| Summen | `Totals.kt` `Totals`; Plaketten in `UserData.kt` `State` |
| Laufende Aufnahme mit Uhrzeit, danach gelöscht | `UserData.kt` `OpenRecording`; `RecordingSession.kt` `deleteOpenRecording` |
| Unterbrochene: fortsetzen, nach einem Tag beendet | `PathQuestApp.kt` `finishInterrupted`, `INTERRUPTED_MILLIS` |
| Letzte Aufnahme, nach einem Tag behalten | `UserData.kt` `Pending`; `DataStore.kt` `PENDING_MILLIS` |
| Wartende Punkte ohne Uhrzeit, 30 Tage | `Collector.kt` `toWaiting`; `DataStore.kt` `WAITING_DAYS` |
| Fristen beim Öffnen und beim Start einer Aufnahme; beiseitegelegte Aufnahme 30 Tage | `RoadBook.kt` `applyDeadlines`, `RecordingSession.kt` `applyDeadlines`; `DataStore.kt` `SET_ASIDE` |
| Strecken nur auf Wunsch | `AppSettings.kt` `save_tracks` (Standard aus); `GpxImport.kt` `saveTracks`; `DataBundle.kt` `includeTracks` |
| Wegedaten, zum Teil von selbst weggeräumt | `RoadLibrary.kt` `tidy` |
| Einstellungen, gelöschte Kreise | `AppSettings.kt` `deleted_roads` |
| Suche und Kartenausschnitt nicht gespeichert | `SearchPage.kt` `rememberSaveable`, `MapPage.kt` `rememberSaveable`: nur im Zustand der Seite; Kacheln nicht auf dem Speicher: `PathQuestApp.kt` `cacheFile` |
| Standort: Aufnahme, Karte, kurz nach Bewegung | `RecordingService.kt` `requestLocationUpdates`; `MapPage.kt` `repeatOnLifecycle`; `AutoStart.kt` `SEARCH_MILLIS` (5 min) |
| Im Hintergrund nur automatisch, aus bis zum Einschalten | `AppSettings.kt` `auto_record`; `LocationAccess.kt` `autoAllowed` |
| Benachrichtigung; gesperrt kein automatisches, aber Aufnehmen von Hand | `LocationAccess.kt` `canTellStart`; `RecordPage.kt` `askedNotifications` |
| Nichts vor dem Ende der Einführung | `RoadLoader.kt` `app.intro != null`; `PathQuestApp.kt` `opened` (ruft erst `MainScreen.kt` auf) |
| Wegedaten: wann, und dass die Einführung es vorschlägt | `RoadLoader.kt` `automatic`; `Onboarding.kt` `autoRoads` |
| Online-Karte nur mit Schalter | `RoadMap.kt` `BaseStyle.Empty`; `MapPage.kt` `onlineMap`; `TrackPage.kt` `onlineMap` |
| Updates beim Start, dann höchstens täglich | `PathQuestApp.kt` `UPDATE_MILLIS`; `OnlineSettings.kt` `checkForUpdate` |
| Verschlüsselt, ohne Kennung | Adressen mit `https`: `UpdateCheck.kt`, `app/build.gradle.kts` `ROADS_URL`, `assets/basemap/`; Klartext erlaubt nur der Debug-Bau. `User-Agent` „PathQuest“ in `RoadServerHttp.kt` und `UpdateCheck.kt`, „MapLibreNative/1.0“ in der Kartenbibliothek; mitgeschnitten, siehe Startprüfung |
| Neuer Server nur nach Rückfrage | `RoadLibrary.kt` `RoadHostException`; `RegionsPage.kt` `HostQuestion` |
| GPX mit Zeit und Namen, 200 m gekürzt | `Gpx.kt` `write`; `Tracks.kt` `trimEnds`; vorausgewählt in `TrackPage.kt` `trim` |
| Backup, Strecken nur auf Wunsch | `DataBundle.kt` `export`; `BackupPage.kt` `withTracks` |
| Bild ohne Karte und kleinere Orte | `ShareImage.kt` `countries` |
| Kopie zum Teilen wird gelöscht | `ShareFile.kt` `clearShared`; beim Start in `PathQuestApp.kt` `clearShared` |
| Absturzberichte: Inhalt, die letzten fünf | `CrashLog.kt` `report`; `CrashReport.kt` `CrashFiles` |
| Beim Senden ohne Meldungen und Uhrzeit | `CrashReport.kt` `forSending`; `CrashScreen.kt` `forSending` |
| GitHub bekommt den Bericht mit dem Öffnen der Seite | `CrashReport.kt` `issueUrl`: Er steht in der Adresse |
| „Problem melden“ mit Versionen und Modell | `SettingsPage.kt` `NEW_ISSUE` |
| Cloud nichts, Übertragung nur Sammlung und Einstellungen | `data_extraction_rules.xml`, `full_backup_content.xml`; gemessen in 15g |
| Löschen | `RoadBook.kt` `remove`; `DataStore.kt` `deleteAllTracks`; `SettingsPage.kt` `clearApplicationUserData` |
| Berechtigungen | `AndroidManifest.xml`, verglichen mit der Release-APK |

Nicht aus dem Code: was GitHub dem Entwickler zeigt (nur `download_count` je Datei, in der Schnittstelle nachgesehen) und wer VersaTiles betreibt (dessen
Datenschutzerklärung vom 25.11.2026).

**Startprüfung, 29.12.2026** (eigene Emulatoren mit Android 10 und 17; Testkopie der App mit eigener Kennung, deren Server auf einen mitschreibenden zeigen, dazu Paketzähler je App):

| Lage | Android 10 | Android 17 |
|---|---|---|
| Erster Start, Einführung offen | 0 Pakete | 0 Pakete |
| Eingeführt, alles aus: Karte und Strecken, auf Android 10 auch Suche, Regionen, Aufnehmen | 0 Pakete | 0 Pakete |
| Online-Karte und Suche nach Updates an | 1 Anfrage nach der Version, 5 für Karte und Symbole | nicht gemessen |
| Einen Kreis laden | 2 Anfragen: Verzeichnis und Datei des Kreises | nicht gemessen |

- **Keine Kennung:** Mitgeschickt werden nur `User-Agent` („PathQuest“ oder „MapLibreNative/1.0“), `Host`, `Connection`, `Accept-Encoding` und bei der Version `Accept`.
- **Emoji-Schrift, vorher und nachher auf Android 17:** Mit `EmojiCompatInitializer` ist die Schrift der Play-Dienste nach 3 s geladen, ohne ihn wird `EmojiCompat` gar nicht
  eingerichtet. Auf Android 10 bieten die alten Play-Dienste des Emulators keine an, dort gibt es keinen Unterschied.
- **Folge:** Emojis, die neuer sind als das Android des Geräts, erscheinen als Kästchen, z. B. 🫠 (2021) im Namen einer Strecke auf Android 10. Ältere stimmen, auf Android 17 alle.
- **Absturzseite** mit dem neuen `crash_text`: deutsch, und englisch bei 200 % Schrift, vollständig und bedienbar (Android 10).
- **Debug-App** auf Android 17 über eine vorhandene Installation ohne Daten installiert: startet, kein Absturz.

**`crash_text` geändert** (Inhaber, 29.12.2026): Er sagt jetzt, dass GitHub den Bericht schon mit dem Öffnen der Seite bekommt. Damit weicht er mit Absicht von Plate Quest ab.
Danach `test` (509 und 52, 0 Fehler) und `lint` noch einmal grün.

**Nicht geprüft:** Die Anfragen der Release-APK und an die echten Server, auch die Verschlüsselung dorthin (belegt durch die Adressen im Code). Ein Update über eine Installation mit
Daten. Das Eintragen bei Google und das Hochladen der APK. Ob die Links im README und in der Erklärung auf GitHub stimmen: Das Repo ist noch nicht öffentlich.

**Offene Fragen an den Inhaber:**
- **Adresse für Fragen zum Datenschutz:** Gewünscht war die anonyme von GitHub (29.12.2026). Sie kann keine Post empfangen: `users.noreply.github.com` hat keinen Eintrag im DNS. Sie
  steht deshalb nicht in der Erklärung; es bleibt bei öffentlichen Issues, bis es eine andere Adresse gibt.
- VersaTiles bittet Apps, sich kurz zu melden (`versatiles.org/terms`). Freiwillig, das kann nur der Inhaber.

### 15e, 29.12.2026

**Gelaufen:** `test` (Kern 509, Python 52, 0 Fehler; `check_ui` 1), `lint`. Emulator Android 14, eigene Instanz.

- **Anleitung** `tools/roads/README.md`: Auszug holen, bauen, prüfen, veröffentlichen, zurücknehmen. Dauer und Platz stammen aus dem echten Lauf vom 29.12.2026: Bau
  27:07 min, 8 GB Speicher, 5 GB Platte; Hochladen 4 min. Adressen und Optionen von `gh` sind nachgesehen.
- **Prüfschritt** (`release.py` ohne `--publish`, 7 s; mit alter App 11 s). Bisher prüfte er Kreise und Prüfsummen. Neu: Die App liest alle 401 Dateien und findet
  darin die Summen des Index (`tools/build.sh roads`), dasselbe mit dem ältesten Tag `v*`, und je Kreis und Wegart höchstens 5 % (und 1 km) Abstand zum letzten Release.
- **Grenze gemessen:** Oberbayern vom 1.1.2026 neu gebaut (1:37 min) und mit dem 27.12.2026 verglichen: 22 von 23 Kreisen bleiben darunter, nur 09172 liegt
  mit 5,1 % (Feldwege) und 5,6 % (Fußwege) knapp darüber.
- **Datum in der App:** Es fehlte. „Regionen“ zeigt jetzt „Wegedaten vom …“, ein Kreis mit neueren Daten „Neue Wegedaten vom …“. Angesehen vor und nach
  „Aktualisieren“, auch mit 200 % Schrift.

| Kaputter Stand (echte Daten, Kopie) | Ergebnis |
|---|---|
| ein Bit in einer Datei gekippt | abgelehnt: Prüfsumme |
| Kreis 09182 fehlt | abgelehnt: `missing` |
| Datei in neuerem Format, Prüfsumme passend | abgelehnt: Die App kann sie nicht lesen |
| Miesbach ohne Feldwege gebaut, Prüfsummen passend | abgelehnt: `tracks 2547 -> 0 km` |
| 09172 mit Stand vom 1.1.2026 | hält an, mit `--seen 09172` geht es weiter |

**Entscheidung dabei:** Verglichen wird je Wegart statt nur je Kreis. Fehlende Schienen fielen in der Summe eines Kreises sonst nicht auf.

**Nicht geprüft:** Veröffentlichen und Zurücknehmen am echten Repo (es gibt erst ein Release; Veröffentlichen läuft in den Tests gegen eine Attrappe). Eine wirklich
alte App: Noch gibt es keinen Tag, geprüft ist es mit einem Tag in einer Wegwerf-Kopie. Ob jemand ohne Vorwissen mit der Anleitung zurechtkommt, hat niemand
ausprobiert. Auf Englisch ist die Anzeige nicht angesehen, und nach dem Bild wurde auf der Kreisseite noch die doppelte Zeile „Neue Wegedaten verfügbar“
entfernt.

### 15d, 29.12.2026

**Gelaufen:** `test` (Kern 508, Python 47, 0 Fehler; `check_ui` 1), `lint`. Gemessen je Zeile mit 110 Versuchen, davon 71 bis 88 zu Fuß gelungen; Startwert 42 zum
Suchen, 1501 einmal zum Gegenprüfen. Der Befund ließ sich nachstellen (München, schlecht: 11,1 / 9,3 / 7,9 % falsch bei 1 / 3 / 5 s).

**Welche Wege falsch sind** (vorher, zu Fuß, schlecht, alle 3 s, in % des Gesammelten):

| | kurze Stiche | parallel daneben | ohne Anschluss an den wahren Weg | Schleifen | Querungen | Ende | zusammen |
|---|---|---|---|---|---|---|---|
| München | 5,1 | 2,4 | 0,9 | 0,6 | 0,2 | 0,1 | 9,3 |
| Ingolstadt | 3,3 | 2,1 | 0,6 | 0,5 | 0,1 | 0,1 | 6,7 |

**Ursache:** Der Fehler des Empfängers wandert langsam (rund 40 s), der Abgleich nahm aber alle 8 m einen Punkt als eigenen Beweis. Sechs Punkte mit demselben
Fehler wiesen so gemeinsam auf den Nachbarweg.

**Geändert, nur zu Fuß** (`Matcher.Tuning.spread`): Der Abstand der benutzten Punkte wächst mit der gemeldeten Ungenauigkeit, 3 m je Meter über 4 m, von 8 bis
höchstens 60 m. Der letzte Punkt zählt immer mit. Punkte ohne Angabe (GPX) gelten als gut, dort ändert sich fast nichts.

| Zu Fuß, schlecht (gefunden / falsch) | 1 s vorher | 1 s jetzt | 3 s vorher | 3 s jetzt | 5 s vorher | 5 s jetzt |
|---|---|---|---|---|---|---|
| München, 42 | 95,9 / 11,1 | 96,2 / 4,7 | 95,6 / 9,3 | **96,1 / 4,5** | 95,6 / 7,9 | 95,6 / 4,6 |
| München, 1501 | 95,7 / 10,8 | 95,6 / 5,0 | 95,6 / 8,9 | **95,8 / 4,6** | 95,5 / 7,7 | 95,3 / 4,4 |
| Ingolstadt, 42 | 96,9 / 7,7 | 97,4 / 2,9 | 96,2 / 6,7 | **97,3 / 2,8** | 96,8 / 5,4 | 97,5 / 2,5 |
| Ingolstadt, 1501 | 97,0 / 6,8 | 97,3 / 3,0 | 96,9 / 5,6 | **96,5 / 3,3** | 96,6 / 5,3 | 96,9 / 2,7 |
| Rosenheim, 42 | 99,0 / 2,0 | 99,2 / 0,6 | 98,9 / 1,5 | 98,9 / 0,8 | 98,8 / 1,5 | 99,0 / 0,6 |
| Rosenheim, 1501 | 98,1 / 3,4 | 98,9 / 1,2 | 98,4 / 2,4 | 98,6 / 1,1 | 97,9 / 2,4 | 98,4 / 1,2 |

- **Alle anderen Zeilen** (je Startwert 108, davon 9 ohne Werte: Bahn in Ingolstadt): keine über 0,3 Punkte schlechter. Auto, Rad und Bahn sind gleich, zu Fuß mit
  normalem Empfang bis zu 0,5 Punkte weniger falsch.
- **Rechenzeit je Punkt:** gleich oder kleiner (München, schlecht, 5 s: 9 bis 11 statt 13 µs).
- **Automatisch aufnehmen** (`guessReport`, München mit Land, 12 Fahrten je Zeile): zu Fuß, schlecht, 94,2 / 6,6 statt 92,5 / 10,6; die übrigen Zeilen höchstens
  0,1 Punkte schlechter.

**Der Preis: echte Stichstraßen bei schlechtem Empfang.** Die Wege der Simulation kehren nie um, der Messwert oben zeigt das also nicht. Eigene Messung mit
Abstechern in Sackgassen und zurück (alle 3 s, gefundene Länge vorher → jetzt):

| Sackgasse | München schlecht | Ingolstadt schlecht | München gut | München normal |
|---|---|---|---|---|
| unter 30 m | 46 → 25 % | 63 → 36 % | 64 → 64 % | 59 → 59 % |
| 30 bis 60 m | 92 → 68 % | 75 → 61 % | 79 → 79 % | 78 → 78 % |
| 60 bis 200 m | 95 → 66 % | 84 → 73 % | 98 → 98 % | 94 → 94 % |

**Verworfen:** Stiche nachträglich weglassen (allein nur 9,3 → 6,9 %, und zusammen mit dem Abstand fehlten noch mehr echte Sackgassen); Streuung stärker gewichten
(kaum Wirkung); Obergrenze 30 oder 40 m (6,3 und 5,5 %). **Nicht versucht**, weil das Ziel vorher erreicht war: Stücke mit fast gleich gutem zweitbestem Weg
nicht zählen; Punkte mitteln.

**Tests:** wandernder Empfang an einer Straße mit Sackgassen (3 falsche statt 12), Runde durch eine Siedlung mit Sackgassen bei gutem Empfang alle 1, 3 und 5 s vollständig,
Abstand je Genauigkeit. `matchReport` nimmt den Startwert als fünftes Argument.

**In der App** (Emulator Android 14, eigene Instanz): Fußweg in München mit schlechtem Empfang, 409 s in Echtzeit alle 5 s eingespielt und mit „Zu Fuß“
aufgenommen: 832 m unterwegs, 525 m neue Wege, wahr sind 533 m. Ein Durchlauf ohne Vergleich mit der alten Fassung in der App; am Rechner sammeln dieselben
Punkte 580 m, davon 47 m falsch (vorher 520 m, davon 74 m falsch).

**Nicht geprüft:** eine echte Aufnahme; ob Handys ihre Ungenauigkeit so ehrlich melden wie die Simulation (meldet eines bei schlechtem Empfang 4 m, ändert sich
nichts). Der Abstand zum Ziel ist in München klein (4,5 und 4,6 bei höchstens 5). Mit den Blöcken der App, 5 min mit 60 s Überlappung, sind es
5,1 % statt 9,7 %.

### 15c, 29.12.2026

**Gelaufen:** `test` (Kern 505, Python 47, 0 Fehler; `check_ui` 1), `lint`. Emulatoren Android 10, 14 und 17, mit der Dateien-App von Android.

- **Öffnen und Teilen** führen auf allen drei zur Frage. Öffnen mit offener und mit beendeter App (17). Es bleibt bei einer einzigen offenen App.
- **Angeboten** (Abfrage bei Android 14): GPX-Typen immer, `octet-stream` und XML beim Öffnen nur mit `.gpx`, auch mit Punkten im Namen. Nicht bei
  Foto, fremdem XML und `file://`.
- **Kaputte Dateien** (14): abgeschnitten, HTML mit Endung `.gpx`, 200 MB, 49 MB aus einem einzigen Text, 3 Millionen verschachtelte Elemente, fehlendes
  Leserecht: jedes Mal eine Meldung mit dem Dateinamen, kein Absturz. Zehn Dateien, davon zwei kaputt: zwei Meldungen, acht importiert.
- **Drehen in der Frage** (14): Sie bleibt offen, der Import klappt danach.
- **Während einer Aufnahme** (14): „1 Datei wartet, bis die Aufnahme zu Ende ist“, mit „Abbrechen“; danach kommt die Frage. Mit Zusammenfassung wartet sie
  bis „Behalten“. **Einführung:** Die Frage kommt danach, auch nach einem Wechsel der Sprache.
- **Fremde Angaben** (`file://` in den eigenen Speicher, Extra mit einer Seite): ignoriert.

**Abweichung, bitte ansehen:** `octet-stream` wird auch beim **Teilen** angenommen. Der Auftrag wollte das nur mit Endung, aber geteilte Dateien haben
keinen Pfad, und Android nennt GPX so. Ohne diesen Typ wäre „Teilen aus der Dateien-App“ nicht erfüllbar. Folge: Die App steht beim Teilen auch
bei anderen unbekannten Dateitypen, nicht bei Fotos, PDF oder JSON. Rückgängig ist es mit einer Zeile im Manifest.

**Dabei behoben:** `GpxImport` verließ sich auf die Spalten des fremden Anbieters und fing nur einen Teil seiner Fehler.

**Nicht geprüft:** andere Dateimanager und Messenger; ein Anbieter, der abstürzt oder falsche Spalten liefert (nur im Code behandelt); mehr als vier Punkte
im Dateinamen beim Öffnen (dann fehlt die App in der Auswahl, Teilen geht); das Ende des Prozesses, während eine Datei wartet (sie ist dann weg).
Nach „Behalten“ mit neuer Plakette liegt deren Dialog über der Seite „Strecken“; dieser Lauf war noch vor der Korrektur des Leserechts.

### 15b, 29.12.2026

**Gelaufen:** `test` (Kern 505, Python 47, 0 Fehler; `check_ui` 1), `lint`. Emulatoren Android 14 und 17 (TalkBack).

- **Suche ohne Index:** nur Kreise und der Hinweis auf die Gemeinden. **Mit Index:** „Miesbach“, „muenchen“, „St. Wendel“ und „Neustadt“ finden das
  Erwartete, auch ohne geladenen Kreis; nichts gefunden wird gesagt. Tegernsee (Kreis geladen) führt zu seinen Wegen, Kiel zum Umriss des Kreises.
- **TalkBack:** Namen und Reihenfolge aller Knöpfe; von ganz Deutschland über die Suche und „Näher“ bis zur Karte einer Straße.
- **411 × 731 dp mit 200 % Schrift:** Nichts verdeckt etwas anderes. **Quer (914 × 411 dp):** Beide Spalten passen, auch mit 200 %.
  Bilder: `build/shots/15b-karte.png`, `build/shots/15b-quer.png`.

**Abweichungen:** Ein Kreis wird immer als Umriss mit seiner Karte gezeigt, denn ohne Wegedaten wäre die Karte ab Zoom 10 leer. Die Symbole Plus und
Minus stammen aus Plate Quest (Pictogrammers, Apache-2.0).

**Gesehen und so belassen, nur quer:** Mit offener Tastatur ist unter dem Suchfeld kein Platz, die Treffer sieht man erst danach (auf „Regionen“ ebenso).
Die Karte eines Kreises füllt die ganze Höhe und verdeckt den Kreis zum Teil.

**Nicht geprüft:** Android 10; Englisch mit 200 % Schrift. Einmal öffnete „Ort suchen“ nach dem Schließen einer Karte nicht; in vier weiteren
Versuchen ließ sich das nicht nachstellen, die Ursache ist offen.

**Mit Plate Quest geteilte Datei, hier ergänzt:** `Controls` (`InfoTool`).

### 15a, 29.12.2026

**Gelaufen:** `test` (Kern 498, Python 47, 0 Fehler; `check_ui` 1), `lint`. Emulator Android 14. Befund vorher nachgestellt: Blatt offen, gedreht, weg.

- **Einstellungen** auf allen drei Reitern; auf „Aufnehmen“ und „Fortschritt“ an genau derselben Stelle, Teilen ist weiter der letzte Knopf.
- **Drehen, hin und zurück:** offen bleiben Erklärung, „Standort ist ausgeschaltet“ (Karte und Aufnahme), Wegart abwählen, „Strecken speichern“ aus und
  „Neue Plakette“. Umgestellt: `InfoButton`, `InfoChip`, `MapPage.dialog`, `RecordPage.dialog`, `SaveTracksToggle.asking`, `KindToggles.asking`,
  `ReachedDialog.due`. Alle übrigen Dialoge hatten es schon oder liegen in `PathQuestApp`.
- **Nicht umgestellt:** die Karten unten auf der Karte (angetippter Weg oder Kreis). Sie sind kein Dialog und sind nach dem Drehen zu, wie bisher.
- **Seitenleiste ab 600 dp** (`WideWidth`): angesehen bei 411, 600, 700 und 914 dp, bei 411, 600 und 914 dp auch mit 200 % Schrift; die Karte passt mit ihren Knöpfen.
- **Zurück-Geste:** in Hauptseiten, Einstellungen, Regionen, Strecken, Fortschritt und Gebieten. Bild auf halbem Weg, Loslassen, Abbrechen und
  „Animationen aus“ geprüft.
- **`build.sh release`:** Beide Abbrüche mit Attrappen geprüft. **Abweichung:** AGP 9.5.3 legt nur noch `mapping.prt` (6 MB) ab, nicht `mapping.txt`
  (59 MB, nur im Zwischenordner). `retrace` liefert mit beiden dasselbe Ergebnis, also liegt `path-quest-<version>.mapping.prt` in `dist/`.
- **Vorlagen:** `bug.md`, `idea.md` und statt „falsche Daten“ ein Verweis auf OpenStreetMap, wo Wege berichtigt werden.

**Nicht geprüft:** ein echter Release-Bau; die Vorlagen auf GitHub (erst mit öffentlichem Repo); die Geste auf der Seite „Strecken“ und Zurück auf
Android 10.

**Mit Plate Quest geteilte Dateien, hier verbessert:** `Motion` (`rememberBackSwipe`: federt nach dem Loslassen zurück, statt zu springen), `Controls` (wie dort).
**Für Plate Quest:** Dessen `tools/build.sh` kopiert `mapping.txt`; mit AGP 9.5.3 ist das eine alte Datei von einem früheren Bau.

### 15g, 29.12.2026

**Gelaufen:** `tools/build.sh test` (Kern 498, Python 47, 0 Fehler; `check_ui` 1 wie bisher; 490 Texte in 2 Sprachen), `lint` ohne die bisherige Ausnahme.

**Android 14** (`LocalTransport`):
- Cloud: nichts. Gerät: genau `data` (20 Kreise, Summen, 1 Strecke, wartende Punkte) und `settings.xml`.
- Nach Deinstallieren, Installieren und `bmgr restore`: keine Einführung; 1.491 km, Rang, 26 Plaketten, 70 Aufnahmen und Streckenliste wie vorher.
- Offene Aufnahme: ausgewertet, nicht fortsetzbar. Nach „Alle laden“ und „Behalten“ 1.487 km und 71 Aufnahmen, wie im Ausgangsbestand.
- „Alle laden“ lädt auch, worauf Punkte warten; der selbst gelöschte Kreis kommt nicht wieder.
- „Automatisch laden“ an: ohne Netz nur der Hinweis, mit Netz 19 Kreise von selbst.
- Automatische Aufnahme meldet das fehlende Recht mit „Beheben“; das Rang-Symbol wechselt nach dem Verlassen der App.
- Karte und „Regionen“ auf Englisch bei 200 % Schrift.

**Android 10:** Cloud: nichts. Gegenprobe ohne die Bedingung: genau `data` und `settings.xml`; mit ihr erkennt Android sie als Geräteübertragung.
Einspielen eines Backups in die leere App: 1.487 km, danach der Hinweis mit 20 Kreisen.

**Dabei gefunden und behoben:** `needed()` nannte auch Kreise anderer Länder und hätte das Laden angehalten. Der Hinweis auf der Karte schaltete sich
beim Seitenwechsel selbst ab.

**Nicht geprüft:** zwei echte Geräte; die Geräteübertragung auf Android 10 und 11 (der Testdienst kennt sie dort nicht); Android 11 bis 13, 15 und 16;
die Kachel nach einem Umzug (nur im Code: Sie zeigt allein, ob gerade aufgenommen wird).

**Mit Plate Quest geteilte Dateien:** keine geändert. **Offene Fragen:** keine.
