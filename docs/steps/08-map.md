<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Paket 8: Karte mit Wegen (`core/` und `app/`)

**Modell:** Sonnet 5.6, Effort high. **Vorher nötig:** 7b. **Lies nur** diese Datei, `CLAUDE.md`, `docs/api.md`, `RoadMap.kt`,
`MapPage.kt`, `MapDetail.kt`, `MapJson.kt`, `RoadFixture.kt`, `RouteQuestApp.kt` und aus `Theme.kt` `MapSizes`.

## Ziel
Die Karte zeigt von weit weg den Zustand der Kreise und aus der Nähe gesammelte und fehlende Wege. Man kann einen Kreis oder einen
Weg antippen, falsch Gesammeltes entfernen, Lücken und den eigenen Standort einblenden und fehlende Wege laden.

## Dateien
- **`core/`:** neu `MapLines.kt` mit Test; `MapJson.point`; `Districts.within`. **`app/`:** neu `VisibleRoads.kt`, `MapCards.kt`,
  `LocationAccess.kt`.
- **Ändern:** `RoadMap.kt`, `MapPage.kt`, `Theme.kt`, `RouteQuestApp.kt`, Manifest (`ACCESS_FINE_LOCATION`,
  `ACCESS_COARSE_LOCATION`; `uses-feature` GPS `required="false"`; der Kommentar bei `INTERNET` bleibt, bei den neuen Rechten
  einer: nur bei offener Karte und während einer Aufnahme).
- **Symbol:** `vector-line` → `ic_vector_line`: `M15,3V7.59L7.59,15H3V21H9V16.42L16.42,9H21V3M17,5H19V7H17M5,17H7V19H5`

## Teil 1: `core/MapLines.kt`

```kotlin
/** A part of the map in 1/100 000 degree. */
data class MapArea(val south: Int, val west: Int, val north: Int, val east: Int) {
    fun wider(share: Double): MapArea               // by this share of its size on every side
    operator fun contains(other: MapArea): Boolean
    companion object { fun of(south: Double, west: Double, north: Double, east: Double): MapArea }
}

/** What the map draws from [MapDetail.ROADS_FROM] on. Every result is a list of lines like [Line.e5]. */
object MapLines {
    const val MARGIN = 0.25
    const val MAX_LINES = 10_000
    /** Metres that one dp covers, for tiles of 512 dp. */
    fun metersPerDp(zoom: Double, lat: Double): Double
    /** Simplification for everything drawn at this zoom level: at most 1 dp until the next one. */
    fun tolerance(zoom: Double, lat: Double): Double
    fun collected(lines: Collection<Line>, area: MapArea, tolerance: Double): List<List<Int>>
    fun missing(file: RoadFile, kinds: Set<RoadKind>, detail: MapDetail, area: MapArea, tolerance: Double): List<List<Int>>
    fun gaps(file: RoadFile, collected: Set<Int>, area: MapArea): List<List<Int>>
    /** The counted piece closest to a place, at most [within] metres away. */
    fun nearest(file: RoadFile, kinds: Set<RoadKind>, detail: MapDetail, lat: Double, lon: Double, within: Double): Int?
    /** The collected pieces around [piece] on the same edge without a gap between them; only [piece] if it is not collected. */
    fun section(file: RoadFile, piece: Int, collected: Set<Int>): Set<Int>
}
```
- `metersPerDp = 40 075 016,686 · cos(lat) / 512 / 2^zoom`. `tolerance = max(1,2 m, metersPerDp(floor(zoom) + 1, lat))`.
- **`missing`**: eine Linie je Kante, nur Hauptstücke (`!beside`), nur Arten aus `kinds`; `MAJOR_STREETS` nur `major`, `STREETS`
  nur Straßen und `major`-Schienen, `ALL` alles, `DISTRICTS` und `COLLECTED` nichts. Kante dabei, wenn einer ihrer Punkte in
  `area` liegt. Mit `Tracks.simplify` vereinfacht. Gesammeltes nicht aussparen: Es liegt darüber und ist breiter.
- **`collected`**, gemessen und so vorgegeben, weil bei viel Gesammeltem sonst 130 000 Linien entstehen:
  1. Linien, deren erster Punkt nicht in `area` liegt, weglassen. Punkte auf ein Raster von `tolerance` Metern runden (Länge und
     Breite getrennt, Länge mit `cos` der Mitte), Teilstrecken ohne Länge und doppelte (auch rückwärts) weglassen.
  2. Verketten: von jedem Rasterpunkt aus, an dem nicht genau zwei Teilstrecken enden, jeder noch unbenutzten folgen, bis wieder
     ein solcher Punkt kommt. Danach die übrigen (Ringe) abgehen. Reihenfolge der Eingabe darf das Ergebnis nicht ändern:
     Teilstrecken vorher sortieren.
  3. Mehr als `MAX_LINES`: Raster verdoppeln, von vorn, höchstens 4-mal.
