<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Paket 6: Speicher (`core/`)

**Modell:** Sonnet 5.6, Effort medium. **Vorher nötig:** Pakete 1 und 5. **Lies nur** diese Datei, `CLAUDE.md`,
`docs/api.md` (Abschnitt `Json`), `Track.kt`, `RoadPiece.kt`, `Progress.kt` und
`Totals.kt`.

## Ziel
Alles, was die App dauerhaft speichert: lesen, atomar schreiben, vormerken, Fristen, Export und Import. Die Klasse
bekommt nur einen Ordner (`java.io.File`) und kennt kein Android, deshalb läuft alles als normaler Test.

## Datensparsamkeit (nicht aufweichen)
- Gesammelte Stücke **ohne** Zeit, Tag, Aufnahme oder Fortbewegungsart, beim Schreiben **sortiert**.
- Wartende Punkte nur mit Sekunden seit Beginn, nie mit Uhrzeit.
- Strecken werden nur geschrieben, wenn der Aufrufer das ausdrücklich tut (Schalter „Strecken speichern“).
- Keine Inhalte in Fehlermeldungen oder Logs, nur Dateinamen.

## Dateien
Im Paketordner von `core/`: `UserData.kt` (Datentypen), `UserDataJson.kt` (Umwandlung), `DataStore.kt` (Dateien),
`DataBundle.kt` (Export/Import); Tests `UserDataJsonTest.kt`, `DataStoreTest.kt`, `DataBundleTest.kt`; alter Stand unter
`core/src/test/resources/storage-v1/`. Erste Zeile SPDX (JSON-Dateien ohne), Kommentare englisch.

## Signaturen

```kotlin
// Line(kind, e5) already exists in RoadPiece.kt.

/** [done] is a cache, so that progress stays visible after the road data of the region was deleted. */
data class RegionData(val region: String, val lines: Set<Line>, val done: Map<String, AreaSum>)

data class State(val totals: Totals = Totals(), val stickers: Set<String> = emptySet(), val lastRecording: Long = 0)

/** The last recording until it is kept or discarded. [recording] is a plain counter. */
data class Pending(
    val recording: Long, val savedMillis: Long, val summary: RecordingSummary,
    val lines: Map<String, Set<Line>>, val trackId: String?,
)

/** Points that wait for the road data of [region]. */
data class Waiting(
    val id: String, val recording: Long, val region: String, val movement: Movement, val epochDay: Long,
    val segments: List<List<WaitingPoint>>,
)
data class WaitingPoint(val latE5: Int, val lonE5: Int, val seconds: Int, val accuracy: Int?)

/** A stored file is damaged or from a newer app. It is never overwritten or deleted because of that. */
class StorageException(val file: String, val newer: Boolean, cause: Throwable? = null) : Exception(…)

class DataStore(private val dir: File) {
    fun state(): State
    fun region(id: String): RegionData            // empty if there is no file
    fun regions(): List<String>                   // sorted
    fun addLines(region: String, lines: Set<Line>)
    fun removeLine(region: String, line: Line)
    /** The user no longer collects this kind and wants the lines gone; also clears it in [RegionData.done] and pending. */
    fun removeKind(kind: RoadKind)
    /** After new road data: the lines were matched again (package 4). */
    fun replaceRegion(data: RegionData)
    fun setDone(region: String, done: Map<String, AreaSum>)
    fun addStickers(ids: Set<String>)

    fun nextRecording(): Long
    fun pending(): Pending?
    fun setPending(pending: Pending)              // keeps an older pending one first
    fun keepPending()
    fun discardPending()

    fun waiting(): List<Waiting>
    fun addWaiting(waiting: Waiting)
    fun removeWaiting(id: String)

    fun tracks(): List<Track>
    fun saveTrack(track: Track)
    fun deleteTrack(id: String)
    fun deleteAllTracks()

    /** Keeps a pending recording after 24 hours, deletes waiting points after 30 days. */
    fun applyDeadlines(nowMillis: Long, today: Long)
}

object DataBundle {
    fun export(store: DataStore, includeTracks: Boolean): String
    fun import(store: DataStore, text: String)    // throws StorageException or JsonException, then nothing changed
}
```

## Dateien auf dem Gerät

