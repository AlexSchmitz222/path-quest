<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Paket 7a: Wegedaten verwalten und Fortschritt nachführen (`core/`)

**Modell:** Sonnet 5.6, Effort high. **Vorher nötig:** 6c. **Lies nur** diese Datei, `CLAUDE.md`, `docs/api.md`, `Collector.kt`,
`DataStore.kt`, `UserData.kt`, `Progress.kt`, `StorageFixture.kt`, `RoadFixture.kt`, den Anfang von `CollectorTest.kt` (Aufbau der
Kreise und Dateien) und aus `docs/data-format.md` den Abschnitt „index-1.json“.

## Ziel
Reines Kotlin mit Tests: der Index der Wegedaten, die geladenen Dateien (laden, prüfen, ersetzen, aufräumen) und eine Klasse, über
die **alle** Änderungen am Gesammelten laufen, damit Zahlen, Plaketten und Rang immer dazu passen. Die Seite dazu ist Paket 7b.

## Dateien
In `core/`: `AreaKeys.kt`, `Measures.kt`, `RoadIndex.kt`, `RoadLibrary.kt`, `RoadBook.kt` und je ein Test. Kein Android, keine
neue Abhängigkeit.

## Teil 1: `AreaKeys.kt`

```kotlin
/** The only place that takes the key of an area apart. Germany: municipality 8 digits, district the first 5, state the first 2. */
object AreaKeys {
    fun district(municipality: String): String
    fun state(area: String): String   // of a municipality or a district
}
```
Beginnt die Kennung nicht mit einer Ziffer (später `AT-70416`), kommt sie bei beiden unverändert zurück.

## Teil 2: `Measures.kt`

```kotlin
/** Lengths, speeds and durations as the whole app writes them. The units are the same in all shipped languages. */
object Measures {
    fun length(meters: Double, locale: Locale): String
    fun speed(metersPerSecond: Double, locale: Locale): String
    fun duration(millis: Long): String
}
```
- `length`: auf ganze Meter gerundet; unter 1 000 m „850 m“; bis unter 100 km eine Nachkommastelle „12,3 km“ / „12.3 km“; ab 100
  km ohne, mit Tausendertrennung „1.234 km“ / „1,234 km“. Über `NumberFormat.getInstance(locale)`, `RoundingMode.HALF_UP`.
  Negatives und NaN ergeben „0 m“.
- `speed`: „52 km/h“, gerundet. `duration`: „12:05“, ab einer Stunde „1:02:45“, negativ „0:00“.

## Teil 3: `RoadIndex.kt`

```kotlin
data class Municipality(val name: String, val total: AreaSum)
data class RoadRegion(val id: String, val name: String, val bytes: Long, val sha256: String, val municipalities: Map<String, Municipality>)

/** What there is to load. [files]: folder of the road files if they are not beside the index. */
class RoadIndex(val regions: Map<String, RoadRegion>, val files: String?) {
    val municipalities: Map<String, Municipality>   // of all regions
    companion object { const val NAME = "index-1.json"; fun parse(text: String): RoadIndex }   // throws JsonException
}
```
`parse` lehnt ab: `version` ungleich 1; Kennung, die nicht zu `UserDataJson.REGION_ID` passt; `sha256` nicht 64 Zeichen `0-9a-f`;
`bytes` nicht in 1 bis 50 000 000; Gemeinde ohne genau sechs Werte oder mit negativer Zahl; `files`, das nicht mit `https://`
beginnt oder nicht mit `/` endet. Unbekannte Felder werden ignoriert. Meldungen nennen nie Inhalte.

## Teil 4: `RoadLibrary.kt`

```kotlin
/** Opens a file on the server. A missing one is a FileNotFoundException, everything else that fails an IOException. */
fun interface RoadServer { fun open(url: String): InputStream }

/** OFFLINE: try again later. NO_DATA: nothing for this district yet. APP_TOO_OLD: this version cannot read it. */
enum class RoadProblem { OFFLINE, NO_DATA, APP_TOO_OLD, DAMAGED, NO_SPACE }
class RoadLoadException(val problem: RoadProblem, cause: Throwable? = null) : Exception(problem.name, cause)

data class LoadedRoads(val district: String, val bytes: Long, val kept: Boolean)

/** The road files on the device. [kept] is safe, [automatic] may be emptied by the system at any time. One instance per app. */
class RoadLibrary(private val kept: File, private val automatic: File, private val address: String, private val server: RoadServer) : RoadSource {
    val index: RoadIndex?                       // the stored one; null if never loaded or unreadable
    val host: String                            // where the files come from: host of index.files, else of address
    fun loadIndex(): RoadIndex                  // throws RoadLoadException
    fun loaded(): List<LoadedRoads>             // sorted by district
    fun current(district: String): Boolean?     // whether the file is the one in the index; null without index or file
    override fun has(district: String): Boolean
    override fun file(district: String): RoadFile?
    fun load(district: String, keep: Boolean, progress: (Long) -> Unit = {}, replace: (before: RoadFile?, after: RoadFile) -> Unit = { _, _ -> })
    fun keep(district: String)                  // moves an automatic file to the kept ones
    fun delete(district: String)
    fun tidy(needed: Set<String>, limit: Long = AUTOMATIC_LIMIT)
    companion object { const val AUTOMATIC_LIMIT = 50L * 1024 * 1024 }
}
```