- **`gaps`**: `Progress.gaps(file.countedPieces(), collected)`, benachbarte Stücke derselben Kante zu einer Linie verbunden.
- **`nearest`**: Abstand Punkt–Strecke, flach gerechnet; Kanten, deren Punkte alle weiter als `within` + 100 m weg sind,
  überspringen.

`MapJson.point(lat: Double, lon: Double): String`. `Districts.within(area: MapArea): List<District>`: 9 × 9 Punkte über `area`
(Rand eingeschlossen) mit `near`, Rand 0,75 × größter Punktabstand in Metern, mindestens 500 m; jeder Kreis einmal.

## Teil 2: `RoadMap.kt`

```kotlin
data class RoadMapContent(
    val districts: String = MapJson.EMPTY, val missing: String = MapJson.EMPTY, val collected: String = MapJson.EMPTY,
    val gaps: String = MapJson.EMPTY, val selected: String = MapJson.EMPTY, val position: String = MapJson.EMPTY,
)
@Composable fun RoadMap(state: MapState, modifier: Modifier = Modifier, onTap: (Position) -> Unit = {})
```
- Ebenen von unten: `road-missing`, `road-selected` (Farbe `tertiary`, Deckkraft 0,5, `MapSizes.selected = 10.dp`),
  `road-collected`, `road-gaps` (Farbe `tertiary`, `MapSizes.gap = 3.dp`, `dasharray = const(listOf(2f, 1.5f))`), `position`
  (`CircleLayer`, `radius = MapSizes.position` 8 dp, `color` `primary`, `strokeColor` `surface`, `strokeWidth` 3 dp). Alle außer
  `position` mit `minZoom = ROADS_FROM`.
- Antippen:
  `MaplibreMap(…, interactions = MapInteractions { callbacks { click { onUnhandled { event -> onTap(event.position); ClickResult.Consume } } } })`.
  `event.position` ist die Stelle auf der Karte. `district-tap` verbraucht seinen Tipp selbst.

## Teil 3: `VisibleRoads.kt`

```kotlin
/** Follows the camera and computes what the map shows, off the main thread. */
class VisibleRoads(private val app: RouteQuestApp) {
    var content: RoadMapContent;  var withoutRoads: District?      // Compose state; the district in the middle, if its roads are not loaded
    suspend fun follow(state: MapState, gaps: () -> Boolean)       // runs until cancelled
}
```
- **Kreise zuerst:** `content.districts` sofort liefern, unabhängig von allen Wegen. Zustand aus
  `Progress.state(gebiet, settings.kinds, settings.hardcore)` mit `book.overview().areas(AreaKeys::district)`; nicht enthalten
  heißt `DISTRICT_EMPTY`. Neu bei `app.changes`, `kinds`, `hardcore`.
- **Wege:** `snapshotFlow { … }` über `state.isCameraMoving`, `state.viewport?.visibleBounds`, `state.cameraPosition.zoom`, dazu
  `app.changes`, `kinds`, `gaps()`; dann `collectLatest`. Neu rechnen nur, wenn die Karte steht **und** der sichtbare Ausschnitt
  nicht mehr in `area` liegt oder `floor(zoom)` oder eine der Einstellungen anders ist. `area = sichtbar.wider(MARGIN)`. Unter
  `ROADS_FROM` nichts rechnen und nichts löschen (die Ebenen blenden sich selbst aus).
- **Reihenfolge:** zuerst Gesammeltes (ab Zoom 10, aus `book.lines(kreis).all` der Kreise in `area`, ohne Wegedateien) und
  anzeigen; dann ab Zoom 12 je geladenem Kreis die fehlenden Wege, nach jedem Kreis anzeigen, der Kreis der Kartenmitte zuerst.
  Zwischen den Kreisen `ensureActive()`.
- Mehr als `MAX_LINES` fehlende Wege insgesamt: die weiteren Kreise weglassen. Zu erwarten sind gemessen 7 700 (Zoom 12), 10 500
  (13) und 9 100 (14) in München.
- `RegionLines` der sichtbaren Kreise im Speicher halten, bei `app.changes` verwerfen. `library.tidy` nie von hier aufrufen.
- `withoutRoads`: ab Zoom 12 der Kreis mit `near(mitte, 0.0)`, wenn `library.has` falsch ist.

`RouteQuestApp.onCreate`:
`celebrations.roads = { withContext(Dispatchers.IO) { book.regions().flatMap { book.lines(it).all } } }`.

## Teil 4: `LocationAccess.kt`

