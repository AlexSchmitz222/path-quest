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

// Tracks.kt
object Tracks {
    fun clean(segments: List<Segment>, movement: Movement): List<Segment>
    fun length(segments): Double;  fun duration(segments): Long?;  fun averageSpeed(segments): Double?   // m, ms, m/s
    fun simplify(segment: Segment, tolerance: Double): Segment
    fun trimEnds(segments, radius: Double = 200.0): List<Segment>   // hides the start and end before sharing
}

// Gpx.kt
enum class GpxProblem { NOT_XML, NOT_GPX, NO_TRACK }
class GpxException(val problem: GpxProblem, cause: Throwable? = null) : Exception
data class GpxNotes(skippedPoints, pointsWithoutTime, routes, waypoints: Int = 0)
data class GpxTrack(val name: String?, val movement: Movement?, val segments: List<Segment>)
data class GpxFile(val tracks: List<GpxTrack>, val notes: GpxNotes)
object Gpx { fun read(input: InputStream): GpxFile; fun write(track: Track): String }   // read leaves input open

// Accuracy.kt
enum class Accuracy(val id: String) { SAVING, BALANCED, PRECISE; fun seconds(movement): Int; companion { val DEFAULT; fun of(id): Accuracy? } }

// RoadPiece.kt
enum class RoadKind(val id: String) { STREET, TRACK, PATH, RAIL; companion { fun of(id): RoadKind? } }
data class RoadPiece(val id: Int, val kind: RoadKind, val meters: Double, val municipality: String, val street: String?)
data class Line(val kind: RoadKind, val e5: List<Int>) { fun meters(): Double }   // lat, lon, lat, lon … in 1/100 000 degree

// RoadFile.kt: an edge runs from junction to junction and consists of pieces
class RoadFileException(message, val newer: Boolean) : Exception
class RoadFile {
    val district: String; val municipalities: List<String>; val edgeCount: Int; val pieceCount: Int
    val latE5: IntArray; val lonE5: IntArray
    fun kind(edge); fun oneway(edge); fun beside(edge); fun major(edge); fun allows(edge, movement)   // beside: matched, not counted; TRAIN: only RAIL
    fun municipality(edge): String; fun name(edge): String?
    fun pieces(edge): IntRange; fun edge(piece): Int; fun points(piece): IntRange   // indices into latE5, lonE5
    fun counted(piece): IntArray; fun line(piece): Line; fun meters(piece): Double; fun countedPieces(): List<RoadPiece>
    fun piecesOf(lines: Set<Line>): Set<Int>   // stored lines -> counted pieces; unknown lines are left out
    companion { const val E5 = 100_000.0; fun read(input: InputStream): RoadFile }   // throws RoadFileException
}

// Matching
class RoadNetwork(val files: List<RoadFile>, val movement: Movement)
class Matcher(network: RoadNetwork) { fun collect(segment: Segment): Map<Int, Set<Int>> }   // index in files -> counted pieces
// Collector.kt: a journey through several districts, some of them not loaded
interface RoadSource { fun has(district: String): Boolean;  fun file(district: String): RoadFile? }
data class Found(val lines: Map<String, Set<Line>>, val waiting: Map<String, List<Segment>>, val inside: Boolean, val outside: Boolean) { operator fun plus(other): Found }
class Collector(districts: Districts, movement, kinds: Set<RoadKind>, roads: RoadSource) {   // keeps the network between calls
    fun collect(segment: Segment): Found;  fun collectWaiting(waiting: Waiting): Found
}
fun Segment.toWaiting(movement, startMillis: Long): List<WaitingPoint>;  fun Waiting.track(): List<Segment>
object Relocation { fun find(file: RoadFile, lines: Collection<Line>, before: RoadFile? = null): Set<Int> }   // after new road data

// Progress.kt: municipality and area ids are Strings, never assume their length
data class AreaSum(streetMeters, trackMeters, pathMeters, railMeters: Double = 0.0, streets: Int = 0) {
    operator fun plus(other): AreaSum;  fun meters(kind): Double;  val meters: Double;  fun only(kinds: Set<RoadKind>): AreaSum
}
data class AreaProgress(val area: String, val done: AreaSum, val total: AreaSum?, val full: Set<RoadKind> = emptySet()) {
    fun share(kind): Double?;  fun percent(kind): Int?
}
enum class AreaState { EMPTY, STARTED, COMPLETE }
object Progress {
    const val STREET_DONE, AREA_DONE, GAP_FROM, VISITED_METERS
    fun done(pieces: List<RoadPiece>, collected: Set<Int>): Map<String, AreaSum>;  fun total(pieces): Map<String, AreaSum>   // per municipality
    fun areas(done, total: Map<String, AreaSum>?, areaOf: (String) -> String): List<AreaProgress>
    fun gaps(pieces, collected): Set<Int>;  fun state(area: AreaProgress, kinds: Set<RoadKind>, hardcore: Boolean): AreaState
}

