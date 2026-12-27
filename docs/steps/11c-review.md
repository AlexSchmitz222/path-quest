<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Review nach 11c: offene Punkte aus 11b

**Modell:** Opus, Effort xhigh, zusammen mit dem Review von 11c (Dienst, Rechte, Datenschutz, Akku).
**Stand:** Commit `781fe80`. Jeden Punkt bewerten und dem Inhaber sagen, was sich zu ändern lohnt; erst dann ändern.
**Lies dazu** `MovementGuess.kt`, `AutoStart.kt`, `Recorder.kt`, `RecordingSession.kt`, `RoadBook.kt` (`match`, `collectWaiting`),
`GuessReport.kt` und die Messwerte in `docs/plan.md` 5.2.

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
