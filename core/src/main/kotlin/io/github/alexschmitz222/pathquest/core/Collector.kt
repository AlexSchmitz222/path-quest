// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.math.ceil
import kotlin.math.roundToInt

/** The loaded road files. [has] is asked for every point and must be quick, [file] may read from the storage. */
interface RoadSource {
    fun has(district: String): Boolean

    /**
     * The same object for as long as the file is the same, or the network would be built again and again. Null if it cannot be
     * read (any more); then its points wait as if it had never been loaded.
     */
    fun file(district: String): RoadFile?
}

/** [inside] and [outside]: whether points lay in a district and whether some lay outside of all of them. */
data class Found(
    val lines: Map<String, Set<Line>> = emptyMap(),
    /** District without road data -> the parts of the track that need it. */
    val waiting: Map<String, List<Segment>> = emptyMap(),
    val inside: Boolean = false,
    val outside: Boolean = false,
) {
    operator fun plus(other: Found) = Found(
        (lines.keys + other.lines.keys).associateWith { lines[it].orEmpty() + other.lines[it].orEmpty() },
        (waiting.keys + other.waiting.keys).associateWith { waiting[it].orEmpty() + other.waiting[it].orEmpty() },
        inside || other.inside, outside || other.outside,
    )
}

/**
 * Turns recorded or imported segments into collected lines, across districts of which some may not be loaded. Give it segments
 * that went through [Tracks.clean]. It keeps the road network between calls, because building one takes longer than matching a
 * few minutes; use one instance per journey, from one thread at a time.
 */
