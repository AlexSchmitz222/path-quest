<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Review nach 11c: Dienst und Schalter, offene Punkte aus 11b

**Modell:** Opus, Effort xhigh, zusammen mit dem Review von 11c (Dienst, Rechte, Datenschutz, Akku).
**Stand:** 11b ist Commit `781fe80`, 11c der Commit „Add automatic recording“. Jeden Punkt (A bis N, 1 bis 11) bewerten und dem Inhaber sagen, was sich zu ändern lohnt; erst dann ändern.
**Lies dazu** `MovementGuess.kt`, `AutoStart.kt`, `Recorder.kt`, `RecordingSession.kt`, `RoadBook.kt` (`match`, `collectWaiting`),
`GuessReport.kt` und die Messwerte in `docs/plan.md` 5.2.

## 11c: ansehen
Dienst, Rechte, Datenschutz, Akku. Dateien: `RecordingService.kt`, `AutoRecordToggle.kt`, `LocationAccess.kt`, `StandbyReceiver.kt`,
`PathQuestApp.kt`, `MainScreen.kt` und das Manifest; alles Weitere zeigt der Diff zu `b03babe`.

### Mit dem Inhaber zu klären
Dem Inhaber genannt, von ihm noch nicht entschieden.

- **A. „Eine laufende Aufnahme geht zu Ende“** ist so gelesen: Ausschalten beendet eine automatische sofort, eine von Hand läuft weiter.
  Gemeint sein könnte auch: Die automatische läuft noch bis zu ihrem Ende.
- **B. Zwei Texte mehr:** `auto_needs_location` und `auto_needs_notifications` (der Satz vor der Frage stand nicht in der Tabelle).
- **C. `location_needed_text`** sagt noch „only used while the map is open or a recording runs“. Die Suche ist beides nicht.
- **D. Wegedaten:** `MainScreen` ruft nach einer Aufnahme `app.opened()` nur noch, wenn die App sichtbar ist. Das ändert auch die
  Aufnahme von Hand: Wird sie im Hintergrund gestoppt, lädt und ordnet die App erst beim nächsten Öffnen.
- **E. Zusätzlich:** `PretendMoveReceiver` (nur Debug, nur für die Shell) und `tools/emu.sh move`, weil sich sonst nach einem Neustart
  nichts auslösen lässt.

### Mögliche Schwächen
- **F. „Verwerfen“ bei Speicherfehler:** Scheitert `finish`, bleibt die offene Aufnahme liegen und wird später beendet, also behalten
  statt verworfen.
- **G. Fehlermeldung ohne Anlass:** `fail()` setzt `problem = FAILED` auch bei einem automatischen Start; die Seite sagt dann beim
  nächsten Öffnen, die Aufnahme habe nicht gestartet werden können.
- **H. Ohne Wakelock:** `onTrigger` gibt die Arbeit an den Faden des Dienstes. Schläft das Gerät dazwischen ein, beginnt die Suche spät.
- **I. `hold` nur im Speicher:** Beendet Android den Dienst nach „Stopp“ (oder wird aus- und eingeschaltet), kann dieselbe Fahrt
  gleich die nächste Aufnahme beginnen.
- **J. Liegengebliebene automatische Aufnahme:** Findet die Suche eine, beginnt diesmal nichts; die Bereitschaft beendet sie erst dann.
- **K. Von Hand unterbrochen und nie geöffnet:** Es startet nichts mehr von selbst, bis die App wieder offen war (so verlangt, aber
  niemand merkt es).
- **L. Gesperrter Kanal** `recording_started`: Die Bereitschaft und ihre Benachrichtigung bleiben bis zum nächsten Auslösen oder Öffnen.
- **M. Kanal `standby`:** `MIN` angefragt, Android macht daraus `LOW` (Vordergrunddienst).
- **N. Jeder Eintritt in die Bereitschaft** versucht eine liegengebliebene automatische Aufnahme zu beenden, bei einem Speicherfehler
  also immer wieder mit Meldung.

### Im Emulator nicht ausprobiert
- Ausschalten **während** einer automatischen Aufnahme: Noch führt kein Bedienelement dorthin (der Schalter ist dann verdeckt, die
  Benachrichtigung der Bereitschaft ersetzt). Erst die Einstellungen (13) zeigen ihn.
- Ende nach 20 min **Stillstand** im Dienst: nur `RecorderTest`. Im Emulator (Android 17) liefert die gebündelte Anfrage im
  Hintergrund keine Positionen (6 Punkte, danach nichts, `Batching` blieb beim Bündeln), so dass kein Stillstand gesehen wird. Die
  Aufnahme endete erst nach rund 32 min über „30 min ohne Punkt“: `pending` gespeichert, „Aufnahme fertig“, zurück in die
  Bereitschaft, Empfänger aus. Dieser Weg im Dienst ist damit gesehen. Zu prüfen: Was passiert so auf einem Handy?
- Von Hand unterbrochene Aufnahme, während Bewegung gemeldet wird; Start von Hand während einer Suche; Benachrichtigungen der ganzen
  App gesperrt; Rechte über die Systemeinstellungen entzogen (nur `pm revoke`).
- Hartes Beenden und Darüber-Installieren nur auf Android 14.
- Die letzte Änderung (`publish` setzt `automatic`, für „Fortsetzen“ einer automatischen) ist nur gebaut und getestet.
- Logs: Angesehen wurden nur Fehler (`tools/emu.sh log`); dass Warnungen keine Orte enthalten, ist nur am Code geprüft.

