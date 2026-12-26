<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Paket 5: Fortschritt, Plaketten, Ränge (`core/`)

**Modell:** Sonnet 5.6, Effort medium. **Vorher nötig:** 0b. **Lies nur** diese Datei, `CLAUDE.md` und
`RoadPiece.kt`.

## Ziel
Reine Funktionen, die aus gesammelten Wegstücken und Summen den Fortschritt, die Plaketten und den Rang berechnen.
Kein Android, keine Dateien, keine Uhr: „heute“ kommt immer als Parameter.

## Begriffe
- **Stück:** ein Hauptstück aus den Wegedaten, bis etwa 50 m lang. `id` gilt nur innerhalb einer geladenen Region.
- **Kennung eines Gebiets:** Gemeinde 8 Ziffern (`09182132`), Kreis die ersten 5, Land die ersten 2. Immer
  `String`, sonst geht die führende Null verloren. Andere Länder kommen später mit eigenen Kennungen (`AT-70416`): Kein Code in
  `Progress` darf Länge oder Ziffern einer Kennung voraussetzen.
- **Wegart** (`RoadKind`, vorhanden): `STREET`, `TRACK` (Feld- und Waldwege), `PATH` (Fuß-, Rad-, Wanderwege), `RAIL` (Schienen). Der Nutzer
  wählt, welche er sammelt; nicht gewählte sind in `collected` nie enthalten.
- **Straße:** alle Stücke der Art `STREET` mit demselben Namen in derselben Gemeinde.

## Dateien
Im Paketordner von `core/`: `Progress.kt`, `Totals.kt`, `Stickers.kt`, `Ranks.kt`; dazu `ProgressTest.kt`,
`TotalsTest.kt`, `StickersTest.kt`, `RanksTest.kt`. Erste Zeile SPDX, Kommentare englisch.

## Signaturen

```kotlin
// RoadKind and RoadPiece already exist in RoadPiece.kt.

/** Lengths in metres and named streets of one area; used for "collected" and for "everything there is". */
data class AreaSum(
    val streetMeters: Double = 0.0, val trackMeters: Double = 0.0, val pathMeters: Double = 0.0, val railMeters: Double = 0.0,
    val streets: Int = 0,
) {
    operator fun plus(other: AreaSum): AreaSum
    fun meters(kind: RoadKind): Double
    val meters: Double   // all kinds together
    /** Without the kinds the user does not collect; [streets] becomes 0 without streets. */
    fun only(kinds: Set<RoadKind>): AreaSum
}

/** [total] is null while the index of the road data was never loaded. */
data class AreaProgress(
    val area: String, val done: AreaSum, val total: AreaSum?,
    /** Kinds of which nothing is missing in any municipality of the area. */
    val full: Set<RoadKind> = emptySet(),
) {
    fun share(kind: RoadKind): Double?   // 0.0..1.0
    /** Rounded down for display; 100 only if the kind is in [full]. Null like [share]. */
    fun percent(kind: RoadKind): Int?
}

/** How the map draws a district when it is zoomed out: outline only, hatched, filled. */
enum class AreaState { EMPTY, STARTED, COMPLETE }

object Progress {
    const val STREET_DONE = 0.90
    const val MUNICIPALITY_DONE = 0.95
    const val DISTRICT_DONE = 0.95
    const val GAP_FROM = 0.70
    const val VISITED_METERS = 500.0
    /** Collected sums per municipality of one region; municipalities without collected pieces are left out. */
    fun done(pieces: List<RoadPiece>, collected: Set<Int>): Map<String, AreaSum>
    /** Everything there is, per municipality (the build script writes the same numbers into the index). */
    fun total(pieces: List<RoadPiece>): Map<String, AreaSum>
    /** Rolls municipalities up to larger areas; [areaOf] names the area of a municipality, in Germany its first 5 or 2 digits. */
    fun areas(done: Map<String, AreaSum>, total: Map<String, AreaSum>?, areaOf: (String) -> String): List<AreaProgress>
    /** Missing pieces of named streets that are at least 70 % collected but not done yet. */
    fun gaps(pieces: List<RoadPiece>, collected: Set<Int>): Set<Int>
    /** State of an area, looking only at the [kinds] the user collects. [hardcore]: complete only when nothing is missing. */
    fun state(area: AreaProgress, kinds: Set<RoadKind>, hardcore: Boolean): AreaState
}

/** One finished recording, as far as the totals need it. */
data class RecordingSummary(val meters: Double, val epochDay: Long, val night: Boolean, val border: Boolean)

/** Running totals. Deliberately no list of days or recordings (data minimisation). */
data class Totals(
    val recordings: Int = 0, val meters: Double = 0.0, val longestMeters: Double = 0.0,
    val activeDays: Int = 0, val streak: Int = 0, val bestStreak: Int = 0, val lastActiveDay: Long? = null,
    val night: Boolean = false, val border: Boolean = false,
) {
    fun plus(recording: RecordingSummary): Totals
    fun currentStreak(today: Long): Int
}

enum class StickerFamily(val id: String, val steps: List<Int>) { … }

/** [id] is stored, for example "recordings-10"; never change it. */
data class Sticker(val family: StickerFamily, val step: Int) { val id: String }

object Stickers {
    val all: List<Sticker>
    fun of(id: String): Sticker?
    fun value(family: StickerFamily, totals: Totals, municipalities: List<AreaProgress>): Double
    /** Ids of everything reached now, together with [earned]: a sticker is never taken away. */
    fun earned(totals: Totals, municipalities: List<AreaProgress>, earned: Set<String>): Set<String>
}

object Ranks {
    val thresholds: List<Int>   // km: 0, 10, 50, 200, 500, 2000, 10000
    fun of(collectedMeters: Double): Int          // index into thresholds
    fun missingMeters(collectedMeters: Double): Double?   // null at the top
}
```

