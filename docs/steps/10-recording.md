<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Paket 10: Aufnahme (`core/` und Dienst)

**Modell:** Sonnet 5.6, Effort high. **Vorher nötig:** 9. **Danach:** Review mit Opus (Dienst, Rechte, Datenschutz, Akku). **Lies
nur** diese Datei, `CLAUDE.md`, `docs/api.md`, `Tracks.kt`, `Collector.kt`, `RoadBook.kt`, `DataStore.kt`, `UserDataJson.kt`,
`LocationAccess.kt`, `StorageFixture.kt`, `RoadFixture.kt`.

## Ziel
Eine Aufnahme sammelt Wege mit ausgeschaltetem Bildschirm, spart Akku im Stillstand, übersteht einen Absturz und hinterlässt eine
vorgemerkte Aufnahme. Alle Regeln stehen in `core/` und sind getestet; der Dienst verbindet nur Satellitenempfang,
Bewegungssensor, Wecker und Benachrichtigung. Die Seite dazu ist Paket 11.

## Dateien
- **`core/`:** `Recorder.kt` (Zeit und Stillstand), `RecordingSession.kt` (Abgleich und Speichern), `OpenRecording` in
  `UserData.kt`, `DataStore`, `UserDataJson`, Tests.
- **`app/`:** `RecordingService.kt`, `RecordingState.kt`, Manifest, `RouteQuestApp.kt`.

## Teil 1: `core/Recorder.kt`

```kotlin
/** RESTING: standing still, one position a minute. PAUSED: receiver off, the motion sensor wakes it. ENDED: nobody moved for 2 hours. */
enum class RecordingPhase { RUNNING, RESTING, PAUSED, ENDED }

/** Points ready for matching, cleaned. [last]: time of the newest one. */
class Block(val segments: List<Segment>, val last: Long)

/**
 * Decides when to measure and cuts the points into blocks. It knows no clock: every time comes in as milliseconds of one clock that
 * never jumps. Without reception nobody is standing still: only points can say so.
 */
class Recorder(val movement: Movement, private val zone: ZoneId, private val canWake: Boolean) {
    val phase: RecordingPhase
    val meters: Double;  val seconds: Long           // seconds: from the first to the last point, without pauses
    val speed: Double?                               // m/s over about the last 10 s, null at rest
    val night: Boolean
    val points: List<TrackPoint>                     // of the open block
    fun add(point: TrackPoint): Block?
    fun moved(now: Long)                             // the motion sensor
    fun check(now: Long)                             // when the time of nextCheck has come
    fun nextCheck(): Long
    fun finish(): Block?
    fun restore(meters: Double, seconds: Long, night: Boolean, countedUntil: Long, points: List<TrackPoint>)
}
```

**Stillstand**
- `anchor`: der Punkt, von dem aus zuletzt Bewegung erkannt wurde, `movedAt` seine Zeit. Ein neuer Punkt, der mehr als
  `max(40 m, seine Ungenauigkeit)` entfernt ist, wird neuer Anker. Punkte mit einer Ungenauigkeit über 50 m zählen hier und in den
  Blöcken nicht, gelten aber als Empfang (`heardAt`). Bis 200 m Ungenauigkeit bestätigen sie Stillstand, wenn der Anker innerhalb
  ihrer Ungenauigkeit liegt; sonst liefe der Empfänger in Gebäuden 2 h lang voll.
- `still = Zeit des Punkts − movedAt`. Ab 2 min `RESTING`, ab 20 min `PAUSED` (ohne Bewegungssensor, `canWake = false`, bleibt es
  bei `RESTING`). Bewegung: sofort `RUNNING`.
- **Kein Empfang ist kein Stillstand:** Ohne Punkte ändert sich die Phase nicht. Erst nach **30 min ohne jeden Punkt**
  (Tiefgarage) wird es `PAUSED`; der längste S-Bahn-Tunnel liegt bei 12 min, und bei der Bahn füllt der Abgleich höchstens 20 min.
  In Bewegung weckt der Sensor die Aufnahme ohnehin wieder. **Nach dem Wecken** sind es nur 5 min, bis der erste Punkt kommt.