Seit 6d mit Gzip gepackt, die Namen bleiben. Ungepacktes JSON wird weiter gelesen. Der Export (`DataBundle`) bleibt lesbares JSON.

| Datei | Inhalt |
|---|---|
| `state.json` | `{"version":1,"totals":{…},"stickers":[…],"lastRecording":7}` |
| `regions/<kreis>.json` | `{"version":1,"region":"09182","lines":{"street":[[4778100,1183400,…],…],"track":[],"path":[],"rail":[]},"done":{"09182132":[street,track,path,rail,streets]}}` |
| `pending.json` | `{"version":1,"recording":8,"savedMillis":…,"summary":{…},"lines":{"09182":{"street":[[…]],"track":[],"path":[],"rail":[]}},"trackId":null}` |
| `waiting/<id>.json` | `{"version":1,"id":…,"recording":8,"region":…,"movement":"walk","day":20812,"segments":[[[latE5,lonE5,sek,genau],…]]}` |
| `tracks/<id>.json` | `{"version":1,"id":…,"movement":…,"name":…,"segments":[[[lat,lon,millis,genau],…]]}` |

Feldnamen in JSON sind genau die Kotlin-Namen, Ausnahmen stehen in der Tabelle. Fehlende Werte sind `null`.
`Json.parse` liefert jede Zahl als `Double`: beim Lesen mit `toInt()`/`toLong()` umwandeln.

## Regeln

**Schreiben**
- In eine temporäre Datei im **selben** Ordner, dann `Files.move` mit `ATOMIC_MOVE` und `REPLACE_EXISTING`. Bei einem
  Fehler die temporäre Datei löschen und die Ausnahme weitergeben. Übrig gebliebene `*.tmp` beim Auflisten ignorieren.
- Alle öffentlichen Funktionen laufen in `synchronized(lock)`, weil Dienst und Oberfläche dieselbe Instanz nutzen.
- Wegarten mit `RoadKind.id` schreiben. `lines` je Art nach Zahlenfolge sortieren (erste Zahl, dann zweite und so weiter), Karten nach Schlüssel.
- `<kreis>` ist die Kennung einer Region: 5 Ziffern für Deutschland oder, für später, Länderkürzel und Kennung
  (`[0-9]{5}|[A-Z]{2}-[A-Za-z0-9-]{1,20}`, zum Beispiel `AT-704`). So bleibt ein neuerer Export lesbar. Jede andere `id` aus Buchstaben, Ziffern und `-`; sonst
  `IllegalArgumentException`. Kennungen aus einem Import dürfen nie aus dem Ordner herausführen.

**Lesen**
- Fehlt eine Datei: leerer Wert. Leere, kaputte oder unvollständige Datei: `StorageException(newer = false)`. `version`
  größer als 1: `StorageException(newer = true)`. In beiden Fällen bleibt die Datei, wie sie ist, und Änderungen daran
  scheitern mit derselben Ausnahme.
- Unbekannte Felder ignorieren. Fehlt in `lines` eine Wegart, ist sie leer.

**Vormerken**
- `nextRecording()` ist 1 + die größte Nummer aus `state.lastRecording`, `pending` und `waiting`.
- `keepPending()` in **genau dieser Reihenfolge**, damit nach einem Absturz ein zweiter Aufruf nichts doppelt zählt:
  1. Linien je Region hinzufügen (Vereinigung, mehrfach unschädlich).
  2. Nur wenn `pending.recording > state.lastRecording`: `totals.plus(summary)` und `lastRecording` setzen, in **einem**
     Schreibvorgang.
  3. `pending.json` löschen.
- `discardPending()` löscht zuerst die wartenden Punkte und die Strecke dieser Aufnahme, dann `pending.json`. Summen und
  Linien bleiben, wie sie sind.
- `setPending()` ruft vorher `keepPending()` auf, wenn schon etwas vorgemerkt ist.
- Ohne Vorgemerktes tun `keepPending()` und `discardPending()` nichts.
- `done` und Plaketten berechnet der Aufrufer nach dem Behalten neu und schreibt sie mit `setDone` und `addStickers`.

**Fristen (`applyDeadlines`)**
- Vorgemerktes behalten ab 24 Stunden nach `savedMillis`, ebenso wenn `savedMillis` mehr als 24 Stunden in der Zukunft
  liegt (verstellte Uhr).