```kotlin
enum class LocationAccess { PRECISE, APPROXIMATE, NONE }
fun Context.locationAccess(): LocationAccess
/** Asks for both permissions, as Android demands, and hands on what the user chose. */
@Composable fun rememberLocationRequest(onResult: (LocationAccess) -> Unit): () -> Unit
/** Positions of the satellite receiver every [seconds]; ends with the flow. Needs PRECISE. */
fun Context.positions(seconds: Int): Flow<Location>
/** Why it does not work, with a button that opens the app's settings of Android, or the location settings if the receiver is off. */
@Composable fun LocationDialog(off: Boolean, onClose: () -> Unit)
```
`positions`: `callbackFlow` mit
`LocationManagerCompat.requestLocationUpdates(manager, GPS_PROVIDER, LocationRequestCompat.Builder(…), executor, listener)`. Paket
11 nutzt alles davon wieder.

## Teil 5: `MapPage`
- Knöpfe oben rechts (`ToolButton`), von oben: Einstellungen, Regionen, Standort (`ic_crosshairs_gps`), Lücken (`ic_vector_line`,
  `active`, wenn an).
- **Standort:** Zugriff prüfen, sonst fragen; bei „ungefähr“ oder „nein“ `LocationDialog`. Dann `positions(5)`, solange die Seite
  sichtbar ist (`repeatOnLifecycle(STARTED)`); erster Punkt: `animateCamera(CameraUpdate(center, zoom = max(aktuell, 15.0)))`.
  Zweiter Tipp: aus, Punkt weg. Nie speichern, nie protokollieren.
- **Lücken:** Schalter nur für diese Seite (`rememberSaveable`). Unter Zoom 12 Hinweis `map_zoom_in` als Snackbar.
- **Kreis angetippt** (unter Zoom 10): Karte unten (`Reveal`, `AppCard`) mit `districtName`, Zustand als Wort, je gewählter Wegart
  `percent` mit `ProgressBar`; ohne Index statt der Prozente `map_no_numbers`. Knöpfe „Ansehen“ (`animateCameraToBounds` auf die
  Umrisse, danach mindestens Zoom 10) und, falls nicht geladen, „Wege laden“.
- **Weg angetippt** (ab Zoom 12, `MapLines.nearest` in den Dateien der Kreise an dieser Stelle, `within` = 24 dp in Metern):
  Abschnitt (`section`) hervorheben, Karte unten mit Straßenname (sonst Name der Wegart), Gemeinde, „Gesammelt“ oder „Noch nicht
  gesammelt“ mit Symbol. Gesammelt: „Entfernen“ mit `Danger`; `book.remove`, danach Snackbar mit „Rückgängig“ (`book.undo`).
  Nichts in der Nähe: Karte schließen. Zoom 10 und 11: ein Tipp zeigt `map_zoom_in`.
- **`withoutRoads`:** Karte unten mit `map_no_roads` und „Wege laden“ (`loader.load(listOf(id), keep = true)`); beim Laden
  `ProgressBar`. Nie von selbst laden.
- Immer nur eine Karte unten: angetippter Weg oder Kreis vor `withoutRoads`. Schließen mit Kreuz und Zurück-Taste.
  `MapAttribution` rückt über die Karte.
- Der Kartenausschnitt überlebt den Seitenwechsel (`rememberSaveable`: Mitte und Zoom), wird aber nicht gespeichert.

**TalkBack:** Die Karte selbst ist nur ein Bild und wird als „Karte“ angesagt. Alles, was sie zeigt, gibt es als Text: Kreise und Prozente auf der Seite
„Fortschritt“ (12), Regionen in 7b. Die Karten unten und alle Knöpfe sind beschriftet.

## Texte