## Regeln

**Fortschritt**
- `done`: Länge der gesammelten Stücke je Gemeinde nach Art. `streets` zählt Straßen, deren gesammelte Länge mindestens
  90 % der Straßenlänge ist. Unbekannte Kennungen in `collected` werden ignoriert.
- `total`: dieselbe Zählung für alle Stücke; `streets` ist die Zahl verschiedener Straßennamen.
- Name leer oder `null`: zählt nur nach Länge. Schienen und Wege zählen immer nur nach Länge, auch mit Namen.
- `areas`: Gemeinden aus `done` **und** `total`, nach `areaOf` zusammengefasst, nach Kennung sortiert.
  `total == null` ergibt überall `total = null`. Fehlt nur eine Gemeinde in `total`, zählt sie dort als 0.
- Anteil: `null` ohne `total` oder bei Gesamtlänge 0, sonst auf höchstens 1,0 begrenzt.
- `gaps`: nicht gesammelte Stücke benannter Straßen, deren Anteil mindestens 70 %, aber unter 90 % ist.
- `state`: Nur die Arten in `kinds` zählen. `EMPTY`, wenn ihre gesammelte Länge zusammen 0 ist. `COMPLETE`, wenn jede dieser
  Arten, die es im Gebiet gibt (Gesamtlänge über 0), einen Anteil von mindestens 95 % hat und es mindestens eine solche Art
  gibt. Mit `hardcore` muss jede dieser Arten statt der 95 % in `full` stehen. Sonst `STARTED`, auch immer bei
  `total == null`, sobald etwas gesammelt ist.
- `full` füllt `areas`: Eine Art steht darin, wenn es sie im Gebiet gibt und in **jeder einzelnen Gemeinde** höchstens
  `2 m + 0,000001 × Gesamtlänge` fehlen. Nicht über die Summe des Gebiets rechnen: Die Längen im Index sind gerundet und weichen
  je Gemeinde bis 2,5 m ab, je Kreis über 11 m; eine Toleranz für den ganzen Kreis ließe fehlende Stücke durch.
- `percent`: abgerundet, höchstens 99, solange die Art nicht in `full` steht; steht sie darin, 100.
- Hardcore ändert **nur** `state`. Fertige Straßen (90 %), Plaketten und Ränge bleiben gleich, sonst gingen beim Umschalten
  Zahlen verloren oder Plaketten hingen am Schalter.
- Beim Vergleich mit den Grenzen `1e-9` zugeben, damit genau 90 % nicht an der Rundung scheitert.

**Summen (`Totals.plus`)**
- Aufnahmen unter 100 m ändern nichts, auch nicht `night` und `border`.
- Sonst: Zähler +1, Meter addieren, längste merken, `night` und `border` mit „oder“ verknüpfen.
- Aktivtag: erster Tag überhaupt → `activeDays`, `streak` 1. Gleicher Tag → unverändert. Folgetag → beide +1. Späterer
  Tag → `activeDays` +1, `streak` 1. Früherer Tag (verstellte Uhr) → Tagesfelder unverändert.
- `bestStreak` ist immer das Maximum.
- `currentStreak(today)`: `streak`, wenn der letzte Aktivtag heute, gestern oder in der Zukunft liegt, sonst 0.

**Plaketten**

| Familie | `id` | Stufen | Wert |
|---|---|---|---|
| `RECORDINGS` | `recordings` | 1, 10, 50, 100, 500 | `recordings` |
| `DISTANCE` | `distance` | 10, 100, 500, 1000, 5000, 10000 | `meters` / 1000 |
| `LONGEST` | `longest` | 10, 50, 100, 300, 500 | `longestMeters` / 1000 |
| `NETWORK` | `network` | 10, 100, 500, 1000, 5000 | gesammelte km, alle Wegarten |
| `STREETS` | `streets` | 1, 10, 50, 100, 500, 1000 | fertige Straßen |
| `MUNICIPALITY` | `municipality` | 25, 50, 95 | höchster `share(STREET)` × 100, ohne Index 0 |
| `VISITED` | `visited` | 1, 10, 50, 100, 500 | Gemeinden mit mindestens 500 m gesammelt |
| `STREAK` | `streak` | 3, 7, 30 | `bestStreak` |
| `DAYS` | `days` | 10, 50, 100 | `activeDays` |
| `NIGHT` | `night` | 1 | 1 oder 0 |
| `BORDER` | `border` | 1 | 1 oder 0 |