- Wartende Punkte löschen, wenn `today - epochDay >= 30` oder `epochDay > today + 1`.

**Export und Import**
- `{"format":"route-quest-data","version":1,"state":{…},"regions":[…],"tracks":[…]}`. Vorgemerktes wird vor dem Export
  behalten, wartende Punkte gehören nicht hinein. `tracks` nur mit `includeTracks`.
- Import: erst alles einlesen und prüfen, dann schreiben. Falsches `format` ist eine `JsonException`.
- Zusammenführen, nie ersetzen: Linien, Plaketten und Strecken (nach `id`, die vorhandene gewinnt) vereinigen; bei
  Summen je Feld den **größeren** Wert nehmen (`night` und `border` mit „oder“, `lastActiveDay` der spätere, `streak`
  von der Seite mit dem späteren Tag, bei gleichem Tag der größere). So zählt ein zweiter Import nichts doppelt.
- `done` je Gemeinde: der Eintrag mit mehr Metern. Der Aufrufer rechnet danach neu, wenn die Region geladen ist.
- `lastRecording` bleibt, wie es auf dem Gerät ist.

## Testfälle
Mit einem temporären Ordner je Test (`Files.createTempDirectory`, danach löschen).

| Test | Erwartet |
|---|---|
| Leerer Ordner | leere Werte, `nextRecording() == 1` |
| Jeder Datentyp hin und zurück, auch negative Koordinaten, Name mit Umlaut, `null`-Werte | gleich |
| Linien in anderer Reihenfolge hinzugefügt | byte-gleiche Datei |
| Text von `regions/…` und `waiting/…` | enthält kein `millis`; `regions` auch kein `day`, `movement`, `recording` |
| `storage-v1/` (fest eingecheckt, je ein Beispiel aller fünf Dateien) | wird vollständig gelesen, Werte wie im Test genannt |
| Kaputte `state.json` (`{`), danach `keepPending()` | `StorageException`, Datei unverändert, `pending.json` noch da |
| `version: 2` | `StorageException` mit `newer = true` |
| `keepPending()` zweimal | Summen einmal gezählt |
| Absturz nach Schritt 2: `pending.json` von vorher zurücklegen, wieder `keepPending()` | Summen einmal gezählt |
| `discardPending()` mit wartenden Punkten von Aufnahme 7 und 8 und Strecke zu 8 | nur die von 8 sind weg, `state` unverändert |
| `setPending()` bei vorhandenem Vorgemerkten | das alte ist behalten |
| Frist 23 h 59 min / 24 h | bleibt vorgemerkt / behalten |
| Wartend 29 / 30 Tage | bleibt / gelöscht |
| `removeLine` | nur diese Linie fehlt, `state` unverändert |
| Gleiche Koordinaten als `STREET` und `RAIL` | zwei verschiedene Linien |
| `lines` ohne `rail` | wird gelesen, keine Schienen |
| `removeKind(PATH)` | alle `path`-Linien fehlen (auch vorgemerkte), `pathMeters` in `done` ist 0, der Rest bleibt |
| `deleteAllTracks()` | Ordner leer, Gesammeltes unverändert |
| Region `AT-704` | wird gespeichert, exportiert und importiert wie `09182` |
| Region `../x`, `at-704`, `AT-` oder Strecke `../x` im Import | abgelehnt, nichts geschrieben |
| Export, Import in leeren Ordner | gleicher Stand (außer `lastRecording`) |
| Derselbe Import zweimal | Stand wie nach dem ersten |
| Import mit kaputter dritter Region | Ausnahme, Ordner unverändert |
| Export ohne `includeTracks` | keine Strecken im Text |
| Liegen gebliebene `x.tmp` in `regions/` | wird ignoriert |

## Nicht in diesem Paket
Neuzuordnung nach neuen Wegedaten (0a), Dateiauswahl und Meldungen (Paket 13), Einstellungen (Paket 13), laufende
Aufnahme sichern (Paket 10).

## Fertig wenn
`tools/build.sh test` ist grün und jede Zeile der Tabelle hat einen Test. Danach `docs/STATUS.md` und `CHANGELOG.md`
ergänzen. Nicht committen.