**Ablage:** `<Kreis>.roads.gz` in beiden Ordnern, der Index als `index-1.json` in `kept`. Beim ersten Zugriff werden beide Ordner
gelesen und liegengebliebene `*.part` gelöscht. Andere Namen ignorieren. Liegt ein Kreis in beiden, gilt `kept`, der andere wird
gelöscht.

**Lesen:** `has` antwortet aus dem Speicher, ohne Dateizugriff. `file` liest bei Bedarf und liefert dasselbe Objekt, solange die
Datei gleich ist: die letzten 4 fest halten (`LinkedHashMap` nach Zugriff), alle weiteren über `WeakReference`. Ist die Datei weg
(Android hat den Zwischenspeicher geleert) oder unlesbar: `null`, und ab dann ist `has` falsch. Eine beschädigte Datei wird dabei
gelöscht, sie lässt sich neu laden.

**Laden, in dieser Reihenfolge:**
1. Hat diese Instanz den Index noch nicht geladen, `loadIndex()`. Kreis nicht im Index: `NO_DATA`.
2. In `<Kreis>.part` im Zielordner laden, in Blöcken von 64 KB; nach jedem Block `progress(bisher geladene Bytes)`. Wirft
   `progress`, bricht das Laden ab und die Ausnahme geht weiter (so bricht die App ab). Mehr Bytes als im Index: sofort aufhören,
   gilt als falsche Prüfsumme.
3. Prüfsumme falsch oder Datei fehlt: **einmal** den Index neu laden und von vorn (die Wegedaten wurden gerade erneuert). Danach
   `DAMAGED` bzw. `NO_DATA`.
4. Probelesen mit `RoadFile.read`: `newer` → `APP_TOO_OLD`, sonst `DAMAGED`; ebenso, wenn `district` nicht passt.
5. `replace(file(district), neu)` aufrufen. **Erst danach** Dateidatum auf 0 setzen und atomar umbenennen. Bricht die App
   dazwischen ab, liegt noch die alte Datei da, und `RoadBook` ordnet einfach noch einmal zu.
6. War die Datei schon in `kept`, bleibt sie dort, auch mit `keep = false`.

Die `.part`-Datei wird in jedem Fall entfernt (`finally`). Fehler beim Schreiben sind `NO_SPACE`, beim Lesen vom Server `OFFLINE`.
Index: höchstens 5 MB, `FileNotFoundException` → `APP_TOO_OLD` (die Formatnummer steht im Namen), `JsonException` → `DAMAGED`,
dann bleibt der alte. `current` vergleicht die SHA-256 der Datei mit dem Index und merkt sie sich im Speicher.

**Aufräumen:** Ist `automatic` größer als `limit`, Dateien löschen, die nicht in `needed` stehen, in **zufälliger** Reihenfolge,
bis es passt. Keine Zeit der letzten Nutzung speichern, auch kein Dateidatum: Beides verriete, wann man wo war.

**Nebenläufigkeit:** Alles außer dem Herunterladen selbst läuft unter einer Sperre; während des Ladens bleiben `has` und `file`
benutzbar.

## Teil 5: `RoadBook.kt`