- **Ende:** 2 h ohne einen Punkt, der Bewegung zeigt (`now − travelledAt`), egal ob mit oder ohne Empfang. `moved(now)` weckt nur:
  `RUNNING`, `movedAt = now`, `heardAt = now`. Das Ende verschiebt es nicht, sonst hielten ein paar Schritte zu Hause eine
  vergessene Aufnahme für immer am Leben. Folge: Auch eine Fahrt ganz ohne Empfang endet nach 2 h.
- `check(now)` prüft beide Fristen. `nextCheck()` = die frühere von `heardAt + 30 min` (5 min, siehe oben; nur, solange nicht
  `PAUSED`) und `travelledAt + 2 h`.
- `cannotWake()`: Der Sensor ließ sich nicht einschalten, aus `PAUSED` wird `RESTING`.

**Ruhepunkte:** In `RESTING` kommen Punkte nicht in den Block, sonst sammelt das Zittern beim Kaffeetrinken Wege daneben. Der
jeweils letzte wird gehalten und beim Losfahren **vor** dem ersten bewegten Punkt eingefügt. Nach `PAUSED` bekommt er die Zeit aus
`moved(now)`: Bis dahin war man noch dort. So fehlt der Anfang der Weiterfahrt nicht. Gibt es keinen gehaltenen Punkt (Pause wegen
fehlenden Empfangs), wird nichts eingefügt.

**Blöcke**
- Ein Block ist fertig, wenn ein Punkt ankommt und der erste des Blocks mindestens 5 min älter ist. Er enthält diesen Punkt. Er
  endet also immer an einem Punkt und **nie in einer Empfangslücke**.
- Der nächste beginnt mit allen Punkten der letzten 60 s, mindestens mit dem letzten. So steht der Punkt vor einem Tunnel immer im
  selben Block wie der danach.
- `segments = Tracks.clean(listOf(punkte), movement)`. `finish()` liefert den Rest, `null` ohne brauchbare Punkte.
- `meters`: Abstände der bereinigten Punktepaare, deren zweiter Punkt nach `countedUntil` liegt (Ende des vorigen Blocks); die
  Überlappung zählt also einmal. Dazu der offene Block, ebenso gerechnet.
- `night`: ein Punkt eines Blocks zwischen 0:00 und 4:59 Ortszeit (`zone`).

## Teil 2: Speichern (`UserData.kt`, `DataStore.kt`, `UserDataJson.kt`)

```kotlin
/**
 * A recording that is running or was interrupted. The only file with times of day besides saved tracks; it is deleted when the
 * recording ends. [inside], [outside]: see [Found].
 */
data class OpenRecording(
    val number: Long, val movement: Movement, val epochDay: Long, val savedMillis: Long,
    val meters: Double, val seconds: Long, val night: Boolean, val inside: Boolean, val outside: Boolean,
    val lines: Map<String, Set<Line>>, val track: List<Segment>?, val countedUntil: Long, val points: List<TrackPoint>,
)
// DataStore
fun openRecording(): OpenRecording?;  fun saveOpenRecording(open: OpenRecording);  fun deleteOpenRecording()
```
Datei `recording.json`, Aufbau wie die anderen (`version`, `UserDataJson`), mit einem Test, der einen festen alten Text liest.
`nextRecording()` berücksichtigt auch ihre Nummer. `track` nur, wenn Strecken gespeichert werden, sonst `null`.

## Teil 3: `core/RecordingSession.kt`