| Schlüssel | en | de |
|---|---|---|
| `kind_street` | Streets | Straßen |
| `kind_track` | Field and forest tracks | Feld- und Waldwege |
| `kind_path` | Footpaths, cycleways and hiking trails | Fuß-, Rad- und Wanderwege |
| `kind_rail` | Railways | Schienen |
| `map_my_position` | Show my position | Meinen Standort zeigen |
| `map_gaps` | Show gaps | Lücken zeigen |
| `map_gaps_none` | No gaps here: they appear for streets you have nearly finished. | Hier gibt es keine Lücken: Sie erscheinen bei Straßen, die fast fertig sind. |
| `map_zoom_in` | Zoom in to see roads. | Zoome näher heran, um Wege zu sehen. |
| `area_empty` | Nothing collected yet | Noch nichts gesammelt |
| `area_started` | Started | Angefangen |
| `area_complete` | Complete | Abgeschlossen |
| `percent` | %1$d%% | %1$d %% |
| `map_no_numbers` | The shares appear once you have loaded road data. | Die Anteile erscheinen, sobald du einmal Wegedaten geladen hast. |
| `map_view` | View | Ansehen |
| `road_collected` | Collected | Gesammelt |
| `road_missing` | Not collected yet | Noch nicht gesammelt |
| `road_remove` | Remove | Entfernen |
| `road_removed` | Removed from your collection. | Aus deiner Sammlung entfernt. |
| `undo` | Undo | Rückgängig |
| `map_no_roads` | No roads are loaded for %1$s. | Für %1$s sind keine Wege geladen. |
| `location_needed_title` | Precise location needed | Genauer Standort nötig |
| `location_needed_text` | Route Quest needs your precise location to tell which road you are on. It is only used while the map is open or a recording runs, and never leaves this device. | Der Streckensammler braucht deinen genauen Standort, um zu erkennen, auf welchem Weg du bist. Er wird nur bei offener Karte und während einer Aufnahme benutzt und verlässt dieses Gerät nie. |
| `location_off_title` | Location is switched off | Standort ist ausgeschaltet |
| `location_off_text` | Switch on location in the settings of Android. | Schalte den Standort in den Einstellungen von Android ein. |
| `open_settings` | Open settings | Einstellungen öffnen |

`kindName(kind): Int` (Textschlüssel) kommt nach `Components.kt`, weil 12 und 13 es brauchen.

## Testfälle (`MapLinesTest`, `MapJsonTest`, `DistrictsTest`)

| Test | Erwartet |
|---|---|
| `metersPerDp(12.0, 48.0)` | 12,79 ± 0,02 |
| `wider(0.25)` um 100 × 200 | 150 × 300, gleiche Mitte; `contains` |
| `collected`: 20 Stücke einer geraden Straße | 1 Linie |
| zwei Straßen, die sich in der Mitte kreuzen / ein Ring | 4 Linien / 1 geschlossene Linie |
| dieselben Stücke in umgekehrter Reihenfolge / doppelt | gleiches Ergebnis |
| 150 × 150 Straßenraster mit 60 m Abstand, `tolerance` 10 | höchstens 10 000 Linien, unter 2 s |
| Linie außerhalb von `area` | fehlt |
| `missing`: Hauptstraße, Nebenstraße, Feldweg, Tram (nicht `major`), Bahn (`major`), Begleitweg bei `MAJOR_STREETS` / `STREETS` / `ALL` | 2 / 3 / 5 Linien |
| `missing` nur mit `kinds = {RAIL}` bei `ALL`; bei `COLLECTED` | nur Schienen; leer |
| `gaps`: benannte Straße mit 20 Stücken, 15 gesammelt | die 5 fehlenden, zusammenhängende als eine Linie |
| `nearest` 10 m neben einer Straße, `within` 20 / 5; Begleitweg näher als Straße | Stück / `null`; Stück der Straße |
| `section`: Stücke 0–9, gesammelt 2–5 und 7, getippt 3 / 7 / 9 | {2,3,4,5} / {7} / {9} |
| `within`: kleine Fläche in einem Kreis / über einer Grenze | 1 / 2 Kreise |

## Im Emulator ansehen
Miesbach und München geladen (7b). Zum Ansehen einmalig in der Design-Galerie ein Knopf „Collect a sample“ (nur Debug): fügt jede
fünfte benannte Straße des Kreises 09182 und 50 % der Hauptstraßen von 09162 über `book.add` hinzu; der Knopf bleibt für die
nächsten Pakete.
1. Weit weg: Miesbach und München schraffiert, Rest leer. Antippen, Prozente, „Ansehen“. 2. Zoom 10 bis 15 in München: erst
   Gesammeltes, dann Graues; Zeit bis zum Bild
und `tools/emu.sh log` ansehen. 3. Weg antippen, entfernen, rückgängig. 4. Lücken in Miesbach. 5. Kreis ohne Wege: Karte, laden,
Wege erscheinen ohne Neustart.
6. Standort: `tools/emu.sh adb emu geo fix 11.575 48.137`; Recht ablehnen, nur ungefähr erlauben. 7. Online-Karte an und aus, hell
   und dunkel, 200 % Schrift.
8. Leuchten (5-mal auf die Versionszeile) mit den Beispielwegen: Ruckelt es? Ehrlich melden; auf dem Handy bleibt es ungeprüft.

## Fertig wenn
`tools/build.sh test` und `lint` grün, Tabelle abgedeckt, Emulatorliste angesehen und das Tempo dort genannt. `docs/api.md`,
`docs/STATUS.md` („Noch nicht geprüft“: Leuchten mit echten Wegen streichen, falls angesehen), `CHANGELOG.md`, `CHANGELOG.de.md`.
Nicht committen.
