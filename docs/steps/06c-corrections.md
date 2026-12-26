<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Paket 6c: Kleine Korrekturen an 5, 6 und 6b

**Modell:** Sonnet 5.6, Effort medium. **Vorher nötig:** 6b. **Lies nur** diese Datei, `CLAUDE.md`, `Glow.kt`, `GlowTest.kt`,
`Progress.kt`, `DataStore.kt`, `DataStoreTest.kt`, `StorageFixture.kt`, `GlowLayer.kt` (Zeilen 105 bis 120) und `RankMapView.kt`
(ab `RankView`).

## Ziel
Fünf Entscheidungen aus der Prüfung der fertigen Pakete umsetzen. Nichts anderes ändern.

## 1. Großes Leuchten der kleinen Karte: zwei Drittel der Breite (`Glow.kt`, `GlowLayer.kt`)
Wer noch nichts gesammelt hat, sieht am Ende des großen Leuchtens die ganze kleine Karte. Sie soll etwa 67 % der Breite füllen und
mittig stehen (Entscheidung des Inhabers); heute sind es 91 %.
- `GlowNet` bekommt `val margin: Float` (nach `near`), `Glow.net(lines, near, margin: Float = MARGIN)` mit
  `private const val MARGIN = 1.1f`.
- `Glow.frame` rechnet `total = maxOf(near, net.margin * maxOf(…))` statt mit `1.1f`.
- In `GlowLayer.kt` übergibt nur die kleine Karte `MAP_MARGIN = 1.5f`. Echte Wege bleiben bei 1,1. Die Mitte stimmt schon (Mitte
  der Wege).

## 2. Sehr dichte Netze beim Leuchten (`Glow.kt`)
Gemessen: 10 % von München ergeben 51 000 Stücke statt höchstens 12 000, weil nur das äußere Raster gröber wird.
- `thinned`: Sind nach den 6 Vergröberungen des äußeren Rasters noch mehr als `MAX_PIECES` übrig, wird auch `fine` verdoppelt,
  höchstens 3-mal (15 m → 120 m), `coarse` ist dabei mindestens `fine`. Danach gilt das Ergebnis, auch wenn es noch darüber liegt.
- KDoc anpassen: warum bei 3 Schluss ist (gröber als 120 m sähen die Straßen eckig aus).

## 3. Punkte der Ränge in Symbolfarbe (`RankMapView.kt`)
Ist `settings.rankIcon` an, trägt jeder Punkt in `RankDots` die Farbe, die das App-Symbol bei diesem Rang hat
(`R.color.ic_launcher_rank0` bis `…rank6`, `colorResource`). So sieht man, welche Farbe als nächste kommt.
- Erreicht: gefüllt in dieser Farbe, Häkchen weiß (`Color.White`). Noch nicht erreicht: Rand in dieser Farbe, innen leer.
- Aus: alles wie bisher. Die Beschreibung für TalkBack bleibt gleich. Die sieben Farben stehen in einer Liste neben `rankName`.

## 4. „Abgeschlossen“ (`Progress.kt`)
- `MUNICIPALITY_DONE` und `DISTRICT_DONE` werden zu einer Konstante `AREA_DONE = 0.95`. Sie gilt für Gemeinden, Kreise und Länder.
- `full`: Eine Art steht nur darin, wenn von ihr im Gebiet auch etwas gesammelt ist (`done.meters(kind) > 0`). Bisher zählte eine
  Wegart, von der es weniger als die 2 m Toleranz gibt, als fertig, ohne dass jemand dort war.

## 5. Speicher (`DataStore.kt`)

```kotlin
/** A stored track or a waiting part that cannot be read. [file] is relative to the folder, such as "tracks/t1.json". */
data class Unreadable(val file: String, val newer: Boolean)

/** Adds lines that were matched later to the pending recording. Does nothing without one. */
fun addPending(lines: Map<String, Set<Line>>)
/** The user removed these lines from the map; also takes them out of the pending recording. Replaces removeLine. */
fun removeLines(region: String, lines: Set<Line>)
/** Tracks and waiting points that [tracks] and [waiting] leave out. */
fun unreadable(): List<Unreadable>
/** Only for names that [unreadable] returned; anything else does nothing. */
fun removeUnreadable(file: String)
```