class Collector(
    private val districts: Districts,
    private val movement: Movement,
    private val kinds: Set<RoadKind>,
    private val roads: RoadSource,
) {
    private class Net(val files: Map<String, RoadFile>, movement: Movement) {
        val ids = files.keys.toList()
        val network = RoadNetwork(files.values.toList(), movement)
        val matcher = Matcher(network)
    }

    /** [missing]: the district without road data this point may belong to. */
    private class Place(val point: TrackPoint, val loaded: Set<String>, val missing: String?)

    /** What lies between a place and the one before it, if they are so far apart that a district could hide there. */
    private class Gap(val loaded: Set<String>, val missing: String?)

    private var net: Net? = null
    private val gapLimit = Matcher.Tuning.of(movement).gap

    fun collect(segment: Segment): Found = collect(segment, MIN_WAITING)

    /**
     * The same for a part that waited, now that its district is loaded. It was cut with a few points too many, which must not
     * ask for the neighbouring district.
     */
    fun collectWaiting(waiting: Waiting): Found = collectWaiting(waiting.track())

    fun collectWaiting(segments: List<Segment>): Found =
        segments.map { collect(it, EXTRA + 1) }.fold(Found(), Found::plus)

    private fun collect(segment: Segment, minimum: Int): Found = readable { attempt(segment, minimum, it) }

    /** Again if a file turned out to be unreadable, because that changes which points have to wait. */
    private fun <T> readable(attempt: (unreadable: MutableSet<String>) -> T): T {
        val unreadable = HashSet<String>()
        while (true) {
            val known = unreadable.size
            val result = attempt(unreadable)
            if (unreadable.size == known) return result
        }
    }

    /** How well the loaded roads of this movement fit; points in districts without road data say nothing about it. */
    fun fit(segments: List<Segment>): Fit {
        val distances = segments.flatMap { segment -> readable { distances(segment, it) } }
        return Fit(if (distances.isEmpty()) 0.0 else distances.average(), distances.size, segments.sumOf { it.size })
    }

    private fun distances(segment: Segment, unreadable: MutableSet<String>): List<Double> {
        val has = has(unreadable)
        val places = places(segment, has)
        return parts(places, gaps(places, has)).flatMap { (range, needed) ->
            val part = places.slice(range).map { it.point }
            val net = net(needed, unreadable) ?: return emptyList()
            net.matcher.distances(part).filterIndexed { i, _ -> districts.near(part[i].lat, part[i].lon, 0.0).any(has) }
        }
    }

    private fun has(unreadable: Set<String>): (District) -> Boolean = { it.id !in unreadable && roads.has(it.id) }

    private fun places(segment: Segment, has: (District) -> Boolean): List<Place> = segment.mapNotNull { point ->
        val near = districts.near(point.lat, point.lon, MARGIN).ifEmpty { return@mapNotNull null }
        val missing = near.filterNot(has)
        val owner = missing.firstOrNull { it.near(point.lat, point.lon, 0.0) } ?: missing.firstOrNull()
        Place(point, near.filter(has).ids(), owner?.id)
    }

    private fun gaps(places: List<Place>, has: (District) -> Boolean): List<Gap?> =
        List(places.size) { i -> if (i == 0) null else gap(places[i - 1].point, places[i].point, has) }

    private fun attempt(segment: Segment, minimum: Int, unreadable: MutableSet<String>): Found {
        val has = has(unreadable)
        val places = places(segment, has)
        val gaps = gaps(places, has)

        val waits = BooleanArray(places.size)
        /** The way from the place before leads through a district that is not loaded. */
        val gapWaits = BooleanArray(places.size)
        val lines = HashMap<String, MutableSet<Line>>()
        for ((range, needed) in parts(places, gaps)) {
            val net = net(needed, unreadable) ?: return Found()
            for (i in range) waits[i] = places[i].missing != null && !onRoad(net.network, places[i].point)
            forgetShort(waits, range, minimum)
            for (i in range.first + 1..range.last) {
                gapWaits[i] = gaps[i]?.missing != null && !connected(net, places[i - 1].point, places[i].point)
            }
            for (run in runs(range) { waits[it] || gapWaits[it] }) {
                val from = if (!waits[run.first]) run.first else run.first + 1
                collect(net, places.subList(from, run.last + 1).map { it.point }, lines)
            }
        }
        return Found(lines, waiting(places, gaps, waits, gapWaits), places.isNotEmpty(), places.size < segment.size)
    }

    private fun collect(net: Net, segment: Segment, lines: MutableMap<String, MutableSet<Line>>) {
        for ((index, pieces) in net.matcher.collect(segment)) {
            val file = net.network.files[index]
            val chosen = pieces.filter { file.kind(file.edge(it)) in kinds }
            if (chosen.isNotEmpty()) lines.getOrPut(net.ids[index]) { HashSet() } += chosen.map(file::line)
        }
    }

    private fun gap(a: TrackPoint, b: TrackPoint, has: (District) -> Boolean): Gap? {
        val distance = Geo.distance(a, b)
        if (distance <= GAP_FROM || distance > gapLimit) return null
        val steps = ceil(distance / GAP_STEP).toInt()
        val between = (1 until steps).flatMap {
            val t = it.toDouble() / steps
            districts.near(a.lat + (b.lat - a.lat) * t, a.lon + (b.lon - a.lon) * t, MARGIN)
        }.distinct()
        return Gap(between.filter(has).ids(), between.firstOrNull { !has(it) }?.id)
    }

    /** Overlapping stretches of the track, each with the few districts it needs: a long journey must not hold them all in memory. */
    private fun parts(places: List<Place>, gaps: List<Gap?>): List<Pair<IntRange, Set<String>>> {
        val out = ArrayList<Pair<IntRange, Set<String>>>()
        var start = 0
        var needed = emptySet<String>()
        for (i in places.indices) {
            val here = places[i].loaded + gaps[i]?.loaded.orEmpty()
            val together = needed + here
            if (together.size > maxOf(MAX_FILES, needed.size, here.size)) {
                out += start until i to needed
                start = maxOf(start + 1, i - OVERLAP)
                needed = (start..i).flatMapTo(LinkedHashSet()) { places[it].loaded + gaps[it]?.loaded.orEmpty() }
            } else {
                needed = together
            }
        }
        if (places.isNotEmpty()) out += start..places.lastIndex to needed
        return out
    }

    /** The network of the last call if it has all that is [needed]. Null if a file could not be read. */
    private fun net(needed: Set<String>, unreadable: MutableSet<String>): Net? {
        val files = needed.associateWith { roads.file(it) }
        val failed = files.filterValues { it == null }.keys
        if (failed.isNotEmpty()) {
            unreadable += failed
            return null
        }
        net?.let { last -> if (files.all { (id, file) -> last.files[id] === file }) return last }
        net = null // The old one need not be in memory while the new one is built.
        return Net(files.mapValues { it.value!! }, movement).also { net = it }
    }

    private fun onRoad(network: RoadNetwork, point: TrackPoint) =
        network.near(network.toX(point.lon), network.toY(point.lat), ON_ROAD).isNotEmpty()

    /** Whether the loaded roads alone explain how somebody got from [a] to [b]; a tunnel through another district they do not. */
    private fun connected(net: Net, a: TrackPoint, b: TrackPoint) = net.matcher.match(listOf(a, b)).isNotEmpty()

    /** A single stray point beside a road is no reason to ask for a neighbouring district. */
    private fun forgetShort(waits: BooleanArray, range: IntRange, minimum: Int) {
        var from = range.first
        for (i in range.first..range.last + 1) {
            if (i <= range.last && waits[i]) continue
            if (i - from < minimum) for (k in from until i) waits[k] = false
            from = i + 1
        }
    }

    /** Splits [range] before every index for which [cut] is true. */
    private fun runs(range: IntRange, cut: (Int) -> Boolean): List<IntRange> {
        val starts = range.filter { it == range.first || cut(it) }
        return starts.mapIndexed { i, start -> start until (starts.getOrNull(i + 1) ?: (range.last + 1)) }
    }

    /**
     * The parts of the track that wait, per district. They reach a little into their neighbours, so that nothing is lost at the
     * seams; what is collected twice does no harm.
     */
    private fun waiting(
        places: List<Place>, gaps: List<Gap?>, waits: BooleanArray, gapWaits: BooleanArray,
    ): Map<String, List<Segment>> {
        val marked = HashMap<String, java.util.BitSet>()
        fun mark(district: String, from: Int, to: Int) = marked.getOrPut(district) { java.util.BitSet() }
            .set(maxOf(0, from - EXTRA), minOf(places.size, to + EXTRA + 1))
        for (i in places.indices) {
            if (waits[i]) mark(places[i].missing!!, i, i)
            if (gapWaits[i]) mark(gaps[i]!!.missing!!, i - 1, i)
        }
        return marked.mapValues { (_, bits) ->
            generateSequence(bits.nextSetBit(0)) { bits.nextSetBit(bits.nextClearBit(it)) }.takeWhile { it >= 0 }
                .map { from -> places.subList(from, bits.nextClearBit(from)).map { it.point } }.toList()
        }
    }

    private fun Iterable<District>.ids(): Set<String> = mapTo(LinkedHashSet()) { it.id }

    private companion object {
        /** Metres; a little more than the error of the outlines, which is 440 m. */
        const val MARGIN = 500.0

        /** Metres to a loaded road up to which a point belongs to it and needs no other district. */
        const val ON_ROAD = 25.0

        /** Points further apart than this can have a whole district corner between them. */
        const val GAP_FROM = 500.0
        const val GAP_STEP = 250.0

        const val MIN_WAITING = 2

        /** Points added at both ends of a waiting part. */
        const val EXTRA = 3
        const val MAX_FILES = 3
        const val OVERLAP = 10
    }
}