```kotlin
/** What [finish] leaves behind: a pending recording, or nothing because nobody moved. */
enum class RecordingResult { PENDING, TOO_SHORT }

/** Connects positions, matching and storage. Everything on one thread that is not the main thread. */
class RecordingSession private constructor(…) {
    val recorder: Recorder
    fun add(point: TrackPoint);  fun moved(now: Long);  fun check(now: Long)
    fun save(nowMillis: Long)
    fun finish(nowMillis: Long): RecordingResult
    companion object {
        fun start(store, book, districts, library, kinds, movement, saveTrack: Boolean, zone, canWake, today: Long): RecordingSession
        /** Goes on with the interrupted one; null without one. */
        fun resume(store, book, districts, library, kinds, saveTrack: Boolean, zone, canWake): RecordingSession?
    }
}
```
- `start`: `book.keep()` (die vorige gilt als behalten), dann `store.nextRecording()`, sofort speichern. Ein `Collector` für die
  ganze Aufnahme.
- Je Block: alle Segmente abgleichen, `lines`, `inside` und `outside` addieren, `found.waiting` **sofort** mit
  `book.wait(nummer, …, startMillis = Zeit des ersten Punkts im Block, …)` ablegen, dann `save`. So gelten Fristen und „Verwerfen“
  auch nach einem Absturz. Danach sind die Punkte des Blocks weg, außer Überlappung und `track`.
- `save` außerdem beim Wechsel nach `RESTING` und `PAUSED`. Ein Absturz kostet also höchstens die letzten 5 min.
- `finish`: letzten Block abgleichen. Unter 100 m und ohne Linien und ohne wartende Teile dieser Aufnahme: alles löschen,
  `TOO_SHORT`. Sonst, bei `track`, `store.saveTrack` (Name `null`, neue `UUID`), dann
  `store.setPending(Pending(nummer, nowMillis, RecordingSummary(meters, epochDay, night, border = inside && outside), lines, trackId))`,
  **zuletzt** `deleteOpenRecording()`.
- `resume`: Trägt die vorgemerkte Aufnahme schon dieselbe Nummer (Absturz genau dazwischen), `deleteOpenRecording()` und `null`.
  Eine Unterbrechung bis `maxGap` schließt der Abgleich wie jede Lücke, nach einer längeren beginnt von selbst ein neues Segment.

## Teil 4: Dienst (`app/`)
- **Manifest:** `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION`, `POST_NOTIFICATIONS`;
  `<service android:name=".RecordingService" android:exported="false" android:foregroundServiceType="location" />`. **Kein**
  `ACCESS_BACKGROUND_LOCATION`, kein `WAKE_LOCK`, kein Recht für genaue Wecker. Kommentar: Die Aufnahme beginnt nur bei sichtbarer
  App.
- `RecordingService.start(context, resume = false)` und `stop(context)`. `onStartCommand` ruft sofort
  `ServiceCompat.startForeground(…, FOREGROUND_SERVICE_TYPE_LOCATION)` und gibt `START_NOT_STICKY` zurück: Android dürfte einen
  Dienst mit Standort nicht selbst neu starten. `SecurityException` oder `ForegroundServiceStartNotAllowedException`: beenden,
  `RecordingState.problem` setzen, nie abstürzen.
- **Uhr:** `now() = startMillis + SystemClock.elapsedRealtime() − startElapsed`, Punkte mit `location.elapsedRealtimeNanos` auf
  derselben Uhr. So stört eine verstellte Uhr nicht. `startMillis` ist `System.currentTimeMillis()`, beim Fortsetzen mindestens
  die Zeit des letzten gespeicherten Punkts + 1 s, sonst würde `Tracks.clean` die neuen Punkte verwerfen.
- **Ein Faden** (`Executors.newSingleThreadExecutor()`) für `RecordingSession`, auch als `Executor` für die Standortmeldungen.
- **Empfang:** `LocationManagerCompat.requestLocationUpdates` mit `GPS_PROVIDER`. Abstand: `RUNNING`
  `settings.accuracy.seconds(movement)`, `RESTING` 60 s, `PAUSED` abgemeldet. `setMaxUpdateDelayMillis`: 0, solange die Seite
  „Aufnehmen“ sichtbar ist (`RecordingState.watched`), sonst 30 s; bei Änderung neu anmelden. Ab Android 12 darf das Gerät dann
  bündeln und dazwischen schlafen. Manche Geräte liefern dabei gar nichts: `Batching` (`core/`) beendet das Bündeln nach 90 s
  Stille für den Rest der Aufnahme, außer es kam schon einmal ein Bündel an. Vor „Stopp“ holt `requestFlush` das letzte Bündel.