```kotlin
/** What a change brought. [meters]: road that was not collected before. [rank]: the new rank, if it rose. */
data class Gain(
    val meters: Double = 0.0, val streets: Int = 0, val districts: List<String> = emptyList(),
    val stickers: List<Sticker> = emptyList(), val rank: Int? = null,
) { val empty: Boolean }

/** The numbers of all pages, read at once. Only the kinds the user collects are in them. */
class Overview(
    val done: Map<String, AreaSum>, /** Null without an index. */ val total: Map<String, AreaSum>?,
    val names: Map<String, String>, val totals: Totals, val stickers: Set<String>,
) {
    val meters: Double;  val rank: Int
    fun areas(areaOf: (String) -> String): List<AreaProgress>   // Progress.areas; { it } gives the municipalities
}

/** Collected and pending lines of one district, only of the kinds the user collects. */
class RegionLines(val stored: Set<Line>, val pending: Set<Line>) { val all: Set<Line> }

/**
 * The only way the app changes what was collected, so that numbers, stickers and rank always follow. Every call may read files:
 * never on the main thread.
 */
class RoadBook(
    private val store: DataStore, private val districts: Districts, private val library: RoadLibrary,
    private val kinds: () -> Set<RoadKind>, private val hardcore: () -> Boolean, private val changed: () -> Unit,
) {
    fun open(nowMillis: Long, today: Long): Gain        // at every start: deadlines, then settle()
    fun overview(): Overview
    fun regions(): Set<String>                          // with stored or pending lines
    fun lines(region: String): RegionLines
    fun preview(): Gain?                                // what keep() would bring; null without a pending recording
    fun keep(): Gain
    fun discard()
    fun add(lines: Map<String, Set<Line>>): Gain        // imported
    fun remove(region: String, lines: Set<Line>): Removed
    fun undo(removed: Removed)
    fun removeKind(kind: RoadKind)
    fun wait(recording: Long, movement: Movement, epochDay: Long, startMillis: Long, parts: Map<String, List<Segment>>)
    fun needed(): Set<String>                           // districts whose road data is missing
    fun settle(): Gain                                  // whatever can be matched or counted by now
    fun replace(before: RoadFile?, after: RoadFile)     // for RoadLibrary.load
    fun import(text: String): Gain                      // DataBundle.import; same exceptions
    class Removed internal constructor(…)
}
```

**Zahlen je Kreis (`RegionData.done`)**
- Neu rechnen: Datei des Kreises lesen. Findet `piecesOf(lines)` alle gespeicherten Linien,
  `store.setDone(Progress.done(countedPieces(), stücke))`. Fehlen welche (andere Wegedaten, etwa nach einem Import),
  `Relocation.find(datei, linien)` und `store.replaceRegion` mit den neuen Linien und Zahlen.
- **Veraltet** ist ein Kreis, wenn für eine Wegart die Summe von `Line.meters()` um mehr als `1 m + 0,000001 × Summe` von der
  Summe in `done` abweicht. Kein zusätzliches Feld speichern. Alle Linien zählen, nicht nur die gewählten Arten.
- Je Kreis `done` und die Summen je Art im Speicher halten, damit `overview()` nicht jedes Mal alle Dateien liest; nach jeder
  Änderung den Kreis vergessen.
- Gemeinden verschiedener Kreise überschneiden sich nicht: `Overview.done` ist die Vereinigung, mit `only(kinds())`. Ebenso
  `total`.

**`Gain`** vergleicht vorher und nachher, jeweils mit `only(kinds())`:
- `streets`: Zuwachs der Summe von `AreaSum.streets` (nie negativ). `districts`: Kreise, die jetzt `COMPLETE` sind und es vorher
  nicht waren.
- `stickers`: `Stickers.earned(…)` minus gespeicherte, in der Reihenfolge von `Stickers.all`. Mit den Gemeinden aus
  `areas { it }`.
- `rank`: neuer Rang aus `Ranks.of(meters)`, wenn höher als vorher. `empty`, wenn alles 0 bzw. leer ist.

**Ablauf der Änderungen**
- `keep`: `preview` rechnen, `store.keepPending()`, betroffene Kreise neu rechnen, `store.addStickers`. `preview` rechnet
  dasselbe, ohne zu speichern: Linien des Kreises plus vorgemerkte, Summen mit `totals.plus(summary)`. Fehlt die Datei eines
  Kreises, zählen dort nur `meters`.
- `discard`: `store.discardPending()`. Zahlen ändern sich nicht.
- `add`: `store.addLines` je Kreis, neu rechnen, Plaketten. `remove`: `store.removeLines`, neu rechnen; Plaketten bleiben.
  `Removed` merkt sich getrennt, was gespeichert und was nur vorgemerkt war, `undo` legt beides dorthin zurück (`addLines`,
  `addPending`).
- `wait`: je Kreis eine `Waiting`, Punkte mit `toWaiting(movement, startMillis)`. Kennung `<Aufnahme>-<Kreis>-<n>` mit der
  kleinsten freien Nummer ab 1. Aufnahme 0 heißt „importiert“ und gehört nie zu einer vorgemerkten.
- `settle`: für jeden wartenden Teil, dessen Kreis geladen ist: `Collector(…).collectWaiting(teil)`. Steht sein Kreis selbst
  wieder in `found.waiting` (Datei unlesbar), bleibt der Teil unverändert liegen. Sonst Linien zu den vorgemerkten, wenn
  `teil.recording` die vorgemerkte Aufnahme ist, sonst `store.addLines`; dann `found.waiting` über `wait` mit denselben Angaben
  (`startMillis = 0`) ablegen; **zuletzt** `removeWaiting`. Danach alle veralteten Kreise mit geladener Datei neu rechnen und neue
  Plaketten speichern. Je Fortbewegungsart einen `Collector` für den ganzen Aufruf.