## Abweichungen vom Paket 11b
Alle umgesetzt und dem Inhaber genannt, aber nicht einzeln von ihm entschieden.

1. **Fahrrad bis 24 statt 32 km/h** (`BIKE_SPEED`). Mit 32 galten Autos und Straßenbahnen in München oft als Fahrrad. Simulierte
   Räder fahren aber nur 13 bis 25 km/h; schnelle Räder (E-Bike, Rennrad, bergab) kamen nie vor. Zwischen 24 und 31 km/h zählt ohne
   Vorwissen zuerst „Auto“. *Frage:* Gelten schnelle Radfahrer zu oft als Auto, vor allem auf Straßen, wo beide Netze gleich passen?
2. **Straßen müssen 5 m besser passen als Schienen** (`ROAD_METERS`, `doubt`), statt „bei Gleichstand die Art davor, sonst Auto“. Grund:
   Wer Auto oder Rad fuhr, passte in 99 % der Blöcke mindestens 6 m schlechter auf Schienen; wer Bahn fuhr, passte in der Hälfte der
   Blöcke höchstens 5 m schlechter auf Straßen. *Preis:* Ein Auto, das genau auf Straßenbahngleisen losfährt, gilt als Bahn. War es
   vorher sicher als Auto erkannt, bleibt es eins. *Frage:* Reicht das, oder braucht es ein weiteres Merkmal (Haltestellen, Abbiegen)?
3. **200 m ab den ersten zwei Punkten** (`AutoStart.travelled`), nicht nur ab dem ersten: Auch der erste kann der Ausreißer sein.
   *Preis:* mindestens vier Punkte, bei schneller Fahrt also etwas später. Verloren geht nichts, die Punkte der Suche kommen mit.
4. **Zusätzliches gespeichertes Feld `metersBy`** in `OpenRecording` (Meter je Art), sonst wüsste eine Strecke nach einem Absturz ihre
   Hauptart nicht. Keine Zeiten, keine Orte; die Datei verschwindet mit dem Ende der Aufnahme. Fehlt es, bleibt die Datei lesbar.

## Grenzen
5. **Umstieg:** Das Wegstück, auf dem jemand ein- oder aussteigt, kann fehlen (rund 50 m): Keiner der beiden Teile deckt 80 % davon ab.
   Die Grenze genauer zu setzen brachte in der Messung nichts und wurde wieder entfernt. Nicht versucht: die Teile um mehr als einen
   gemeinsamen Punkt überlappen lassen.
6. **Gespeicherte Strecke mit falscher Art:** Ohne Wegedaten trägt eine Zugfahrt „Auto“, auch wenn der spätere Abgleich richtig Schienen
   sammelt. Möglich: die Strecke beim Abgleich nachziehen (`RoadBook.match`), oder die Art in der App änderbar machen.
7. **Speicher:** Bis zu drei Wegenetze gleichzeitig (`Collectors.MAX_NETWORKS`), für München rund 60 MB statt höchstens 33, dazu die
   Wegedateien (22 MB). Am PC gemessen. *Frage:* Reicht das auf Geräten mit kleinem Heap, wenn eine Fahrt mehrere Kreise berührt?
8. **Rechenzeit:** Je schnellem Block werden mindestens zwei Netze verglichen. Am PC 1,5 bis 4 ms je Vergleich, dazu 0,1 bis 0,6 s für den Bau
   eines Netzes. Auf einem Handy ungemessen.

## Wie belastbar die Messung ist
9. **Nur Simulation**, und sie benutzt dieselben Wegedaten wie der Abgleich. Tempo, Ampeln und Wartezeiten sind angenommen; es gibt keine
   Halte der Bahn an Stationen, keinen Stau und keine Busse. Den Stau prüft nur ein Test in `MovementGuessTest`.
10. **Schwellen sind an der Simulation eingestellt.** Die Endmessung (42 Fälle, alle im Ziel) lief mit Zufallsfahrten, die beim Einstellen
    nicht vorkamen, aber in Kreisen, die vorkamen. Frühere Stände verfehlten das Ziel in Stichproben von 60 bis 150 Fahrten vereinzelt knapp,
    einmal nachweislich durch eine einzige Fahrt. Knappster Wert am Ende: 0,8 Punkte mehr falsch bei erlaubtem 1.
11. **Echte Fahrten fehlen.** Am meisten sagen: Straßenbahn im Straßenverkehr, S-Bahn mit Tunnel, Stau, Auto auf Straßenbahngleisen, schnelles
    Fahrrad, Bus, Joggen. Die Werte in `AutoStart` (200 m, 5 min, 2 min Ruhe, 20 min nach „Stopp“) sind reine Schätzung.

**Neu messen:** `./gradlew -q :core:guessReport -PreportArgs="$HOME/.cache/path-quest/oby 09162 100"`; dahinter wahlweise Arten
(`walk+car,train`) und die erste Zufallszahl. Für einen fairen Vergleich vor und nach einer Änderung dieselbe nehmen, zum Schluss eine neue.

Danach: Ergebnis nach `docs/plan.md` 5.2, was entschieden ist nach `docs/STATUS.md`, diese Datei löschen, wenn nichts offen bleibt.