- **Sensor:** `TYPE_SIGNIFICANT_MOTION`, `requestTriggerSensor`, nach jedem Auslösen neu anfordern, nur in `PAUSED` aktiv. Fehlt
  er, `canWake = false`.
- **Wecker:** `AlarmManager.setAndAllowWhileIdle(ELAPSED_REALTIME_WAKEUP, …)` auf `nextCheck()`, erst nach dem Auslösen neu
  stellen, nicht bei jedem Punkt. Kommt als `Intent` an den Dienst.
- **Ende von selbst** (`ENDED`): wie Stopp, dazu eine normale Benachrichtigung `recording_ended`.
- **Benachrichtigung:** Kanal `recording` (`IMPORTANCE_LOW`, kein Ton), laufend, `setUsesChronometer`, Symbol
  `ic_map_marker_path`, Titel nach Phase, Text Fortbewegungsart, Knopf „Stopp“, Tippen öffnet `AppActivity`. Nur bei Phasenwechsel
  und Empfang aus/an erneuern. **Keine Orte, keine Kilometer.** Texte über `inAppLanguage()`. Ohne das Recht läuft die Aufnahme
  trotzdem.
- Nach „Stopp“ in der Benachrichtigung bei geschlossener App: Benachrichtigung `recording_done`, Tippen öffnet die Seite
  „Aufnehmen“. Aus dem Dienst nie Konfetti, Ton oder Vibration und **nie Wegedaten laden**.
- `onProviderDisabled` / `Enabled`: Titel `recording_no_location` bzw. wieder normal; die Aufnahme läuft weiter. `onDestroy` ohne
  Stopp: `session.save`.
- Wird das Standortrecht während der Aufnahme entzogen, beendet Android den Prozess; dann greift „unterbrochen“.

```kotlin
/** What the pages see of the recording; Compose state, one instance in RouteQuestApp. */
class RecordingState {
    val active: Boolean;  val phase: RecordingPhase;  val movement: Movement?;  val meters: Double;  val seconds: Long;  val speed: Double?
    val reception: Boolean      // a point in the last 30 s (RUNNING)
    val problem: RecordingProblem?;  val result: RecordingResult?      // of the last one, until the page has shown it
    var watched: Boolean
}
enum class RecordingProblem { NOT_ALLOWED, FAILED }
```
`RoadLoader.automatic()` tut nichts, solange `recording.active`. `RouteQuestApp.opened()`: Solange `active`, kein `book.open` (es
würde wartende Punkte der laufenden Aufnahme zuordnen).

## Texte

| Schlüssel | en | de |
|---|---|---|
| `recording_channel` | Running recording | Laufende Aufnahme |
| `recording_running` | Recording | Aufnahme läuft |
| `recording_resting` | Recording, standing still | Aufnahme läuft, Stillstand |
| `recording_paused` | Paused until you move on | Pausiert, bis es weitergeht |
| `recording_no_location` | Location is switched off | Standort ist ausgeschaltet |
| `recording_stop` | Stop | Stopp |
| `recording_ended` | Recording ended, because you did not move for 2 hours. | Aufnahme beendet, weil du 2 Stunden nicht unterwegs warst. |
| `recording_done` | Recording finished. Tap to see what is new. | Aufnahme fertig. Tippe, um zu sehen, was neu ist. |

## Testfälle