/** The [Collector] of each movement of a journey. Only the last ones used stay: their networks take tens of megabytes. */
class Collectors(
    private val districts: Districts, private val kinds: Set<RoadKind>, private val roads: RoadSource,
) : RoadFit {
    private val all = object : LinkedHashMap<Movement, Collector>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<Movement, Collector>) = size > MAX_NETWORKS
    }

    fun of(movement: Movement): Collector = all.getOrPut(movement) { Collector(districts, movement, kinds, roads) }

    override fun fit(movement: Movement, segments: List<Segment>): Fit = of(movement).fit(segments)

    private companion object {
        /** Walking and the two that are compared at most speeds. */
        const val MAX_NETWORKS = 3
    }
}

/**
 * For storing points that wait: seconds since [startMillis] instead of a time of day. Points without a time get one that fits
 * their distances, because the matching only asks whether a way could be done in the time.
 */
fun Segment.toWaiting(movement: Movement?, startMillis: Long): List<WaitingPoint> {
    val timed = all { it.millis != null }
    // Only a recording can have an unknown movement, and its points all have a time.
    val maxSpeed = (movement ?: Movement.WALK).maxSpeed
    var invented = 0.0
    return mapIndexed { i, point ->
        if (i > 0) invented += Geo.distance(this[i - 1], point) / maxSpeed * 2
        WaitingPoint(
            (point.lat * RoadFile.E5).roundToInt(), (point.lon * RoadFile.E5).roundToInt(),
            if (timed) ((point.millis!! - startMillis) / 1000).toInt() else invented.roundToInt(),
            point.accuracy?.roundToInt(),
        )
    }
}

fun Waiting.track(): List<Segment> = segments.map { segment ->
    segment.map { TrackPoint(it.latE5 / RoadFile.E5, it.lonE5 / RoadFile.E5, it.seconds * 1000L, it.accuracy?.toFloat()) }
}
