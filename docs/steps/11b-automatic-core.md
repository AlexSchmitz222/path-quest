<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Paket 11b: Automatisch aufnehmen, die Regeln (`core/`)

**Modell:** Opus 5.6, Effort high. **Vorher nötig:** 11a. **Danach:** 11c (Dienst, Rechte, Oberfläche). **Lies nur** diese Datei,
`CLAUDE.md`, `docs/api.md`, `Recorder.kt`, `RecordingSession.kt`, `Collector.kt`, `Matcher.kt`, `Tracks.kt`, `UserData.kt`,
`UserDataJson.kt`, `RoadBook.kt` (nur `wait` und das Abgleichen wartender Teile), `MatchReport.kt` und die Tests dazu.

## Ziel
Eine automatische Aufnahme weiß selbst, ob wirklich jemand unterwegs ist, womit, und wann Schluss ist. Alles ohne Android und mit
Tests. Aufnahmen von Hand verhalten sich genau wie vorher.

## Teil 1: Bereitschaft (`AutoStart.kt`)

```kotlin
/** WAITING: receiver off, the motion sensor wakes it. PROBING: looks whether somebody really travels. HELD: not now. */
enum class StandbyPhase { WAITING, PROBING, HELD }

/** Decides when an automatic recording begins. Knows no clock, like [Recorder]. */
class AutoStart {
    val phase: StandbyPhase
    fun moved(now: Long)                             // the motion sensor
    fun add(point: TrackPoint): List<TrackPoint>?    // the points so far once somebody travels: they begin the recording
    fun check(now: Long);  fun nextCheck(): Long
    fun hold(now: Long)                              // the user stopped or discarded a recording
}
```
Startwerte als Konstanten an einer Stelle. Sie sind geschätzt, auf einem Handy zu prüfen:
- **Unterwegs** ist, wer sich in `PROBING` mindestens 200 m vom ersten brauchbaren Punkt entfernt hat, bestätigt durch zwei Punkte
  hintereinander (Ungenauigkeit höchstens 50 m). Ein einzelner Ausreißer startet nichts.
- **Suche erfolglos:** nach 5 min, ohne jeden Punkt schon nach 2 min, zurück nach `WAITING`. Dann ruht der Sensor 2 min, bei jeder
  weiteren erfolglosen Suche doppelt so lange, höchstens 15 min; eine echte Fahrt setzt das zurück. Sonst sucht das Handy den
  ganzen Tag im Büro nach Satelliten.
- **Nach „Stopp“ oder „Verwerfen“ von Hand** (`hold`): `HELD`, bis der Sensor 20 min lang nichts gemeldet hat; jede Bewegung
  verlängert. Sonst begänne mitten in derselben Fahrt sofort die nächste Aufnahme. Den Standort braucht es dafür nicht.
- Punkte der Suche liegen nur im Arbeitsspeicher und verschwinden, wenn nichts daraus wird.

## Teil 2: Ende
`Recorder` bekommt `automatic: Boolean`. Automatisch heißt: Statt `PAUSED` gleich `ENDED`, also nach 20 min Stillstand oder 30 min ohne
jeden Punkt. Die Bereitschaft weckt danach wieder. Im Tunnel (12 min) läuft sie weiter wie bisher.

## Teil 3: Fortbewegungsart (`MovementGuess.kt`)
Bei einer automatischen Aufnahme wählt niemand die Art. Ein fester Wert ginge schief: Mit „zu Fuß“ verwirft `Tracks.clean` jeden Punkt
einer Autofahrt.
- Bestimmt wird **je Block** aus den ungefilterten Punkten: Tempo über mindestens 30 s, oberes Viertel statt Höchstwert (Ampeln,
  Ausreißer). Startwerte: bis 9 km/h zu Fuß, bis 32 km/h Fahrrad, darüber Auto oder Bahn. Zwischen den Blöcken wechselt die Art erst, wenn
  der neue Block klar darüber oder darunter liegt; ein Auto im Stau bleibt ein Auto.
- **Auto oder Bahn:** beide Netze abgleichen, die Art gewinnt, deren gefundene Linie besser zu den Punkten passt; bei Gleichstand die
  des Blocks davor, sonst Auto.
- Wechselt die Art mitten im Block (vom Fußweg ins Auto), den Block dort teilen, mit einem gemeinsamen Punkt.
- **Ohne Wegedaten** lässt sich Auto und Bahn nicht unterscheiden: `Waiting.movement` darf dann fehlen (`null`), entschieden wird beim
  späteren Abgleich. Alte Dateien haben das Feld immer und bleiben lesbar (Test mit festem alten Text).
- `OpenRecording` bekommt `automatic` (fehlt es: `false`). `Pending` und die gesammelten Stücke bleiben ohne Art. Eine gespeicherte
  Strecke trägt die Art mit den meisten Metern.
- `RecordingSession.start` nimmt `movement: Movement?`, `null` heißt automatisch; dazu `points`, die ersten aus der Suche.

**Messen** wie in `MatchReport`, simuliert, alle vier Arten, normaler und schlechter Empfang, dazu gemischte Wege (zu Fuß → Bahn → zu Fuß,
zu Fuß → Auto). Ziel gegenüber der von Hand gewählten Art: höchstens 3 Prozentpunkte weniger gefunden, höchstens 1 Prozentpunkt mehr
falsch. Wird es verfehlt, die Zahlen nennen und **nachfragen**, nicht das Ziel senken. Ergebnis nach `docs/plan.md` 5.2.

## Testfälle

| Test | Erwartet |
|---|---|
| Sensor meldet, dann Zittern um 30 m, 5 min | keine Aufnahme, `WAITING`, Sensor ruht 2 min, beim nächsten Mal 4 |
| Sensor meldet, kein Punkt | nach 2 min `WAITING` |
| ein Ausreißer 500 m entfernt, danach wieder am Ort | keine Aufnahme |
| 200 m gelaufen / gefahren | Aufnahme; die Punkte der Suche stehen am Anfang, kein Meter doppelt |
| `hold`, danach alle 5 min eine Bewegung, 2 h | bleibt `HELD`; 20 min nach der letzten `WAITING` |
| automatisch, 19 / 21 min still | läuft / `ENDED`; von Hand weiter `PAUSED` |
| automatisch, 12 min Tunnel | läuft weiter |
| Auto mit 5 min Stau zwischen zwei Blöcken | bleibt Auto |
| parallel zur Bahnstrecke auf der Straße / im Zug daneben | Auto / Bahn |
| zu Fuß zum Auto, dann los | beide Teile gesammelt |
| Absturz und `resume` einer automatischen | bleibt automatisch, nichts doppelt |
| wartender Teil ohne Art, Kreis wird geladen | Art bestimmt, Linien da |
| Aufnahme von Hand | alle bisherigen Tests unverändert grün |

## Fertig wenn
`tools/build.sh test` grün, jede Zeile hat einen Test, Messwerte stehen im Plan. `docs/api.md`, `docs/STATUS.md`. Nicht committen.