| Test (`RecorderTest`) | Erwartet |
|---|---|
| gleichmäßige Fahrt, 1 Punkt je 10 s, 11 min | 2 Blöcke, Überlappung 60 s, `finish` liefert den Rest, `meters` = ganze Strecke ± 0,1 % |
| 1:50 min / 2:10 min auf der Stelle (Zittern 15 m) | `RUNNING` / `RESTING` |
| 19 / 21 min still, mit und ohne `canWake` | `RESTING` / `PAUSED` bzw. `RESTING` |
| 25 min still in einem Café, dann weiter | keine Ruhepunkte in den Blöcken außer dem letzten vor der Weiterfahrt; `meters` ohne Zittern |
| `PAUSED`, `moved`, erster Punkt 200 m entfernt nach 40 s | alter Ort und neuer Punkt im selben Segment |
| Bahn: 12 min ohne Punkt, `check` dazwischen | bleibt `RUNNING`; Punkt vor und nach dem Tunnel im selben Block und Segment |
| dieselbe Lücke genau an einer Blockgrenze | ebenso |
| 31 min ohne Punkt / 2 h ohne Bewegung, mit und ohne Punkte | `PAUSED` / `ENDED` |
| langsam zu Fuß, 1 km/h | bleibt `RUNNING` oder kommt aus `RESTING` wieder heraus, kein Meter fehlt um mehr als 5 % |
| Punkte mit 80 m Ungenauigkeit im Tunnel | kein Anker, kein Blockpunkt, aber kein „ohne Empfang“ |
| 23:58 bis 0:01 / 4:59 / 5:01 | `night` ja / ja / nein |
| `nextCheck` nach Punkten, in `PAUSED` | 30 min bzw. 2 h |

| Test (`RecordingSessionTest`) | Erwartet |
|---|---|
| Weg durch geladene Straßen (`RoadFixture`), 12 min | `PENDING`, Linien wie `Collector` auf der ganzen Spur, `recording.json` weg |
| Absturz nach dem ersten Block (neue Instanz, `resume`), dann zu Ende | alle Linien, `meters` nicht doppelt, eine Aufnahme |
| Absturz zwischen `setPending` und Löschen | `resume` `null`, eine Aufnahme |
| halb in einem nicht geladenen Kreis | wartende Teile mit der Nummer der Aufnahme; `discard` entfernt sie |
| 40 m gelaufen, nichts gesammelt | `TOO_SHORT`, Ordner leer |
| Grenze: innen und außen in verschiedenen Blöcken | `border` |
| `saveTrack` aus / an | keine Datei in `tracks/`, `track` `null` / eine Strecke mit allen Punkten, ohne Überlappung doppelt |
| Start, während eine vorgemerkte liegt | die alte ist behalten |

## Im Emulator ansehen
Vorläufig zwei Knöpfe in der Design-Galerie: „Start recording“, „Stop recording“ (in 11 wieder entfernen). GPX aus `journeyGpx`
(zu Fuß, 1 500 m, 5 s), `tools/emu.sh gps DATEI 3`; die Fahrt muss auch beschleunigt unter `movement.maxSpeed` bleiben (zu Fuß
höchstens 3-fach, Auto höchstens 2-fach).
1. Aufnahme mit ausgeschaltetem Bildschirm (`tools/emu.sh adb shell input keyevent POWER`), danach Wege auf der Karte und mit der
   Ausgabe von `journeyGpx` vergleichen. 2. Mitten darin
`tools/emu.sh adb shell am kill` bzw. `am crash`, neu öffnen: `recording.json` ist da. 3. 3 min ohne Bewegung: „Stillstand“,
`dumpsys location` zeigt 60 s Abstand. 4. „Stopp“ in der Benachrichtigung.
5. Benachrichtigungen und Standort verweigern, Standort während der Aufnahme aus- und einschalten. 6. `tools/emu.sh log`: keine
   Koordinaten.
Nicht prüfbar und so melden: Akkuverbrauch, Bündelung, Bewegungssensor, echter Empfang.

## Fertig wenn
`tools/build.sh test` und `lint` grün, beide Tabellen abgedeckt, Emulatorliste angesehen. `docs/api.md`, `docs/STATUS.md`
(nächster Schritt: Review mit Opus, dann 11; `emu.sh gps` aus „Noch nicht geprüft“ streichen), `CHANGELOG.md`. Nicht committen.
