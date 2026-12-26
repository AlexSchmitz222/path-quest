<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# What exists

Signatures only; the comments in the files explain more. Packages: `io.github.alexschmitz222.routequest` (`app/`) and
`….routequest.core` (`core/`).

## core

```kotlin
// Json.kt: values are Map<String, Any?>, List<Any?>, String, Double, Boolean or null. Every number is read as Double.
class JsonException(message: String) : Exception
object Json { fun parse(text: String): Any?; fun write(value: Any?, indent: Int = 0): String }   // writes Int, Long, Double too

// Track.kt, Geo.kt
enum class Movement(val id: String, val maxSpeed: Double, val maxGap: Int) { CAR, BIKE, WALK, TRAIN; companion { fun of(id): Movement? } }
data class TrackPoint(val lat: Double, val lon: Double, val millis: Long?, val accuracy: Float? = null)
typealias Segment = List<TrackPoint>
data class Track(val id: String, val movement: Movement, val name: String?, val segments: List<Segment>)
object Geo { const val EARTH_RADIUS; fun distance(lat1, lon1, lat2, lon2): Double; fun distance(a: TrackPoint, b: TrackPoint): Double }

// Accuracy.kt
enum class Accuracy(val id: String) { SAVING, BALANCED, PRECISE; fun seconds(movement): Int; companion { val DEFAULT; fun of(id): Accuracy? } }

// RoadPiece.kt
enum class RoadKind(val id: String) { STREET, TRACK, PATH, RAIL; companion { fun of(id): RoadKind? } }
data class RoadPiece(val id: Int, val kind: RoadKind, val meters: Double, val municipality: String, val street: String?)
data class Line(val kind: RoadKind, val e5: List<Int>)   // lat, lon, lat, lon … in 1/100 000 degree

// RoadFile.kt: an edge runs from junction to junction and consists of pieces
class RoadFileException(message, val newer: Boolean) : Exception
class RoadFile {
    val district: String; val municipalities: List<String>; val edgeCount: Int; val pieceCount: Int
    val latE5: IntArray; val lonE5: IntArray
    fun kind(edge); fun oneway(edge); fun beside(edge); fun major(edge); fun allows(edge, movement)   // beside: matched, not counted; TRAIN: only RAIL
    fun municipality(edge): String; fun name(edge): String?
    fun pieces(edge): IntRange; fun edge(piece): Int; fun points(piece): IntRange   // indices into latE5, lonE5
    fun counted(piece): IntArray; fun line(piece): Line; fun meters(piece): Double; fun countedPieces(): List<RoadPiece>
    companion { const val E5 = 100_000.0; fun read(input: InputStream): RoadFile }   // throws RoadFileException
}

// Matching
class RoadNetwork(val files: List<RoadFile>, val movement: Movement)
class Matcher(network: RoadNetwork) { fun collect(segment: Segment): Map<Int, Set<Int>> }   // index in files -> counted pieces
object Relocation { fun find(file: RoadFile, lines: Collection<Line>, before: RoadFile? = null): Set<Int> }   // after new road data

// Districts.kt, from assets/districts.json
enum class DistrictType { CITY, COUNTY }
class Ring(val lat: DoubleArray, val lon: DoubleArray)
class District(val id: String, val name: String, val type: DistrictType?, val polygons: List<List<Ring>>) { fun near(lat, lon, margin): Boolean }
class Districts(val attribution: String, val all: List<District>) { fun of(id): District?; fun near(lat, lon, margin = 1000.0): List<District>; companion { fun parse(text) } }

// Map
enum class MapDetail(val from: Int) { DISTRICTS, COLLECTED, MAJOR_STREETS, STREETS, ALL; companion { val ROADS_FROM = 10; fun at(zoom: Double) } }
object MapJson { const val EMPTY; fun districts(districts, state: (District) -> String): String; fun lines(lines: List<List<Int>>): String }

// Small helpers
object Versions { fun isNewer(latest: String, current: String): Boolean }
object Dates { fun date(millis, locale): String; fun dateTime(millis, locale): String; fun age(millis, now): Age? }
object Changelog { fun parse(text: String): List<ChangelogRelease> }
object Sounds { const val RATE, GLOW_SECONDS, GREAT_GLOW_SECONDS; fun glow(): ShortArray; fun greatGlow(): ShortArray; fun place(rank, rare = false): ShortArray }
object PlaceMotion { fun steam(t): Float; val steamPuffs; const val EXPRESS_PASS, AEROPLANE_PASS, HORN_START, HORN_END, LIGHTNING, MOWER_START, …; val churchStrokes, doorBell, alphornNotes, … }
object AppLanguages { val SHIPPED = listOf("de", "en"); fun locale(chosen: String?, system: List<Locale>): Locale }
```

Test helper `RoadFixture`: `road(0 to 0, 50 to 0, name = "X", kind = …, municipality = 0)` in metres, `file()`, `RoadFixture.walk(…)`.

## app

```kotlin
class RouteQuestApp : Application { val settings: AppSettings; val districts: Districts; val celebrations: Celebrations; fun showRankIcon(rank = 0) }   // context.app
class AppSettings { language, theme, dynamicColors, kinds, hardcore, movement, accuracy, saveTracks, onlineMap, updateCheck, introduced,
    confetti, celebrationSound, vehicleSounds, haptics, game, streak, rankIcon }
fun appLocale(chosen: String?): Locale;  fun Context.inAppLanguage(): Context
enum class Page { MAP, RECORD, PROGRESS, REGIONS, TRACKS, SETTINGS }      // MainScreen.kt opens them
object UpdateCheck { const val REPO; const val RELEASES_PAGE; fun latestTag(): String? }   // blocks

// Components.kt, Controls.kt, Motion.kt, Theme.kt
SubPage(title, onBack, modifier, actions) { … };  EmptyState(icon, text);  AppCard { … };  FilledRow(modifier) { … };  rowColors()
SymbolIcon(id, description, modifier, size, tint);  formatDate(millis): String;  districtName(district): String
PillButton(text, onClick, modifier, kind = PillKind.Tonal, icon, enabled);  ToolButton(icon, description, onClick, modifier, active, enabled)
ChoiceGroup(options: List<Choice<T>>, selected, onSelect);  SettingToggle(icon, title, checked, onChange, short, more)
InfoButton(title, text);  InfoLink;  InfoChip;  InfoRow(icon, text, modifier, onClick, trailing);  LinkRow(icon, title, onClick)   // opens a page
ProgressBar(fraction);  Reveal(visible) { … };  Modifier.softSize();  rememberMotion();  slideTransition(motion, order)
Spacing.tiny/small/medium/large;  MapSizes;  isDark(mode)

// Celebrations.kt, RankRoad.kt, SettingsPage.kt: they follow the settings themselves
class Celebrations { fun big(); fun small(); fun ride() };  rememberTick(): () -> Unit   // CelebrationLayer() is already in MainScreen
RankRoad(current, from: List<String>, share, missing: String?, modifier);  rankName(rank): Int   // string resource
SettingsPage(onBack)   // a list of pages (private enum SettingsGroup, parent = opened from another page);  SectionTitle(title)
DesignGallery()   // debug builds only, a page of the settings under "Data and about"

// RoadMap.kt, BaseMap.kt, MapPage.kt
data class RoadMapContent(val districts: String, val missing: String, val collected: String)   // GeoJSON from MapJson
const val DISTRICT_EMPTY, DISTRICT_STARTED, DISTRICT_COMPLETE
rememberRoadMapState(content, online, start = GERMANY, onDistrict: (String) -> Unit): MapState;  RoadMap(state, modifier);  MapAttribution(online)
```
