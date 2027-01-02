<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# What exists

Signatures only; the comments in the files explain more. Packages: `io.github.alexschmitz222.pathquest` (`app/`) and
`….pathquest.core` (`core/`).

## core

```kotlin
// Json.kt: values are Map<String, Any?>, List<Any?>, String, Double, Boolean or null. Every number is read as Double.
class JsonException(message: String) : Exception
object Json { fun parse(text: String): Any?; fun parse(text, lists: Set<String>, element: (list: String, value: Any?) -> Unit): Any?; fun write(value: Any?, indent: Int = 0): String }   // writes Int, Long, Double too

// Track.kt, Geo.kt
enum class Movement(val id: String, val maxSpeed: Double, val maxGap: Int) { CAR, BIKE, WALK, TRAIN; companion { fun of(id): Movement? } }
data class TrackPoint(val lat: Double, val lon: Double, val millis: Long?, val accuracy: Float? = null)
typealias Segment = List<TrackPoint>
data class Track(val id: String, val movement: Movement, val name: String?, val segments: List<Segment>) { val start: Long?; val duration: Long? }
data class TrackInfo(val id, val movement, val name: String?, val start: Long?, val meters: Double, val duration: Long?)   // a row of a list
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

// Recorder.kt, RecordingSession.kt
enum class RecordingPhase { RUNNING, RESTING, PAUSED, ENDED }
class Block(val legs: List<Leg>, val last: Long) { val segments: List<Segment> }
class Recorder(chosen: Movement?, zone: ZoneId, canWake: Boolean, guess: MovementGuess? = null) {   // knows no clock: times are milliseconds that never jump
    val automatic: Boolean   // with guess: ENDED instead of PAUSED, moved() does nothing
    val movement: Movement   // automatic: may change with every point, and with it Accuracy.seconds
    val metersBy: Map<Movement, Double>; val mainMovement: Movement
    val phase: RecordingPhase; val meters: Double; val seconds: Long; val speed: Double?; val night: Boolean; val points: List<TrackPoint>
    val restingPlace: TrackPoint?   // the last position, also after the end; AutoStart.rested waits there for the next journey
    fun add(point: TrackPoint): Block?;  fun moved(now: Long);  fun check(now: Long);  fun nextCheck(): Long;  fun finish(): Block?
    fun cannotWake()   // the motion sensor failed
    fun restore(meters: Double, seconds: Long, night: Boolean, countedUntil: Long, points: List<TrackPoint>, metersBy = emptyMap())
}
enum class RecordingResult { PENDING, TOO_SHORT }
class Batching { val allowed: Boolean; fun requested(batched, now); fun heard(millis, now); fun check(now); fun nextCheck(): Long }   // false once batches stay away: 90 s, after a first batch 5 min
class RecordingSession {   // one thread, not the main one; calls may throw a StorageException
    val recorder: Recorder
    fun add(point, onBlock: () -> Unit = {});  fun moved(now);  fun check(now);  fun save(nowMillis);  fun dropTrack(nowMillis);  fun dropKind(kind, nowMillis);  fun finish(nowMillis): RecordingResult
    fun discard()   // instead of finish: leaves nothing, only deletes
    companion object {
        fun start(store, book, districts, library: RoadSource, kinds, movement: Movement?, saveTrack, zone, canWake, nowMillis, today,
            points: List<TrackPoint> = emptyList()): RecordingSession   // movement null: automatic, points from AutoStart.add; applies the deadlines
        fun resume(store, book, districts, library: RoadSource, kinds, saveTrack, zone, canWake): RecordingSession?
    }   // start replaces an interrupted one: resume or delete it first
}

// CrashReport.kt
data class CrashReport(millis, kind: Kind /* CRASH, NATIVE_CRASH, NOT_RESPONDING */, app, device, trail: List<String>, trace) {
    fun summary();  fun text();  fun forSending(): CrashReport   // without messages, the time rounded to its day (UTC)
    fun issueUrl(base, maxLength = MAX_URL): String   // of forSending()
    companion object { fun withoutMessages(trace);  fun trim(trace);  fun parse(text): CrashReport? }
}
fun <T> newExits(exits: List<T>, last: Long?, time: (T) -> Long): List<T>
class Trail(capacity = 30) { fun add(event);  fun snapshot(): List<String> }   // any thread
class CrashFiles(directory: File, keep = 5) { fun save(report);  fun all();  fun unseen(): CrashReport?;  fun markSeen();  fun clear() }

// AutoStart.kt: when an automatic recording begins; same clock as Recorder
enum class StandbyPhase { WAITING, PROBING, HELD }   // receiver on only while PROBING
enum class SearchEnd { NO_RECEPTION, NOT_TRAVELLING }
enum class LeavingSign { WIFI_LOST, AUDIO, CHARGER }   // from LeavingSigns in app/
class AutoStart(searched: (millis: Long) -> Unit = {}, inVain: (SearchEnd) -> Unit = {}) {   // searched: how long the receiver ran, once per search; inVain: one that began nothing
    val phase: StandbyPhase; val since: Long; val lastMoved: Long?; val startedBy: LeavingSign?   // since: two searches in a row differ only in this; startedBy: null if only a movement told
    var charging: Boolean   // the pauses stay short
    fun moved(now);  fun sign(kind, now)   // a sign begins a search even in a pause
    fun wifi(connected, now)   // every new connection, and the end of the last one: both end a pause
    fun rested(place: TrackPoint?)   // where the phone rests after a recording
    fun add(point, speed: Float? = null): List<TrackPoint>?   // not null: begin a recording with these; then WAITING again. Each call can also end a search
    fun check(now);  fun nextCheck(): Long   // also the end of a pause, if a movement goes on
    fun pausedUntil(now): Long?   // the pause after a search in vain, or the break after hold
    fun stop(now);  fun hold(now)   // stop: the receiver goes off for another reason; hold: after stopping or discarding by hand
    companion { const val SPEED_ACCURACY }   // a speed that is less certain is given as null
}
// StandbyLog.kt: what automatic recording did since the process began; only in memory, at most 30 events, no places
class StandbyLog {   // immutable: every change gives a new one
    val lastStart: Long?;  fun started(at, sign: LeavingSign?);  fun searched(at, end: SearchEnd);  fun checked(at, readiness: Readiness?)   // null: switched off
    fun since(time): List<Event>   // newest first
    sealed interface Event { val from: Long; val until: Long? };  Started(from, sign);  Searched(from, until, end, count);  NotReady(from, until, why)   // until null: goes on
}
// Readiness.kt: whether automatic recording would really begin one now; the first problem counts. AppSettings stores the names
enum class Readiness { ENDED, NOT_ALLOWED, NO_SENSOR, INTERRUPTED, LOCATION_OFF, LOCATION_ASLEEP, HELD, READY }
class StandbyFacts(ended = false, allowed = true, sensorWorks = true, interrupted = false, locationOn = true, locationAwake = true, held = false) { val readiness: Readiness }
data class SearchUse(days) { fun on(epochDay): Day;  fun plus(epochDay, millis): SearchUse;  fun text(): String;  companion { fun of(text): SearchUse? }
    data class Day(epochDay, searches, millis) { val minutes: Int } }   // sums of the last day with a search and the one before

// MovementGuess.kt
class Leg(val movement: Movement, val known: Boolean, val points: List<TrackPoint>) { val segments: List<Segment> }   // cleaned; not known: road data has to tell
class Fit(val meters: Double, val points: Int, val of: Int);  fun interface RoadFit { fun fit(movement, segments): Fit }
class MovementGuess(roads: RoadFit) { fun legs(points, before: Leg?): List<Leg>;  fun rough(points, before): List<Leg>;  fun late(points, before): List<Leg> }

// Accuracy.kt
enum class Accuracy(val id: String) { SAVING, BALANCED, PRECISE; fun seconds(movement): Int; companion { val DEFAULT; fun of(id): Accuracy? } }

// Pace.kt: seconds between two positions; by car and train the faster the shorter, and shorter on a charger
class Pace(accuracy) { fun heard(speed: Double?, now);  fun seconds(movement, charging): Int }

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
class Matcher(network: RoadNetwork, tuning: Tuning = Tuning.of(network.movement)) { fun collect(segment: Segment): Map<Int, Set<Int>>;  fun distances(segment): List<Double> }   // index in files -> counted pieces; metres to the way found
Matcher.Tuning(…, val spread: Double) { fun spacing(accuracy: Float?): Double }   // metres between two points used; on foot more with a poor accuracy
// Collector.kt: a journey through several districts, some of them not loaded
interface RoadSource { fun has(district: String): Boolean;  fun file(district: String): RoadFile? }
data class Found(val lines: Map<String, Set<Line>>, val waiting: Map<String, List<Segment>>, val inside: Boolean, val outside: Boolean) { operator fun plus(other): Found }
class Collector(districts: Districts, movement, kinds: Set<RoadKind>, roads: RoadSource) {   // keeps the network between calls
    fun collect(segment: Segment): Found;  fun collectWaiting(waiting: Waiting): Found;  fun collectWaiting(segments): Found;  fun fit(segments): Fit
}
class Collectors(districts, kinds, roads: RoadSource) : RoadFit { fun of(movement): Collector }   // one per journey
fun Segment.toWaiting(movement: Movement?, startMillis: Long): List<WaitingPoint>;  fun Waiting.track(): List<Segment>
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
    fun gaps(pieces, collected): Set<Int>;  fun state(area: AreaProgress, kinds: Set<RoadKind>, hardcore: Boolean): AreaState;  fun judged(municipality: AreaProgress, kinds): Set<RoadKind>   // the kinds for state()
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
    fun highest(earned: Set<String>): List<Sticker>   // the best earned one of each family
    fun next(totals, municipalities, earned: Set<String>, without: Set<StickerFamily> = emptySet()): Pair<Sticker, Double>?   // closest open one, 0..1
}
object Ranks { val thresholds: List<Int>; fun of(collectedMeters: Double): Int; fun share(collectedMeters: Double): Float; fun missingMeters(collectedMeters: Double): Double? }

// UserData.kt, DataStore.kt, DataBundle.kt
data class RegionData(val region: String, val lines: Set<Line>, val done: Map<String, AreaSum>)
data class State(val totals: Totals, val stickers: Set<String>, val lastRecording: Long)
data class Pending(val recording: Long, val savedMillis: Long, val summary: RecordingSummary, val lines: Map<String, Set<Line>>, val trackId: String?,
    val stickers: Set<String>? = null, val done: Map<String, Map<String, AreaSum>> = emptyMap())   // the last recording: counts, but can be discarded; stickers null: nobody was told yet; done: with what is stored
data class Waiting(val id: String, val recording: Long, val region: String, val movement: Movement?, val epochDay: Long, val segments: List<List<WaitingPoint>>)   // null: the roads tell it
data class WaitingPoint(val latE5: Int, val lonE5: Int, val seconds: Int, val accuracy: Int?)
data class OpenRecording(number: Long, movement, epochDay, savedMillis: Long, meters: Double, seconds: Long, night, inside, outside: Boolean,
    lines: Map<String, Set<Line>>, track: List<Segment>?, countedUntil: Long, points: List<TrackPoint>,
    automatic: Boolean = false, metersBy: Map<Movement, Double> = emptyMap())   // recording.json
class StorageException(val file: String, val newer: Boolean, cause: Throwable? = null, val failedWrite: Boolean = false, val failedRead: Boolean = false) : Exception {
    val problem: StorageProblem?; val systemMessage: String?   // why a write, delete or opening failed; null: the file is damaged or newer
}
enum class StorageProblem { FULL, DENIED, DEVICE, OTHER; companion { fun of(error: IOException); fun message(error: IOException): String } }   // never a path
data class Unreadable(val file: String, val newer: Boolean)   // file such as "tracks/t1.json"
class DataStore(dir: File) {   // JSON packed with gzip, plain JSON is read too; one instance per folder; bad ids throw IllegalArgumentException
    fun state(): State;  fun region(id): RegionData;  fun regions(): List<String>
    fun addLines(region, lines: Set<Line>);  fun removeLines(region, lines: Set<Line>);  fun removeKind(kind)
    fun addPending(lines: Map<String, Set<Line>>)   // does nothing without a pending recording
    fun unreadable(): List<Unreadable>;  fun removeUnreadable(file)   // tracks() and waiting() leave these out
    fun unreadableTracks(): List<Unreadable>;  fun unreadableWaiting(): List<Unreadable>   // only the one or the other, quicker
    fun setAside(file: String)   // damaged state, pending, recording or district file -> "<file>.damaged"; other names: nothing
    fun replaceRegion(data);  fun setDone(region, done: Map<String, AreaSum>);  fun addStickers(ids: Set<String>)
    fun nextRecording(): Long;  fun pending(): Pending?;  fun setPending(pending);  fun keepPending();  fun discardPending()
    fun hasOpenRecording(): Boolean   // only looks for the file, fine on the main thread
    fun openRecording(): OpenRecording?;  fun saveOpenRecording(open);  fun deleteOpenRecording();  fun dropOpenTrack()
    fun waiting(): List<Waiting>;  fun addWaiting(waiting);  fun removeWaiting(id)
    fun tracks(): List<Track>;  fun saveTrack(track);  fun deleteTrack(id);  fun deleteAllTracks()
    fun trackIds(): List<String>;  fun track(id: String): Track?   // one at a time, so that not all points are held
    fun trackInfo(id: String): TrackInfo?   // remembered until the track changes
    fun applyDeadlines(nowMillis: Long, today: Long)   // also removes left over temporary files and a damaged recording set aside 30 days ago
}
object DataBundle { const val NAME; fun export(store, includeTracks: Boolean): String;  fun trackCount(text): Int;  fun import(store, text: String, includeTracks: Boolean) }   // StorageException (file NAME: about the text), JsonException

// Districts.kt, from assets/districts.json
enum class DistrictType { CITY, COUNTY }
class Ring(val lat: DoubleArray, val lon: DoubleArray)
class District(val id: String, val name: String, val type: DistrictType?, val polygons: List<List<Ring>>) { fun near(lat, lon, margin): Boolean }
class Districts(val all: List<District>) { fun of(id): District?; fun near(lat, lon, margin = 1000.0): List<District>; fun within(area: MapArea): List<District>; companion { fun parse(text) } }

// Map
enum class MapDetail(val from: Int) { DISTRICTS, COLLECTED, MAJOR_STREETS, STREETS, ALL; companion { val ROADS_FROM = 10; fun at(zoom: Double) } }
object MapJson { const val EMPTY; fun districts(districts, state: (District) -> String): String; fun lines(lines: List<List<Int>>): String; fun point(lat, lon): String }

// MapLines.kt: what the map draws close up; lines are like Line.e5
data class MapArea(val south, west, north, east: Int) { fun wider(share): MapArea; operator fun contains(other); fun contains(lat: Int, lon: Int); companion { fun of(south, west, north, east: Double); fun around(lines: Collection<Line>): MapArea? } }
object MapFit { fun zoom(south, west, north, east, width, height): Double; fun area(lat, lon, zoom, width, height): MapArea }   // degrees and dp; the zoom at which it just fits, and what is in sight at a zoom
data class MapTarget(val area: MapArea, val lat: Int, val lon: Int, val detail: MapDetail = COLLECTED) { companion { fun of(lines: Collection<Line>): MapTarget?;  fun of(file: RoadFile, municipality: String): MapTarget? } }   // the point on a line nearest to the middle; shown at least so close that detail shows
// PlaceSearch.kt
data class Place(val name: String, val district: String, val municipality: String?)   // municipality null: the district itself
class PlaceSearch(districts: Districts, index: RoadIndex?) { fun find(query: String, limit: Int): List<Place> }
object MapLines {
    const val MARGIN, MAX_LINES
    fun metersPerDp(zoom, lat): Double;  fun tolerance(zoom, lat): Double   // metres
    fun collected(lines: Collection<Line>, area, tolerance): List<List<Int>>
    fun missing(file, kinds, detail: MapDetail, area, tolerance): List<List<Int>>;  fun gaps(file, collected: Set<Int>, area): List<List<Int>>
    fun nearest(file, kinds, detail, lat, lon, within): Int?;  fun distance(file, piece, lat, lon): Double
    fun section(file, piece, collected: Set<Int>): Set<Int>   // up to the next junctions, collected or missing like the piece
}

// AreaKeys.kt, Measures.kt
object AreaKeys { fun district(municipality: String): String; fun state(area: String): String; fun country(area: String): String }
object Measures { fun length(meters: Double, locale): String; fun goal(kilometers: Int, locale): String; fun count(count: Int, locale): String; fun speed(metersPerSecond: Double, locale): String
    fun duration(millis: Long): String }

// RoadIndex.kt, RoadLibrary.kt
data class Municipality(val name: String, val total: AreaSum)
data class RoadRegion(val id: String, val name: String, val bytes: Long, val sha256: String, val municipalities: Map<String, Municipality>)
class RoadIndex(val regions: Map<String, RoadRegion>, val files: String?, val date: LocalDate?) { val municipalities; fun bytesOf(districts: Set<String>): Long; companion { const val NAME; fun parse(text) } }   // JsonException; one index per country, NAME is the German one
fun interface RoadServer { fun open(url: String): InputStream }   // FileNotFoundException if missing, else IOException
enum class RoadProblem { OFFLINE, NO_DATA, APP_TOO_OLD, DAMAGED, NO_SPACE };  class RoadLoadException(val problem: RoadProblem) : Exception;  class RoadHostException(val host: String) : Exception
class AutomaticLoads { fun begin(); fun next(missing: Set<String>): Set<String> }   // each district once per occasion (AutomaticLoads.kt)
data class LoadedRoads(val district: String, val bytes: Long, val kept: Boolean)
class RoadLibrary(kept: File, automatic: File, address: String, server: RoadServer) : RoadSource {   // one per app; address ends in "/"
    val index: RoadIndex?; val host: String; fun loadIndex(): RoadIndex; fun loaded(): List<LoadedRoads>
    fun current(district: String): Boolean?   // null also if the index does not have the district
    fun load(district: String, keep: Boolean, progress: (Long) -> Unit = {}, agreed: (host: String) -> Boolean = { true },
        replace: (before: RoadFile?, after: RoadFile) -> Unit = { _, _ -> })   // RoadHostException without agreed, before anything is loaded from there
    fun keep(district: String); fun delete(district: String); fun tidy(needed: Set<String>, limit: Long = AUTOMATIC_LIMIT)
    fun fitting(wanted: Set<String>, limit: Long = AUTOMATIC_LIMIT): List<String>   // what tidy would not delete again; empty without an index
}   // loading and reading block; load and loadIndex throw RoadLoadException, everything that writes a StorageException if the storage fails but is not full

// RoadBook.kt: the only way the app changes what was collected; never on the main thread
data class Gain(val meters: Double, val streets: Int, val districts: List<String>, val stickers: List<Sticker>, val rank: Int?, val recordings: Int) { val empty: Boolean; operator fun plus(other: Gain): Gain }
data class TrackImport(val gain: Gain, val meters: Double, val waiting: Set<String>, val outside: Boolean)
class Overview { val done: Map<String, AreaSum>; val total: Map<String, AreaSum>?; val names; val totals: Totals; val stickers: Set<String>; val meters: Double; val rank: Int; fun areas(areaOf, within: (String) -> Boolean = { true }) }
class RegionLines(val stored: Set<Line>, val pending: Set<Line>) { val all: Set<Line> }
class RoadBook(store: DataStore, districts: Districts, library: RoadLibrary, kinds: () -> Set<RoadKind>, hardcore: () -> Boolean, changed: () -> Unit) {
    fun open(nowMillis: Long, today: Long): Gain   // at the start and after a recording; tells once what the last recording brought
    fun settle(): Gain;  fun needed(): Set<String>;  fun unloaded(): Set<String>   // what waits for an open recording stays; unloaded: collected roads without road data, minus needed
    fun overview(): Overview;  fun regions(): Set<String>;  fun lines(region: String): RegionLines
    fun last(): Gain?;  fun keep(): Gain;  fun discard()   // last: what the last recording brought, null without one that can be discarded; keep: when the next one begins, tells it if open has not
    fun add(lines: Map<String, Set<Line>>): Gain;  fun remove(region, lines: Set<Line>): Removed;  fun undo(removed: Removed);  fun removeKind(kind)
    fun mark(region, lines: Set<Line>): Marked;  fun undo(marked: Marked)   // by hand; Marked.gain; undo leaves what anything else collected
    fun wait(recording: Long, movement: Movement?, epochDay: Long, startMillis: Long, parts: Map<String, List<Segment>>)   // recording 0: imported
    fun replace(before: RoadFile?, after: RoadFile);  fun export(includeTracks: Boolean): String;  fun import(text: String, includeTracks: Boolean): Gain   // export keeps first
    fun importTrack(segments: List<Segment>, movement: Movement, today: Long): TrackImport   // GPX; totals stay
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
object UpdateTiming { fun due(now: Long, answered: Long?): Boolean }   // answered: when GitHub last answered
// Introduction.kt
sealed interface Intro { First; Update(since: String); Again }
enum class IntroStep(val since: String? = null) { UPDATED, WELCOME, KINDS, LOCATION, AUTO, ROADS, MAPS, UPDATES, LOOK, PLAY, IMPORT, TIPS, DONE }   // since: the version that brought a later page
enum class HowToStep { OPEN, MOVEMENT, START, STOP, MAP, PROGRESS, AUTO }   // the pages of the guide
object Introduction { fun howTo(motionSensor, automatic): List<HowToStep>;  fun news(releases, since): List<ChangelogRelease>;  fun atStart(introduced, lastVersion: String?, current, releases: () -> List<ChangelogRelease>): Intro?;  fun steps(intro, motionSensor, nothingCollected): List<IntroStep> }
object Dates { fun date(millis, locale): String; fun dateTime(millis, locale): String; fun age(millis, now): Age? }
object Changelog { fun parse(text: String): List<ChangelogRelease> }
object Sounds { const val RATE, GLOW_SECONDS, GREAT_GLOW_SECONDS; fun glow(): ShortArray; fun greatGlow(): ShortArray; fun place(rank, rare = false): ShortArray }
object PlaceMotion { fun steam(t): Float; val steamPuffs; const val EXPRESS_PASS, AEROPLANE_PASS, HORN_START, HORN_END, LIGHTNING, MOWER_START, …; val churchStrokes, doorBell, alphornNotes, … }
object AppLanguages { val SHIPPED = listOf("de", "en"); fun locale(chosen: String?, system: List<Locale>): Locale }
```

