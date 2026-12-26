<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Paket 1: Strecken (`core/`)

**Modell:** Sonnet 5.6, Effort medium. **Vorher nötig:** 0b. **Lies nur** diese Datei und `CLAUDE.md`.

## Ziel
Datentypen für aufgezeichnete Punkte und reine Funktionen dafür: Entfernung, Filter, Länge, Vereinfachen, Enden
kürzen. Kein Android, keine Dateien, keine neue Abhängigkeit.

## Dateien
Pfad: `core/src/main/kotlin/io/github/alexschmitz222/routequest/core/`, Tests unter `core/src/test/kotlin/…` im
selben Paket. `Track.kt` und `Geo.kt` gibt es schon und sie bleiben, wie sie sind; dazu fehlen nur die Tests.

| Datei | Inhalt |
|---|---|
| `Track.kt` | Datentypen (vorhanden) |
| `Geo.kt` | Entfernung (vorhanden) |
| `Tracks.kt` | Filter, Länge, Dauer, Vereinfachen, Kürzen |
| `GeoTest.kt`, `TracksTest.kt` | Tests |

Jede Datei beginnt mit `// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0`. Kommentare sind englisch.

## Signaturen

```kotlin
/** How the user moves. Stored by [id], never by name. */
enum class Movement(val id: String, val maxSpeed: Double /* m/s */, val maxGap: Int /* seconds */) {
    CAR("car", 70.0, 300), BIKE("bike", 25.0, 300), WALK("walk", 10.0, 300), TRAIN("train", 95.0, 1200);
    companion object { fun of(id: String): Movement? }
}

/** [millis] is null for imported points without a time. [accuracy] in metres, null if unknown. */
data class TrackPoint(val lat: Double, val lon: Double, val millis: Long?, val accuracy: Float? = null)

/** Points between two segments were not recorded (pause, gap): never draw or measure across. */
typealias Segment = List<TrackPoint>

data class Track(val id: String, val movement: Movement, val name: String?, val segments: List<Segment>)

object Geo {
    const val EARTH_RADIUS = 6_371_000.0
    fun distance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double   // haversine, metres
    fun distance(a: TrackPoint, b: TrackPoint): Double
}

object Tracks {
    fun clean(segments: List<Segment>, movement: Movement): List<Segment>
    fun length(segments: List<Segment>): Double          // metres
    fun duration(segments: List<Segment>): Long?         // milliseconds
    fun averageSpeed(segments: List<Segment>): Double?   // m/s
    fun simplify(segment: Segment, tolerance: Double): Segment
    fun trimEnds(segments: List<Segment>, radius: Double = 200.0): List<Segment>
}
```

## Regeln

**`Geo.distance`:** Den Wert unter der Wurzel auf höchstens 1 begrenzen, sonst entsteht bei gegenüberliegenden Punkten
`NaN`.

**`clean`** geht jedes Segment von vorn durch, „vorher“ ist der zuletzt behaltene Punkt:
1. Verwerfen: Koordinate nicht endlich oder außerhalb von ±90 / ±180; Genauigkeit schlechter als 50 m (genau 50 bleibt).
2. Haben beide Punkte eine Zeit: verwerfen, wenn sie nicht nach der vorherigen liegt.
3. Haben beide eine Zeit und liegen mehr als `movement.maxGap` Sekunden dazwischen (5 Minuten, Bahn 20 Minuten wegen der
   S-Bahn-Tunnel): neues Segment mit diesem Punkt beginnen (keine Sprungprüfung).
4. Haben beide eine Zeit und wäre das Tempo größer als `maxSpeed`: Sprung, Punkt verwerfen. Beim **dritten Sprung in
   Folge** stattdessen ein neues Segment mit diesem Punkt beginnen; sonst würde ein falscher erster Punkt alles
   Weitere verwerfen. Jeder behaltene Punkt setzt den Zähler zurück.
5. Am Ende Segmente mit weniger als 2 Punkten entfernen.

**`length`** summiert nur innerhalb der Segmente.

**`duration`** ist die Summe aus letzter minus erster Zeit je Segment. `null`, wenn ein erster oder letzter Punkt keine
Zeit hat oder es keine Segmente gibt.

**`averageSpeed`** ist Länge durch Dauer, `null` bei fehlender Dauer oder Dauer 0.

**`simplify`** ist Douglas-Peucker mit Abstand zur **Strecke** (nicht zur unendlichen Geraden) in Metern:
- Vor dem Rechnen eben umrechnen: `x = rad(lon) · R · cos(rad(lat des ersten Punkts))`, `y = rad(lat) · R`.
- **Nicht rekursiv**, sondern mit eigenem Stapel, sonst läuft bei langen Strecken der Aufrufstapel über.
- Erster und letzter Punkt bleiben immer. Ein Punkt bleibt, wenn sein Abstand **größer** als die Toleranz ist. Bei
  weniger als 3 Punkten unverändert zurück.