// Totals.kt, Stickers.kt, Ranks.kt
data class RecordingSummary(val meters: Double, val epochDay: Long, val night: Boolean, val border: Boolean)
data class Totals(recordings, meters, longestMeters, activeDays, streak, bestStreak, lastActiveDay: Long?, night, border) {
    fun plus(recording: RecordingSummary): Totals;  fun currentStreak(today: Long): Int
}
enum class StickerFamily(val id: String, val steps: List<Int>) { RECORDINGS, DISTANCE, LONGEST, NETWORK, STREETS, MUNICIPALITY, VISITED, STREAK, DAYS, NIGHT, BORDER }
data class Sticker(val family: StickerFamily, val step: Int) { val id: String }
object Stickers {
    val all: List<Sticker>;  fun of(id: String): Sticker?
    fun value(family, totals: Totals, municipalities: List<AreaProgress>): Double   // municipalities: one entry each, not areas
    fun earned(totals, municipalities, earned: Set<String>): Set<String>
}
object Ranks { val thresholds: List<Int>; fun of(collectedMeters: Double): Int; fun missingMeters(collectedMeters: Double): Double? }

// UserData.kt, DataStore.kt, DataBundle.kt
data class RegionData(val region: String, val lines: Set<Line>, val done: Map<String, AreaSum>)
data class State(val totals: Totals, val stickers: Set<String>, val lastRecording: Long)
data class Pending(val recording: Long, val savedMillis: Long, val summary: RecordingSummary, val lines: Map<String, Set<Line>>, val trackId: String?)
data class Waiting(val id: String, val recording: Long, val region: String, val movement: Movement, val epochDay: Long, val segments: List<List<WaitingPoint>>)
data class WaitingPoint(val latE5: Int, val lonE5: Int, val seconds: Int, val accuracy: Int?)
class StorageException(val file: String, val newer: Boolean, cause: Throwable? = null) : Exception
data class Unreadable(val file: String, val newer: Boolean)   // file such as "tracks/t1.json"
class DataStore(dir: File) {   // JSON packed with gzip, plain JSON is read too; one instance per folder; bad ids throw IllegalArgumentException
    fun state(): State;  fun region(id): RegionData;  fun regions(): List<String>
    fun addLines(region, lines: Set<Line>);  fun removeLines(region, lines: Set<Line>);  fun removeKind(kind)
    fun addPending(lines: Map<String, Set<Line>>)   // does nothing without a pending recording
    fun unreadable(): List<Unreadable>;  fun removeUnreadable(file)   // tracks() and waiting() leave these out
    fun replaceRegion(data);  fun setDone(region, done: Map<String, AreaSum>);  fun addStickers(ids: Set<String>)
    fun nextRecording(): Long;  fun pending(): Pending?;  fun setPending(pending);  fun keepPending();  fun discardPending()
    fun waiting(): List<Waiting>;  fun addWaiting(waiting);  fun removeWaiting(id)
    fun tracks(): List<Track>;  fun saveTrack(track);  fun deleteTrack(id);  fun deleteAllTracks()
    fun applyDeadlines(nowMillis: Long, today: Long)   // also removes left over temporary files
}
object DataBundle { fun export(store, includeTracks: Boolean): String;  fun import(store, text: String) }   // StorageException, JsonException

// Districts.kt, from assets/districts.json
enum class DistrictType { CITY, COUNTY }
class Ring(val lat: DoubleArray, val lon: DoubleArray)
class District(val id: String, val name: String, val type: DistrictType?, val polygons: List<List<Ring>>) { fun near(lat, lon, margin): Boolean }
class Districts(val attribution: String, val all: List<District>) { fun of(id): District?; fun near(lat, lon, margin = 1000.0): List<District>; companion { fun parse(text) } }

// Map
enum class MapDetail(val from: Int) { DISTRICTS, COLLECTED, MAJOR_STREETS, STREETS, ALL; companion { val ROADS_FROM = 10; fun at(zoom: Double) } }
object MapJson { const val EMPTY; fun districts(districts, state: (District) -> String): String; fun lines(lines: List<List<Int>>): String }

// AreaKeys.kt, Measures.kt
object AreaKeys { fun district(municipality: String): String; fun state(area: String): String }
object Measures { fun length(meters: Double, locale): String; fun speed(metersPerSecond: Double, locale): String; fun duration(millis: Long): String }