- `Sticker.id` ist `"<familie>-<stufe>"`. `all` folgt der Reihenfolge der Tabelle.
- Erreicht, wenn der Wert mindestens der Stufe entspricht (wieder `1e-9` zugeben).
- Unbekannte Kennungen in `earned` (aus einer neueren Version) bleiben erhalten.

## Testfälle

| Test | Erwartet |
|---|---|
| Keine Stücke, nichts gesammelt | leere Karten, Rang 0, keine Plakette |
| Waldstraße: 20 Stücke zu 50 m, 18 gesammelt | 900 m, `streets = 1` |
| Waldstraße: 17 gesammelt | 850 m, `streets = 0`, 3 Lücken |
| 13 gesammelt (65 %) / 14 gesammelt (70 %) | 0 / 6 Lücken |
| Gleicher Name in 2 Gemeinden | 2 Straßen in `total` |
| Straße ohne Namen; Weg mit Namen; Schienen mit Namen | Länge zählt, `streets = 0`, keine Lücken |
| Unbekannte Kennung in `collected` | ignoriert |
| `areas` mit `{ it.take(5) }` und `{ it.take(2) }` aus `09182132`, `09182120`, `09162000` | `09162`, `09182`; `09` mit der Summe |
| `areas` mit `{ it }` aus `09182132` und `AT-70416` | beide, unverändert |
| `areas` mit `total = null` | Anteile `null` |
| Gemeinde nur in `total` | `done` 0, Anteil 0,0 |
| `done` größer als `total` (alter Index) | Anteil 1,0 |
| Gemeinde ohne Wanderwege | `share(PATH) == null` |
| `state`: nichts gesammelt / nur 40 m einer Straße | `EMPTY` / `STARTED` |
| `state`: Straßen 95 %, Feldwege 94 %, beide gewählt / nur Straßen gewählt | `STARTED` / `COMPLETE` |
| `state`: nur `PATH` gesammelt, aber nur `STREET` gewählt | `EMPTY` |
| `state`: Straßen 95 %, Wanderwege gewählt, gibt es dort aber nicht | `COMPLETE` |
| `state`: Straßen 95 %, Schienen 0 %, beide gewählt / Schienen abgewählt | `STARTED` / `COMPLETE` |
| `state`: etwas gesammelt, `total = null` | `STARTED` |
| `state`: Straßen 95 %, ohne / mit `hardcore` | `COMPLETE` / `STARTED` |
| `hardcore`: zwei Gemeinden, `total` je 10 000 m, `done` je 9 999 m | `COMPLETE`, `percent` 100 |
| `hardcore`: zwei Gemeinden, `done` 10 000 m und 9 990 m | `STARTED`, `percent` 99 |
| `hardcore`: eine Gemeinde fertig, die andere nur in `total` | `STARTED` |
| `percent` ohne `total` | `null` |
| `only(setOf(PATH))` auf 100/200/300/400 m, 4 Straßen | 0/0/300/0 m, 0 Straßen |
| `meters` von 100/200/300/400 m | 1 000 m |
| `plus` mit 99 m bei Nacht | unverändert |
| Tage 20812, 20812, 20813, 20815, 20814 | `activeDays 3`, `streak 1`, `bestStreak 2`, letzter Tag 20815, `recordings 5` |
| `currentStreak` nach letztem Tag D | D und D+1: `streak`, D+2: 0 |
| 9 999 m / 10 000 m gesamt | ohne / mit `distance-10` |
| Gemeinde zu 95 % | `municipality-25`, `-50`, `-95` |
| Früher erreicht, Wert jetzt kleiner | bleibt erreicht |
| `earned` enthält `future-1` | bleibt enthalten |
| Alle Kennungen eindeutig, `of(id)` findet jede; `of("x")` | ja; `null` |
| Rang bei 0 / 9 999 / 10 000 / 10 000 000 m | 0 / 0 / 1 / 6 |
| `missingMeters` bei 9 999 / 10 000 000 m | 1,0 / `null` |

## Nicht in diesem Paket
Anzeige und Texte (Paket 12), Speichern (Paket 6), Lesen der Wegedaten (0a), Erkennen von Nacht und Grenze (Paket 10).

## Fertig wenn
`tools/build.sh test` ist grün und jede Zeile der Tabelle hat einen Test. Danach `docs/STATUS.md` und `CHANGELOG.md`
ergänzen. Nicht committen.