**`trimEnds`** schützt das Zuhause beim Teilen: Alle Punkte entfernen, die höchstens `radius` Meter vom allerersten oder
allerletzten Punkt der Strecke entfernt sind, auch wenn man mittendrin wieder vorbeikommt. An jeder entfernten Stelle
wird das Segment geteilt. Danach Segmente mit weniger als 2 Punkten entfernen. Das Ergebnis kann leer sein.

## Testfälle
Hilfsfunktion im Test: `p(lat, lon, sekunden?, genauigkeit?)`. Metervergleiche mit Toleranz 0,1.

| Test | Eingabe | Erwartet |
|---|---|---|
| Entfernung 1° Breite | (0,0)–(1,0) | 111 194,93 |
| Entfernung 1° Länge auf 60° | (60,0)–(60,1) | 55 596,93 |
| Gegenüberliegend | (0,0)–(0,180) | 20 015 086,8, nicht `NaN` |
| Gleicher Punkt | (48,11) zweimal | 0 |
| Leer | `clean`, `length`, `trimEnds` mit `emptyList()` | leer, 0, leer |
| Ein Punkt | ein Segment mit 1 Punkt | `clean` leer, `length` 0 |
| Genauigkeit | Werte 50 / 50,1 / `null` / 5 | nur 50,1 fehlt |
| Doppelte Zeit | Sekunden 0, 5, 5, 10 | 3 Punkte |
| Ausreißer | zu Fuß, 5-s-Takt: Breite 48,0000 / 48,0001 / **48,0100** / 48,0003 | Ausreißer fehlt, 1 Segment mit 3 Punkten |
| Falscher Start | zu Fuß, 5-s-Takt: 49,0 dann 48,0000 / 48,0001 / 48,0002 / 48,0003 | 1 Segment: 48,0002 und 48,0003 |
| Zeitlücke | 2 Punkte, 301 s Pause, 2 Punkte | 2 Segmente |
| Knapp keine Lücke | 2 Punkte, 300 s Pause, 2 Punkte (nah beieinander) | 1 Segment |
| Tunnel mit der Bahn | `TRAIN`: 2 Punkte, 1 200 s Pause, 2 Punkte; dasselbe mit 1 201 s | 1 Segment; 2 Segmente |
| Schneller Zug | 2 Punkte, 10 s Abstand, 0,0075° Breite (83 m/s) | `TRAIN` 2 Punkte, `CAR` leer |
| Ohne Zeit | 3 Punkte mit `millis = null`, weit auseinander | alle bleiben |
| Ungültig | Breite 91 oder `NaN` | verworfen |
| Länge über Pause | zwei Segmente je 0,001° Breite, dazwischen 1° | 222,39 |
| Dauer ohne Zeit | ein Endpunkt ohne Zeit | `null`, `averageSpeed` `null` |
| Vereinfachen gerade | (48,000; 11), (48,001; 11), (48,002; 11), Toleranz 1 | 2 Punkte |
| Vereinfachen Ecke | (48,000; 11), (48,001; 11,0001), (48,002; 11): Abstand 7,44 m | Toleranz 7: 3 Punkte, Toleranz 8: 2 Punkte |
| Hin und zurück | (48,000; 11), (48,010; 11), (48,000; 11), Toleranz 5 | 3 Punkte |
| Sehr lang | 20 000 Punkte im Zickzack, Toleranz 0 | alle bleiben, kein `StackOverflowError` |
| Kürzen | Breite 48,000 bis 48,010 in Schritten von 0,001 | Punkte 48,002 bis 48,008 |
| Kürzen Vorbeikommen | wie oben hin und zurück zum Start | nur Punkte weiter als 200 m vom Start, 1 Segment |
| Kürzen kurz | Strecke von 150 m | leer |
| `Movement.of` | `"bike"`, `"train"`, `"plane"` | `BIKE`, `TRAIN`, `null` |

Beim Zickzack-Test liegt jeder zweite Punkt 0,0001° weiter östlich. Mehr Punkte nicht nehmen: Bei diesem Muster wächst
die Rechenzeit quadratisch.

## Nicht in diesem Paket
GPX, Speichern, Abgleich mit Wegen, Oberfläche.

## Fertig wenn
`tools/build.sh test` ist grün und jede Zeile der Tabelle hat einen Test. Danach `docs/STATUS.md` und `CHANGELOG.md`
(Abschnitt „Unreleased“) ergänzen. Nicht committen.