- `needed`: Kreise wartender Teile und veraltete Kreise, für die `library.has` falsch ist.
- `replace`: ohne gespeicherte Linien nichts tun. Findet `after.piecesOf` alle, nur Zahlen neu rechnen; sonst
  `Relocation.find(after, linien, before)` und `replaceRegion`. Vorgemerkte Linien bleiben, wie sie sind; `keep` ordnet sie dann
  zu.
- `open`: `store.applyDeadlines`, dann `settle`. Wurde dabei eine Aufnahme behalten, kommt ihr Gewinn mit zurück.
- Alle Methoden `@Synchronized`. `changed()` nach jeder Änderung genau einmal, auch wenn danach etwas scheitert.

## Testfälle
Server als `RoadServer { url -> … }` mit einer Karte Adresse → Bytes und Zähler der Aufrufe. Wegedateien aus
`RoadFixture.bytes()`, Ordner aus `StorageTest`.

| Test | Erwartet |
|---|---|
| `AreaKeys` mit `09182132`, `09182`, `AT-70416` | `09182`/`09`, `09182`/`09`, unverändert |
| `length` 0 / 849,6 / 999,6 / 12 345 / 99 960 / 1 234 567 deutsch, englisch | `0 m`, `850 m`, `1,0 km`, `12,3 km`, `100 km`, `1.235 km`; mit Punkt bzw. Komma |
| `duration` 725 000 / 3 765 000 | `12:05`, `1:02:45` |
| Index mit und ohne `files`, unbekanntes Feld | gelesen |
| Index mit `version` 2, `files` als `http:`, ohne `/`, Prüfsumme zu kurz, fünf Werte je Gemeinde | je `JsonException` |
| `load` bei leerem Ordner | Index und Datei je einmal geholt, `has`, `loaded` mit `kept`, Dateidatum 0, keine `.part` |
| zweites `load` eines anderen Kreises | Index nicht noch einmal geholt |
| Datei passt nicht zur Prüfsumme, neuer Index auf dem Server passt | geladen, Index zweimal geholt |
| passt auch danach nicht / Datei fehlt / Kreis nicht im Index | `DAMAGED` / `NO_DATA` / `NO_DATA`, nichts bleibt liegen |
| Index fehlt auf dem Server / Verbindung bricht mitten in der Datei ab | `APP_TOO_OLD` / `OFFLINE`, alte Datei unverändert |
| `progress` wirft `CancellationException` | dieselbe Ausnahme, keine `.part`, alte Datei da |
| `replace` wirft | alte Datei bleibt |
| automatisch geladen, dann `keep` / `load(keep = false)` bei behaltener Datei | in `kept` verschoben / bleibt behalten |
| Datei im Ordner `automatic` von außen gelöscht | `file` `null`, dann `has` falsch |
| `file` zweimal | dasselbe Objekt; nach `load` ein neues |
| `files = "https://example.org/roads/"` | `host` `example.org`, Datei von dort, Index von `address` |
| `tidy` mit 5 Dateien, 2 davon nötig, `limit` für 3 | 3 übrig, die nötigen dabei; `kept` unberührt |
| `add` einer ganzen Straße in einem geladenen Kreis | `meters`, `streets = 1`, `streets-1`, gespeichert; `changed` einmal |
| dasselbe noch einmal | `empty` |
| vorgemerkte Aufnahme: `preview`, dann `keep` | beide gleich, danach `preview` `null`, Zahlen und Plaketten gespeichert |
| `discard` | Gesammeltes unverändert, wartende Punkte dieser Aufnahme weg |
| wartender Teil der vorgemerkten Aufnahme, Kreis wird geladen, `settle` | Linien vorgemerkt, nicht gespeichert; `needed` leer |
| wartender Teil mit Aufnahme 0 | direkt gespeichert, `Gain` mit Metern |
| wartender Teil reicht in einen weiteren fehlenden Kreis | dieser steht danach in `needed`; nach dessen `load` und `settle` wartet nichts mehr |
| Datei fehlt bei `keep`, später geladen, `settle` | erst Meter ohne Gemeinde und `needed` mit dem Kreis, dann Zahlen und Plakette |
| `replace` mit verschobener Straße (zweites `RoadFixture`) | Linien stammen aus der neuen Datei, Anteil gleich |
| `remove` eines Stücks, `undo` | Zahlen sinken und kommen zurück; vorgemerktes bleibt vorgemerkt |
| `kinds` ohne `TRACK` | Feldwege fehlen in `overview`, `lines` und Rang, sind aber noch gespeichert |
| `open` 25 Stunden nach einer Aufnahme | behalten, `Gain` mit ihrem Gewinn |
| Länder: Region `AT-704` | `overview` und `settle` ohne Fehler |

## Fertig wenn
`tools/build.sh test` grün, jede Zeile hat einen Test. `docs/api.md`, `docs/STATUS.md`, `CHANGELOG.md` ergänzt. Nicht committen.