- **`tracks()` und `waiting()` lassen unlesbare Dateien aus**, statt ganz zu scheitern: Eine kaputte Datei darf nicht die ganze
  Liste, die Fristen und den Start einer Aufnahme verhindern. Damit nichts still verschwindet, nennt `unreadable()` sie, sortiert
  nach Name; die Seiten in 9 und 7b zeigen es an. `state()`, `region()` und `pending()` werfen weiter `StorageException`.
- **Fristen:** `applyDeadlines` löscht unlesbare Wartedateien (auch aus einer neueren App), deren Änderungsdatum mindestens 30
  Tage alt ist. Darin stehen Positionen, und ihr Tag ist nicht mehr lesbar. Strecken nie.
- **Dateidatum:** `write` setzt bei Dateien in `regions/` nach dem Umbenennen `lastModified` auf 0. Sonst verriete das Datum, wann
  zuletzt in einem Kreis gesammelt wurde, obwohl der Inhalt bewusst keine Zeit enthält. Kommentar dazu.
- `addPending` schreibt nicht, wenn sich nichts ändert. `removeLines` liest beide Dateien vor dem ersten Schreiben.
- Die vorhandenen Tests, die bei einer beschädigten Strecken- oder Wartedatei eine Ausnahme erwarten, werden angepasst, nicht
  gelöscht.

## Testfälle

| Test | Erwartet |
|---|---|
| `Glow.net(…, margin = 1.5f)` mit einem Netz von 1000 Breite, `near` 526, `aspect` 1, `great`, kurz vor Schluss (`t = 4.7`) | `frame.width` 1500, `x`/`y` Mitte des Netzes |
| 201 Straßen zu je 200 Stücken à 60 m, 60 m Abstand, längs und quer (80 400 Stücke), `near` 12 000 | höchstens 25 000 Stücke |
| Kleines Netz (unter 12 000) | dieselben Ringe wie vorher |
| Gemeinde mit 1,5 m Schienen, nichts davon gesammelt, Straßen 100 % | `RAIL` nicht in `full`, `percent(RAIL)` 0, mit `hardcore` `STARTED` |
| dieselbe, Schienen gesammelt | `RAIL` in `full`, `COMPLETE` |
| `addPending` ohne vorgemerkte Aufnahme / mit | nichts passiert / Linien vereinigt, Summe unverändert |
| `removeLines` bei einer Linie, die gespeichert und vorgemerkt ist | in beiden weg, die anderen bleiben |
| zwei Strecken, eine beschädigt | `tracks()` eine, `unreadable()` nennt die andere, Datei unverändert |
| zwei Wartedateien, eine mit `"version": 99` | `waiting()` eine, `unreadable()` mit `newer = true`, `nextRecording()` geht |
| unlesbare Wartedatei, Änderungsdatum 31 Tage / 1 Tag alt, `applyDeadlines` | gelöscht / bleibt |
| `removeUnreadable("state.json")` und `removeUnreadable("../x")` | nichts gelöscht |
| nach `addLines` | `regions/09182.json` hat `lastModified` 0 |

## Im Emulator ansehen
`tools/emu.sh fresh`, Einstellungen → Daten und Info → Design-Galerie: „Great glow“ ohne gesammelte Wege (kleine Karte mittig,
rund zwei Drittel der Breite). „Rang als App-Symbol“ einschalten: sieben Farben unter der wachsenden Karte, hell und dunkel;
ausschalten: wie vorher.

## Fertig wenn
`tools/build.sh test` grün, jede Tabellenzeile hat einen Test. `docs/api.md` (`Glow.net`, `Progress`, `DataStore`),
`docs/STATUS.md` und `CHANGELOG.md` ergänzt. Nicht committen.