// RoadIndex.kt, RoadLibrary.kt
data class Municipality(val name: String, val total: AreaSum)
data class RoadRegion(val id: String, val name: String, val bytes: Long, val sha256: String, val municipalities: Map<String, Municipality>)
class RoadIndex(val regions: Map<String, RoadRegion>, val files: String?) { val municipalities; companion { const val NAME; fun parse(text) } }   // JsonException
fun interface RoadServer { fun open(url: String): InputStream }   // FileNotFoundException if missing, else IOException
enum class RoadProblem { OFFLINE, NO_DATA, APP_TOO_OLD, DAMAGED, NO_SPACE };  class RoadLoadException(val problem: RoadProblem) : Exception
data class LoadedRoads(val district: String, val bytes: Long, val kept: Boolean)
class RoadLibrary(kept: File, automatic: File, address: String, server: RoadServer) : RoadSource {   // one per app; address ends in "/"
    val index: RoadIndex?; val host: String; fun loadIndex(): RoadIndex; fun loaded(): List<LoadedRoads>
    fun current(district: String): Boolean?   // null also if the index does not have the district
    fun load(district: String, keep: Boolean, progress: (Long) -> Unit = {}, replace: (before: RoadFile?, after: RoadFile) -> Unit = { _, _ -> })
    fun keep(district: String); fun delete(district: String); fun tidy(needed: Set<String>, limit: Long = AUTOMATIC_LIMIT)
}   // loading and reading block; the failures of load and loadIndex are RoadLoadException

// RoadBook.kt: the only way the app changes what was collected; never on the main thread
data class Gain(val meters: Double, val streets: Int, val districts: List<String>, val stickers: List<Sticker>, val rank: Int?) { val empty: Boolean }
class Overview { val done: Map<String, AreaSum>; val total: Map<String, AreaSum>?; val names; val totals: Totals; val stickers: Set<String>; val meters: Double; val rank: Int; fun areas(areaOf) }
class RegionLines(val stored: Set<Line>, val pending: Set<Line>) { val all: Set<Line> }
class RoadBook(store: DataStore, districts: Districts, library: RoadLibrary, kinds: () -> Set<RoadKind>, hardcore: () -> Boolean, changed: () -> Unit) {
    fun open(nowMillis: Long, today: Long): Gain;  fun settle(): Gain;  fun needed(): Set<String>
    fun overview(): Overview;  fun regions(): Set<String>;  fun lines(region: String): RegionLines
    fun preview(): Gain?;  fun keep(): Gain;  fun discard()
    fun add(lines: Map<String, Set<Line>>): Gain;  fun remove(region, lines: Set<Line>): Removed;  fun undo(removed: Removed);  fun removeKind(kind)
    fun wait(recording: Long, movement, epochDay: Long, startMillis: Long, parts: Map<String, List<Segment>>)   // recording 0: imported
    fun replace(before: RoadFile?, after: RoadFile);  fun import(text: String): Gain
}

// Small helpers
// Growing map and glow
enum class MapPart { FOLD, GROUND, SIDE, MAIN, STAND, TOP }
class MapShape(part, rank: Int?, rare: Boolean?, group: String?, landmark, footX: Float?, footY: Float?, paint, width: Float?, round, dash, path)
class MapBox(x, y, width: Float)
object RankMap { const val SIZE; val boxes; fun parse(text): List<MapShape>; fun coloured(road, index, count, rank, share): Float; fun rare(last, roll): Boolean }
data class Pose(dx, dy, angle, sx, sy: Float, pivotX, pivotY: Float?, alpha);  class Scene(groups: Map<String, Pose>, notes, rain, smoke, horn, arcs, mownTo)
object PlacePose { fun seconds(rank, rare): Float; fun of(rank, rare, t: Float?): Scene }   // t = null: at rest
class GlowNet(near, margin, midX, midY, minX, minY, maxX, maxY, rings);  class GlowFrame(dark, x, y, width, fronts, tail, all)
object Glow {   // metres (or map units); the light depends on the distance to the densest area only
    const val NEAR_METRES, SECONDS, GREAT_SECONDS;  fun metres(lines: Collection<Line>): List<FloatArray>
    fun net(lines, near, margin = 1.1f): GlowNet?;  fun frame(net, great, t, aspect): GlowFrame?;  fun light(frame, distance): Float
    fun ring(distance, near): Int;  fun distance(ring, near): Float
}