Test helpers `RoadFixture(district, municipalities)`: `road(0 to 0, 50 to 0, name = "X", kind = …, municipality = 0)` in metres,
`bytes()`, `file()`, `RoadFixture.walk(…)`; `FakeServer`: `publish(bytes…)` puts road files and their index on it.
`:core:journeyGpx` writes a simulated journey as GPX, `:core:guessReport` compares automatic recordings with the movement chosen
by hand, `:core:autoStartReport` shows how soon automatic recordings begin and what that costs (see `core/build.gradle.kts`).

## app

```kotlin
class PathQuestApp : Application {   // context.app; context.appRuns: false while Android restores the data
    val settings: AppSettings; val districts: Districts; val celebrations: Celebrations; fun showRankIcon()   // only when the user has left the app, AppActivity does it
    val scope: CoroutineScope; val store: DataStore; val library: RoadLibrary; val book: RoadBook   // the last three never on the main thread
    val recording: RecordingState; var visible: Boolean
    fun saveTracks(on: Boolean)   // never set settings.saveTracks: off also drops the track of a running or interrupted recording
    val loader: RoadLoader; val gpxImport: GpxImport; val backupImport: BackupImport; var changes: Int; var damaged: StorageException?; var storageFailed: StorageException?; val agreedHost: String
    val howToOpen: Boolean;  fun endHowTo()   // the guide, once after the first introduction (settings.howToPending); AppActivity lets a recording and what the app was opened for go first
    var intro: Intro?;  fun openedAnew();  fun decideIntro();  fun putOffIntro();  fun showIntroAgain();  fun endIntro()   // while intro is set: no standby, no automatic loading, no update check
    fun setDamagedAside();  val availableUpdate: String?;  val announcedUpdate: String?;  fun lookForUpdate();  fun hideUpdate();  suspend fun checkForUpdate(): Boolean?   // null: GitHub not reached
    suspend fun <T> read(default: T, block: () -> T): T   // on IO; a StorageException gives default and sets damaged or storageFailed (StorageDialog names the reason and what helps)
    fun report(e: StorageException);  fun opened();  fun changed();  fun celebrate(gain: Gain)   // changed: after a change of the collection, also without a screen
    val overview: Overview?; val overviewFailed: Boolean; var news: Gain?; var rankPageOpen: Boolean   // overview: Compose state, read from the first opened() or change on
    fun keptUnseen(gain: Gain)   // the recording before, when the service starts the next one; opened() celebrates it
    var justRecorded: Boolean   // the last recording was told just now; the page "Record" shows it unfolded once
    var request: Boolean; var mapTarget: MapTarget?; var mapDistrict: String?   // tile or shortcut asked to record; the map moves there once, to a district with its card
    val finishing: Boolean;  suspend fun finishInterrupted(savedBefore: Long = Long.MAX_VALUE): RecordingResult?   // main thread; automatic ones always
}
object RoadServerHttp : RoadServer
class RoadLoader(app) {   // main thread; queue, progress, problem, newHost, failed and searching are Compose state
    val queue: List<String>; val progress: Float; val problem: RoadProblem?; val newHost: String?; val failed: List<String>; val searching: Boolean
    fun agree(host: String)   // the only way to set settings.roadsHost; loads what waited for it
    fun load(districts: Collection<String>, keep: Boolean);  fun cancel();  fun retry();  fun dismiss()
    fun refreshIndex(onFound: (Int) -> Unit = {});  fun automatic()   // a new occasion: also tries again what failed; then goes on by itself
    fun keep(district: String);  fun delete(district: String)
}
RegionsPage(onBack);  problemText(problem: RoadProblem): Int;  HostQuestion(host: String)   // wherever road data is loaded, if loader.newHost is set
ProgressPage(open: (Page) -> Unit);  AreasPage(open, onBack);  StickerBook(onBack);  ReachedDialog()   // in MainScreen
fun Resources.stickerTitle(sticker: Sticker): String;  fun Resources.stickerProgress(sticker: Sticker, value: Double): String
fun AppSettings.shows(family: StickerFamily): Boolean;  fun Overview.municipalities(): List<AreaProgress>   // for Stickers.value and next
StickerSizes;  StickerColours   // Theme.kt
RecordPage(open: (Page) -> Unit);  class RecordingTile : TileService   // the tile only opens the app
class AppSettings { language, theme, dynamicColors, kinds, hardcore, movement, accuracy, saveTracks, onlineMap, updateCheck (on once updateOffered; updateProposal is what the introduction shows), zoomButtons, introduced,
    confetti, celebrationSound, surpriseSounds, haptics, game, streak, rankIcon, shownRank,
    autoRoads, roadsHost, askedNotifications, autoRecord, widgetLines, lastVersion, searchUse, toldProblem; fun save(): Boolean }   // save blocks: false if the storage took no change; PathQuestApp asks after every change
fun appLocale(chosen: String?): Locale;  fun Context.inAppLanguage(): Context
enum class Page { MAP, RECORD, PROGRESS, REGIONS, TRACKS, SETTINGS, SEARCH, AUTOMATIC }      // MainScreen.kt opens them
object UpdateCheck { const val REPO; const val RELEASES_PAGE; const val NEW_ISSUE; fun latestTag(): String? }   // blocks

// Components.kt, Controls.kt, Motion.kt, Theme.kt
SubPage(title, onBack, modifier, actions) { … };  ListPage(title, onBack, modifier, actions, state) { LazyListScope };  PageHeader(title, onBack, actions)   // both bring it along; only the map puts it above itself
  stateName(id): String;  EmptyState(icon, text);  AppCard { … };  FilledRow(action) { action -> … };  rowColors()   // the content puts action on its outermost element (ListItem(modifier = it)), or TalkBack finds a button without a name; clickable needs Role.Button
SymbolIcon(id, description, modifier, size, tint);  formatDate(millis): String;  districtName(district): String;  kindName(kind): Int
movementName(movement): Int;  movementIcon(movement): Int;  MovementChoice(selected, mark = …, onSelect)   // four rows
PillButton(text, onClick, modifier, kind = PillKind.Tonal, icon, enabled);  ToolButton(icon, description, onClick, modifier, active: Boolean? = null, enabled)   // active only for one that switches something
ChoiceGroup(options: List<Choice<T>>, selected, onSelect);  SettingToggle(icon, title, checked, onChange, short, more, enabled, compact)
InfoButton(title, text);  InfoSheet(title, text, onDismiss);  AppSheet(title, onDismiss) { … };  InfoLink;  InfoChip;  InfoRow(icon, text, modifier, onClick, trailing);  LinkRow(icon, title, onClick)   // opens a page
FoldRow(title, shown, onChange, detail: String? = null)   // shows or hides what is below it
ProgressBar(fraction, silent = false);  Reveal(visible) { … };  Modifier.softSize();  rememberMotion();  slideTransition(motion, order);  rememberBackSwipe(enabled, onBack): Modifier   // for the container of the pages, instead of a BackHandler; silent: the value stands beside the bar as text
Spacing.tiny/small/medium/large;  MapSizes;  isDark(mode);  WideWidth, PageWidth: Dp;  Modifier.pageWidth()   // at most PageWidth, centred

// Celebrations.kt, RankMapView.kt, SettingsPage.kt: they follow the settings themselves
class Celebrations { fun big(); fun small(); fun glow(great = false); var roads: suspend () -> Collection<Line> }   // package 8 sets roads
rememberTick(): () -> Unit   // CelebrationLayer() (confetti and glow) is already in MainScreen
RankView(rank, share, collected: String, missing: String?, shown, onShown: (Int) -> Unit, modifier)   // shown: AppSettings.shownRank
RankMapPicture(rank, share, shown, onShown, modifier);  rankName(rank): Int   // string resource; a tap on an earlier landmark plays its scene
class SoundClock(context, samples: ShortArray?, volume) { fun seconds(frameNanos): Float; fun stop() };  Modifier.swipeCode(onCode)
MapColours.of(dark);  GlowColours.of(dark);  ShareColours   // Theme.kt, fixed colours
SettingsPage(onBack)   // a list of pages (private enum SettingsGroup, parent = opened from another page);  SectionTitle(title: Int or String)
NextRecordingHint();  KeepOrDeleteDialog(title, text, onKeep, onDelete, onCancel);  TitledCard(title) { … };  AutoRoadsToggle()
DamagedDialog(error, onSetAside, onClose)   // StorageDialog.kt
UpdateCard(version, onClose)   // MapCards.kt
MapOptions(gaps, onGaps, zoomButtons: Boolean?, onZoomButtons, onLegend, onClose);  rememberTouchExploration(): Boolean   // MapOptions.kt
germany(width: Dp, height: Dp): CameraPosition   // RoadMap.kt
AppSettings.reset()   // all but introduced, lastVersion, shownRank, roadsHost, askedNotifications, widgetLines, toldProblem
DesignGallery()   // debug builds only, a page of the settings under "Data and about"

// RoadMap.kt, BaseMap.kt, MapPage.kt
data class RoadMapContent(val districts, missing, collected, gaps, selected, position, track: String)   // GeoJSON from MapJson
const val DISTRICT_EMPTY, DISTRICT_STARTED, DISTRICT_COMPLETE
rememberRoadMapState(content, online, start = GERMANY, onDistrict: (String) -> Unit): MapState;  RoadMap(state, modifier, onTap: (Position) -> Unit);  MapAttribution(online)

// TracksPage.kt, TrackPage.kt, GpxImport.kt
TracksPage(onBack);  val Track.start: Long?;  val Track.duration: Long?
GpxImportCard(primary = true)   // all of the import; also on "Import & export" and in the introduction
MissingRoads(districts: Set<String>? = null)   // those (null: all) that a journey still needs, with "Load all"; nothing if none
LoadedAfterRecording()   // the note that nothing is loaded by itself during a recording
class GpxImport(app) { val step: ImportStep?; val report: ImportReport?; val waiting: List<Uri>; val afterRecording: Boolean; fun offer(files: List<Uri>); fun takeWaiting(); fun dropWaiting(); fun read(files: List<Uri>); fun start(movement, saveTracks: Boolean); fun cancel() }

// BackupImport.kt
class BackupImport(app) { val step: BackupStep?; val result: Imported?; fun read(file: Uri); fun start(tracks: Boolean); fun cancel() }   // asks only if there are tracks
ImportDialog(title, onImport: (tracks: Boolean) -> Unit, onCancel) { content }   // the question of every import that holds tracks
TracksToggle(title, checked, onChange)   // whether tracks come along: backup export and every import

// ShareFile.kt, SafeStart.kt
fun Context.shareIntent(name, type, text): Intent   // file in cacheDir/share; throws IOException
fun Context.shareIntent(name, picture: Bitmap): Intent   // as PNG
object ShareImage { fun progress(context, overview): Bitmap }   // context in the app language; not on the main thread
class RankWidget : AppWidgetProvider { companion object { fun write(context, overview); fun redraw(context) } }   // write when the lines may have changed
fun Context.clearShared();  fun Context.openLink(url);  fun Context.openChooser(intent);  ActivityResultLauncher<I>.launchSafely(context, input)
fun Context.openSettings(intent)   // of Android

// RecordingService.kt, RecordingState.kt; AppActivity.EXTRA_PAGE (a Page name) opens a page, AppActivity.RECORD_ENTRY (the
// activity-alias .StartRecording, not exported) starts a recording (tile, res/xml/shortcuts.xml), ACTION_SHOW_RECORDING opens the page only (notifications),
// AppActivity.OPEN_ENTRY (the exported activity-alias .OpenGpx) takes GPX files of other apps and nothing else
class RecordingService { companion object {
    fun start(context, resume: Boolean = false);  fun stop(context)   // start: app visible
    fun refresh(context)   // standby follows settings.autoRecord; app visible
    fun standByInBackground(context): Boolean   // also the self-check; false: refused, which standbyChecked tells
    fun pretendMove(context);  fun pretendAudio(context)   // motion sensor and a car of the debug build
} }
class StandbyReceiver : BroadcastReceiver { companion object { fun planNext(context);  fun cancel(context) } }   // boot, update and the self-check about every 30 min; debug builds also Pretend{Move,Audio}Receiver (tools/emu.sh move, audio)
class LeavingSigns(context, main: Handler, onWifi: (Boolean) -> Unit, onSign: (LeavingSign) -> Unit) { val connected: Boolean;  fun start();  fun stop() }   // Wi-Fi and Bluetooth audio, in standby only
class Checked(val readiness: Readiness, val at: Long)   // a new one for every check
enum class RecordingProblem { NOT_ALLOWED, FAILED }
class RecordingState {   // app.recording, Compose state
    val active; val automatic: Boolean; val phase: RecordingPhase; val movement: Movement?; val meters: Double; val seconds: Long; val speed: Double?
    val secondsAt: Long?   // when seconds last changed (elapsed real time), null before the first point
    val reception: Boolean; val problem: RecordingProblem?; val result: RecordingResult?   // internal set; problem: of a start by hand; result: of one by hand or stopped in the app
    val checked: MutableStateFlow<Checked?>   // the last check of standby; null while automatic recording is off
    val runningSince: Long?; val log: StandbyLog   // since when the service waits or records; log: for AutomaticPage
    var watched: Boolean   // the page "Record" is visible: no batching
}
MainScreen(requested: Page?, onRequested: () -> Unit)

// StandbyNotices.kt, AutomaticPage.kt, Moments.kt
AutomaticPage(onBack)   // Page.AUTOMATIC
fun PathQuestApp.standbyChecked(readiness: Readiness?, due: Boolean)   // the only place that hands on a check: page, log, and one message per problem (AppSettings.toldProblem); due: somebody may be leaving now
fun PathQuestApp.standbyNotice(): StandbyNotice   // what the quiet notification says now; the service sends it only if it differs
fun Context.createStandbyChannels();  standbyHidden(): Boolean;  standbyChannelSettings(): Intent;  locationSettings(problem): Intent?
fun standbyText(standby, readiness): String   // one line, also on the page "Record"
fun Context.clockTime(millis);  dayAndTime(millis)   // weekday, from 6 days on the date;  moment(millis)   // the time only, if today

// VisibleRoads.kt, MapCards.kt
class VisibleRoads(app) { var content: RoadMapContent; var withoutRoads: District?; var gapsFound: Boolean?; suspend fun follow(state: MapState, gaps: () -> Boolean); suspend fun lead(state: MapState, camera: CameraPosition, animation) }   // lead: moves the map and computes the roads there on the way
fun PathQuestApp.roadAt(lat, lon, zoom): TappedRoad?   // reads files
DistrictCard(district, onView, onClose);  RoadCard(road: TappedRoad, onAdd, onRemove, onClose);  NoRoadsCard(district, onClose)

// LocationAccess.kt
enum class LocationAccess { PRECISE, APPROXIMATE, NONE };  fun Context.locationAccess();  fun Context.receiverOn(): Boolean;  fun Context.locationAwake(): Boolean   // false: the battery saver switches it off with the screen;  fun Context.screenOn(): Boolean
rememberLocationRequest(onResult: (LocationAccess) -> Unit): () -> Unit
fun Context.positions(seconds: Int): Flow<Location>   // needs PRECISE
LocationDialog(off: Boolean, onClose)
fun Context.hasMotionSensor(): Boolean   // the debug build always says yes
enum class AutoNeed { SENSOR, LOCATION, NOTIFICATIONS, ALWAYS };  fun Context.autoNeed(): AutoNeed?;  fun Context.autoWanted(): Boolean   // switched on, and the first introduction is over;  fun Context.autoAllowed(): Boolean   // wanted, and nothing is missing

// AutoRecordToggle.kt
AutoRecordToggle()   // the switch with all permissions
rememberAutoRequest(onResult: (Boolean) -> Unit): () -> Unit   // the questions alone; the introduction uses them
fun Context.neverAsksAgain(permission: String): Boolean   // ask after a no

// Onboarding.kt, and the switches it shares with the settings (compact = title only)
Onboarding(intro)   // instead of MainScreen
StepPager(pager, title: @Composable (Int) -> String, done: Int, closesOnBack, onNext, onSkip) { page -> }   // Steps.kt: the frame of the introduction and the guide
HowTo(done: Int, closesOnBack, onEnd);  HowToPicture(step, playing)   // HowTo.kt: made of TabBar, MovementChoice, RunningCard, TotalCard, …; their mark parameter is for its finger
FixedTextSize { }   // Components.kt: letters in a picture, which do not grow with the font size
LanguageChoice();  ThemeChoice();  DynamicColorsToggle(compact);  RankIconToggle(compact);  KindToggles(compact);  GameToggles(compact)
OnlineMapToggle(compact);  UpdateToggle(compact);  ImportCard()   // backup
Context.releases(locale): List<ChangelogRelease>;  Release(release, locale)   // AboutPages.kt

// CrashLog.kt, CrashScreen.kt
object CrashLog { val files: CrashFiles;  fun install(app)   // first in Application.onCreate
    fun mark(event)   // fixed English words only, never data of the user
    fun note(what, error: Throwable) }
CrashScreen(report, onContinue);  CrashReportsPage(onBack)
```
