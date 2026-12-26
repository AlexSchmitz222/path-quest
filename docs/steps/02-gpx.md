<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Paket 2: GPX lesen und schreiben (`core/`)

**Modell:** Sonnet 5.6, Effort medium. **Vorher nötig:** Paket 1. **Lies nur** diese Datei, `CLAUDE.md` und `Track.kt`.

## Ziel
GPX-Dateien fremder Geräte und Apps sicher lesen und eigene Strecken als GPX 1.1 schreiben. Was nicht verstanden wird,
wird gezählt und gemeldet, nicht geraten.

## Dateien
`core/src/main/kotlin/io/github/alexschmitz222/routequest/core/Gpx.kt` und `GpxTest.kt` im Testordner. Erste Zeile wie
immer die SPDX-Zeile, Kommentare englisch.

## Signaturen

```kotlin
enum class GpxProblem { NOT_XML, NOT_GPX, NO_TRACK }

/** The file cannot be used. The app maps [problem] to a text. */
class GpxException(val problem: GpxProblem, cause: Throwable? = null) : Exception(problem.name, cause)

/** What was in the file but could not be used, so that the app can say so. */
data class GpxNotes(val skippedPoints: Int = 0, val pointsWithoutTime: Int = 0, val routes: Int = 0, val waypoints: Int = 0)

data class GpxTrack(val name: String?, val movement: Movement?, val segments: List<Segment>)

data class GpxFile(val tracks: List<GpxTrack>, val notes: GpxNotes)

object Gpx {
    fun read(input: InputStream): GpxFile   // throws GpxException
    fun write(track: Track): String
}
```

## Regeln: Lesen
- Parser: `javax.xml.parsers.SAXParserFactory` mit `isNamespaceAware = true`. **Nicht StAX** (`javax.xml.stream`), das
  gibt es auf Android nicht.
- Elemente nur nach dem lokalen Namen erkennen, damit GPX 1.0, 1.1 und Dateien ohne Namensraum gehen.
- **Sicherheit:** Eine Datei mit DOCTYPE wird abgelehnt (`NOT_GPX`). Dazu den Handler (`DefaultHandler2`) als
  `http://xml.org/sax/properties/lexical-handler` setzen und in `startDTD` abbrechen; außerdem
  `resolveEntity(…)` so überschreiben, dass immer eine leere `InputSource` zurückkommt. **Nicht** das Feature
  `disallow-doctype-decl` nutzen, Androids Parser kennt es nicht.
- Wurzelelement ist nicht `gpx`: `NOT_GPX`. Kein gültiges XML oder leere Datei: `NOT_XML`. Kein Segment mit mindestens
  2 Punkten: `NO_TRACK`.
- Gelesen wird `trk` → `trkseg` → `trkpt` mit `lat`, `lon` und `time`. `name` und `type` zählen nur, wenn ihr
  Elternelement `trk` ist (auch `metadata` und Wegpunkte haben einen Namen).
- Text eines Elements über alle `characters`-Aufrufe sammeln, Leerraum am Rand entfernen; leerer Name wird `null`.
- Punkt ohne gültige Koordinate (fehlt, keine Zahl, nicht endlich, außerhalb ±90/±180): auslassen, `skippedPoints`.
- Zeit mit `OffsetDateTime.parse`; ohne Zeitzone mit `LocalDateTime.parse` als UTC. Fehlt sie oder ist sie ungültig:
  `millis = null`, Punkt behalten, `pointsWithoutTime`.
- `rte` und `wpt` werden nicht gelesen, nur gezählt (`routes`, `waypoints`).
- Segmente mit weniger als 2 Punkten und Strecken ohne Segmente fallen weg.
- `type` in Kleinbuchstaben: `car`, `driving` → `CAR`; `bike`, `biking`, `cycling` → `BIKE`; `walk`, `walking`,
  `hiking`, `running` → `WALK`; `train`, `rail`, `tram` → `TRAIN`; alles andere `null`. Das ist nur eine Vorauswahl, der Nutzer bestätigt sie später.
- Der übergebene Strom wird nicht geschlossen, das macht der Aufrufer.

## Regeln: Schreiben
- Aufbau: XML-Kopf (UTF-8), `<gpx version="1.1" creator="Route Quest" xmlns="http://www.topografix.com/GPX/1/1">`,
  ein `<trk>` mit `<name>` (nur wenn vorhanden), dann `<type>` mit `movement.id`, dann je Segment ein `<trkseg>`.
- Koordinaten mit 6 Nachkommastellen und `Locale.ROOT` (im Deutschen stünde sonst ein Komma).
- Zeit als `Instant.ofEpochMilli(…).toString()`, ohne Zeit kein `<time>`. Die Genauigkeit wird nicht geschrieben.
- Im Namen `&`, `<`, `>` maskieren und in XML verbotene Steuerzeichen (unter U+0020 außer Tab und Zeilenumbruch)
  entfernen.
- `write` kürzt nichts. Das macht der Aufrufer vorher mit `Tracks.trimEnds`.

## Testfälle
Dateien als Zeichenketten im Test. Zeit `2026-12-25T10:00:00Z` = `1798192800000`.

| Test | Erwartet |
|---|---|
| Hin und zurück: 2 Segmente, Name `Isar & <Berge> "ü"`, mit und ohne Zeit | gleiche Segmente (Koordinaten ±0,000001, Genauigkeit `null`), gleicher Name, `movement` gleich |
| Schreiben bei `Locale.setDefault(Locale.GERMANY)` | Punkt als Dezimalzeichen; danach die Locale zurücksetzen |
| Steuerzeichen U+0001 im Namen | Ergebnis ist lesbar, Zeichen fehlt |
| GPX 1.0 mit anderem Namensraum; GPX ohne Namensraum; Präfix `g:` | jeweils gelesen |
| Zeit mit `+01:00` | richtig nach UTC umgerechnet |
| Zeit ohne Zone | als UTC gelesen |
| Zeit `gestern` | Punkt bleibt, `pointsWithoutTime = 1` |
| `lat="abc"`, `lat="91"`, `lat` fehlt | `skippedPoints = 3`, übrige Punkte bleiben |
| `metadata/name` gesetzt, `trk` ohne Name | `name == null` |
| 2 `trk` in einer Datei | 2 Einträge |
| Nur `rte` und `wpt` | `NO_TRACK` |
| Strecke plus 1 `rte` und 2 `wpt` | gelesen, `routes = 1`, `waypoints = 2` |
| Leere Datei, `kein xml`, abgeschnittene Datei | `NOT_XML` |
| `<html></html>` | `NOT_GPX` |
| DOCTYPE mit externer Entität auf `file:///etc/hostname` | `NOT_GPX`, Inhalt taucht nirgends auf |
| `type` = `Cycling` / `Train` / `spaceship` | `BIKE` / `TRAIN` / `null` |

## Nicht in diesem Paket
Dateiauswahl, Größengrenze, Teilen, Texte der Meldungen (Paket 9). Dort wird auch geprüft, ob Androids Parser sich gleich
verhält.

## Fertig wenn
`tools/build.sh test` ist grün und jede Zeile der Tabelle hat einen Test. Danach `docs/STATUS.md` und `CHANGELOG.md`
ergänzen. Nicht committen.