object Versions { fun isNewer(latest: String, current: String): Boolean }
object Dates { fun date(millis, locale): String; fun dateTime(millis, locale): String; fun age(millis, now): Age? }
object Changelog { fun parse(text: String): List<ChangelogRelease> }
object Sounds { const val RATE, GLOW_SECONDS, GREAT_GLOW_SECONDS; fun glow(): ShortArray; fun greatGlow(): ShortArray; fun place(rank, rare = false): ShortArray }
object PlaceMotion { fun steam(t): Float; val steamPuffs; const val EXPRESS_PASS, AEROPLANE_PASS, HORN_START, HORN_END, LIGHTNING, MOWER_START, …; val churchStrokes, doorBell, alphornNotes, … }
object AppLanguages { val SHIPPED = listOf("de", "en"); fun locale(chosen: String?, system: List<Locale>): Locale }
```

Test helpers `RoadFixture(district, municipalities)`: `road(0 to 0, 50 to 0, name = "X", kind = …, municipality = 0)` in metres,
`bytes()`, `file()`, `RoadFixture.walk(…)`; `FakeServer`: `publish(bytes…)` puts road files and their index on it.

## app

```kotlin
class RouteQuestApp : Application {   // context.app
    val settings: AppSettings; val districts: Districts; val celebrations: Celebrations; fun showRankIcon(rank = 0)
    val scope: CoroutineScope; val store: DataStore; val library: RoadLibrary; val book: RoadBook   // the last three never on the main thread
    val loader: RoadLoader; var changes: Int; var damaged: StorageException?; val agreedHost: String
    suspend fun <T> read(default: T, block: () -> T): T   // on IO; a StorageException gives default and sets damaged
    fun report(e: StorageException);  fun opened();  fun celebrate(gain: Gain)
}
object RoadServerHttp : RoadServer
class RoadLoader(app) {   // main thread; queue, progress, problem, failed and searching are Compose state
    val queue: List<String>; val progress: Float; val problem: RoadProblem?; val failed: List<String>; val searching: Boolean
    fun load(districts: Collection<String>, keep: Boolean);  fun cancel();  fun retry();  fun dismiss()
    fun refreshIndex();  fun automatic();  fun keep(district: String);  fun delete(district: String)
}
RegionsPage(onBack)
class AppSettings { language, theme, dynamicColors, kinds, hardcore, movement, accuracy, saveTracks, onlineMap, updateCheck, introduced,
    confetti, celebrationSound, surpriseSounds, haptics, game, streak, rankIcon, shownRank,
    autoRoads, roadsHost }
fun appLocale(chosen: String?): Locale;  fun Context.inAppLanguage(): Context
enum class Page { MAP, RECORD, PROGRESS, REGIONS, TRACKS, SETTINGS }      // MainScreen.kt opens them
object UpdateCheck { const val REPO; const val RELEASES_PAGE; fun latestTag(): String? }   // blocks

// Components.kt, Controls.kt, Motion.kt, Theme.kt
SubPage(title, onBack, modifier, actions) { … };  ListPage(title, onBack, modifier, actions, state) { LazyListScope };  stateName(id): String;  EmptyState(icon, text);  AppCard { … };  FilledRow(modifier) { … };  rowColors()
SymbolIcon(id, description, modifier, size, tint);  formatDate(millis): String;  districtName(district): String
PillButton(text, onClick, modifier, kind = PillKind.Tonal, icon, enabled);  ToolButton(icon, description, onClick, modifier, active, enabled)
ChoiceGroup(options: List<Choice<T>>, selected, onSelect);  SettingToggle(icon, title, checked, onChange, short, more)
InfoButton(title, text);  InfoLink;  InfoChip;  InfoRow(icon, text, modifier, onClick, trailing);  LinkRow(icon, title, onClick)   // opens a page
ProgressBar(fraction);  Reveal(visible) { … };  Modifier.softSize();  rememberMotion();  slideTransition(motion, order)
Spacing.tiny/small/medium/large;  MapSizes;  isDark(mode)

// Celebrations.kt, RankMapView.kt, SettingsPage.kt: they follow the settings themselves
class Celebrations { fun big(); fun small(); fun glow(great = false); var roads: suspend () -> Collection<Line> }   // package 8 sets roads
rememberTick(): () -> Unit   // CelebrationLayer() (confetti and glow) is already in MainScreen
RankView(rank, share, collected: String, missing: String?, shown, onShown: (Int) -> Unit, modifier)   // shown: AppSettings.shownRank
RankMapPicture(rank, share, shown, onShown, modifier);  rankName(rank): Int   // string resource
class SoundClock(context, samples: ShortArray?, volume) { fun seconds(frameNanos): Float; fun stop() };  Modifier.swipeCode(onCode)
MapColours.of(dark);  GlowColours.of(dark)   // Theme.kt, fixed colours
SettingsPage(onBack)   // a list of pages (private enum SettingsGroup, parent = opened from another page);  SectionTitle(title: Int or String)
DesignGallery()   // debug builds only, a page of the settings under "Data and about"

// RoadMap.kt, BaseMap.kt, MapPage.kt
data class RoadMapContent(val districts: String, val missing: String, val collected: String)   // GeoJSON from MapJson
const val DISTRICT_EMPTY, DISTRICT_STARTED, DISTRICT_COMPLETE
rememberRoadMapState(content, online, start = GERMANY, onDistrict: (String) -> Unit): MapState;  RoadMap(state, modifier);  MapAttribution(online)
```
