// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt

private const val METERS_PER_DEGREE = Geo.EARTH_RADIUS * Math.PI / 180
/** Metres that 1/100 000 degree of latitude spans. */
private const val METERS_PER_E5 = METERS_PER_DEGREE / RoadFile.E5

/** A part of the map in 1/100 000 degree. */
data class MapArea(val south: Int, val west: Int, val north: Int, val east: Int) {
    /** By this [share] of its size on every side. */
    fun wider(share: Double): MapArea {
        val lat = ((north - south) * share).roundToInt()
        val lon = ((east - west) * share).roundToInt()
        return MapArea(south - lat, west - lon, north + lat, east + lon)
    }

    operator fun contains(other: MapArea): Boolean =
        other.south >= south && other.west >= west && other.north <= north && other.east <= east

    fun contains(lat: Int, lon: Int): Boolean = lat in south..north && lon in west..east

    companion object {
        fun of(south: Double, west: Double, north: Double, east: Double) = MapArea(
            floor(south * RoadFile.E5).toInt(), floor(west * RoadFile.E5).toInt(),
            ceil(north * RoadFile.E5).toInt(), ceil(east * RoadFile.E5).toInt(),
        )

        /** The smallest part with all of [lines]; null without any. */
        fun around(lines: Collection<Line>): MapArea? {
            val points = lines.flatMap { it.e5.chunked(2) }
            if (points.isEmpty()) return null
            return MapArea(
                points.minOf { it[0] }, points.minOf { it[1] }, points.maxOf { it[0] }, points.maxOf { it[1] },
            )
        }
    }
}

/**
 * Where the map shows [Line]s: [area] has all of them, [lat] and [lon] are the point on them nearest to its middle. The map goes at
 * least so close that it shows [detail].
 */
data class MapTarget(val area: MapArea, val lat: Int, val lon: Int, val detail: MapDetail = MapDetail.COLLECTED) {
    companion object {
        /** Null without any lines. */
        fun of(lines: Collection<Line>): MapTarget? {
            val area = MapArea.around(lines) ?: return null
            val lat = (area.south + area.north) / 2.0
            val lon = (area.west + area.east) / 2.0
            val narrow = cos(Math.toRadians(lat / RoadFile.E5))
            val nearest = lines.flatMap { it.e5.chunked(2) }.minBy { hypot(it[0] - lat, (it[1] - lon) * narrow) }
            return MapTarget(area, nearest[0], nearest[1])
        }

        /** All roads of a municipality in [file], so close that also missing ones show; null if it has none there. */
        fun of(file: RoadFile, municipality: String): MapTarget? = of(
            (0 until file.edgeCount).filter { file.municipality(it) == municipality }.flatMap { file.pieces(it).map(file::line) },
        )?.copy(detail = MapDetail.MAJOR_STREETS)
    }
}

/** What the map draws from [MapDetail.ROADS_FROM] on. Every result is a list of lines like [Line.e5]. */
object MapLines {
    const val MARGIN = 0.25
    const val MAX_LINES = 10_000
    private const val MIN_TOLERANCE = 1.2
    private const val DOUBLINGS = 4
    private const val NEAREST_SKIP = 100.0
    private const val EQUATOR = 40_075_016.686
    private const val TILE = 512

    /** Metres that one dp covers, for tiles of 512 dp. */
    fun metersPerDp(zoom: Double, lat: Double): Double = EQUATOR * cos(Math.toRadians(lat)) / TILE / 2.0.pow(zoom)

    /** Simplification for everything drawn at this zoom level: at most 1 dp until the next one. */
    fun tolerance(zoom: Double, lat: Double): Double = maxOf(MIN_TOLERANCE, metersPerDp(floor(zoom) + 1, lat))

    /**
     * The collected lines that start in [area], joined into as few lines as possible: stored pieces are short, and many
     * thousands of them would slow the map down. Points snap to a grid of [tolerance] metres, which is doubled while there
     * are more than [MAX_LINES] lines.
     */
    fun collected(lines: Collection<Line>, area: MapArea, tolerance: Double): List<List<Int>> {
        val inside = lines.filter { area.contains(it.e5[0], it.e5[1]) }
        val cosine = cos(Math.toRadians((area.south + area.north) / 2 / RoadFile.E5))
        var metres = tolerance
        var doublings = 0
        while (true) {
            val joined = join(inside, metres / METERS_PER_E5, metres / METERS_PER_E5 / cosine)
            if (joined.size <= MAX_LINES || doublings == DOUBLINGS) return joined
            metres *= 2
            doublings++
        }
    }

    private data class Stretch(val a: Long, val b: Long)

    private fun join(lines: List<Line>, latStep: Double, lonStep: Double): List<List<Int>> {
        fun node(lat: Int, lon: Int) = (lat / latStep).roundToInt().toLong() shl 32 or
            ((lon / lonStep).roundToInt().toLong() and 0xffffffffL)

        val set = HashSet<Stretch>()
        for (line in lines) {
            var previous = node(line.e5[0], line.e5[1])
            for (i in 2 until line.e5.size step 2) {
                val next = node(line.e5[i], line.e5[i + 1])
                if (next != previous) set += if (previous < next) Stretch(previous, next) else Stretch(next, previous)
                previous = next
            }
        }
        // Sorted, so that the result does not depend on the order of the input.
        val stretches = set.sortedWith(compareBy<Stretch> { it.a }.thenBy { it.b })
        val at = LinkedHashMap<Long, MutableList<Int>>()
        stretches.forEachIndexed { i, s ->
            at.getOrPut(s.a) { ArrayList(4) } += i
            at.getOrPut(s.b) { ArrayList(4) } += i
        }
        val used = BooleanArray(stretches.size)
        val result = ArrayList<List<Int>>()

        fun walk(start: Long, first: Int) {
            val out = ArrayList<Int>()
            fun add(node: Long) {
                out += ((node shr 32).toInt() * latStep).roundToInt()
                out += (node.toInt() * lonStep).roundToInt()
            }
            add(start)
            var node = start
            var next = first
            while (next >= 0) {
                used[next] = true
                node = if (stretches[next].a == node) stretches[next].b else stretches[next].a
                add(node)
                val there = at.getValue(node)
                next = if (there.size == 2) there.firstOrNull { !used[it] } ?: -1 else -1
            }
            result += out
        }

        // First the lines between junctions and ends, then what is left: rings.
        for ((node, there) in at) {
            if (there.size != 2) there.forEach { if (!used[it]) walk(node, it) }
        }
        stretches.forEachIndexed { i, s -> if (!used[i]) walk(s.a, i) }
        return result
    }

    /** The counted roads of the chosen [kinds] that this zoom level shows, one line per edge. */
    fun missing(
        file: RoadFile, kinds: Set<RoadKind>, detail: MapDetail, area: MapArea, tolerance: Double,
    ): List<List<Int>> = (0 until file.edgeCount).mapNotNull { edge ->
        if (!shown(file, edge, kinds, detail)) return@mapNotNull null
        val points = points(file, edge)
        if (points.none { area.contains(file.latE5[it], file.lonE5[it]) }) return@mapNotNull null
        val segment = points.map { TrackPoint(file.latE5[it] / RoadFile.E5, file.lonE5[it] / RoadFile.E5, null) }
        Tracks.simplify(segment, tolerance).flatMap {
            listOf((it.lat * RoadFile.E5).roundToInt(), (it.lon * RoadFile.E5).roundToInt())
        }
    }

    /** The missing pieces of nearly finished streets, neighbouring ones of an edge as one line. */
    fun gaps(file: RoadFile, collected: Set<Int>, area: MapArea): List<List<Int>> {
        val pieces = Progress.gaps(file.countedPieces(), collected).sorted()
        val result = ArrayList<List<Int>>()
        var from = 0
        for (i in pieces.indices) {
            val next = pieces.getOrNull(i + 1)
            if (next == pieces[i] + 1 && file.edge(next) == file.edge(pieces[i])) continue
            val range = file.points(pieces[from]).first..file.points(pieces[i]).last
            if (range.any { area.contains(file.latE5[it], file.lonE5[it]) }) {
                result += range.flatMap { listOf(file.latE5[it], file.lonE5[it]) }
            }
            from = i + 1
        }
        return result
    }

    /** The counted piece closest to a place, at most [within] metres away. */
    fun nearest(
        file: RoadFile, kinds: Set<RoadKind>, detail: MapDetail, lat: Double, lon: Double, within: Double,
    ): Int? {
        var best: Int? = null
        var closest = within
        val near = Nearness(file, lat, lon)
        for (edge in 0 until file.edgeCount) {
            if (!shown(file, edge, kinds, detail)) continue
            if (points(file, edge).all { near.toPoint(it) > within + NEAREST_SKIP }) continue
            for (piece in file.pieces(edge)) {
                val distance = near.toPiece(piece)
                if (distance <= closest) {
                    closest = distance
                    best = piece
                }
            }
        }
        return best
    }

    /** Metres from a place to a piece; to compare what [nearest] found in several files. */
    fun distance(file: RoadFile, piece: Int, lat: Double, lon: Double): Double = Nearness(file, lat, lon).toPiece(piece)

    /** A flat projection around a place, in metres. */
    private class Nearness(private val file: RoadFile, private val lat: Double, private val lon: Double) {
        private val east = METERS_PER_E5 * cos(Math.toRadians(lat))
        private fun x(i: Int) = (file.lonE5[i] - lon * RoadFile.E5) * east
        private fun y(i: Int) = (file.latE5[i] - lat * RoadFile.E5) * METERS_PER_E5

        fun toPoint(i: Int): Double = hypot(x(i), y(i))

        fun toPiece(piece: Int): Double {
            val range = file.points(piece)
            var closest = Double.POSITIVE_INFINITY
            for (i in range.first until range.last) {
                val ax = x(i)
                val ay = y(i)
                val dx = x(i + 1) - ax
                val dy = y(i + 1) - ay
                val square = dx * dx + dy * dy
                val t = if (square > 0) (-(ax * dx + ay * dy) / square).coerceIn(0.0, 1.0) else 0.0
                closest = minOf(closest, hypot(ax + t * dx, ay + t * dy))
            }
            return closest
        }
    }

    /** The pieces around [piece] on the same edge, so up to the next junctions, that are collected like it, or missing like it. */
    fun section(file: RoadFile, piece: Int, collected: Set<Int>): Set<Int> {
        val state = piece in collected
        val edge = file.pieces(file.edge(piece))
        var first = piece
        var last = piece
        while (first - 1 >= edge.first && (first - 1 in collected) == state) first--
        while (last + 1 <= edge.last && (last + 1 in collected) == state) last++
        return (first..last).toSet()
    }

    private fun points(file: RoadFile, edge: Int): IntRange {
        val pieces = file.pieces(edge)
        return file.points(pieces.first).first..file.points(pieces.last).last
    }

    private fun shown(file: RoadFile, edge: Int, kinds: Set<RoadKind>, detail: MapDetail): Boolean {
        val kind = file.kind(edge)
        if (file.beside(edge) || kind !in kinds) return false
        return when (detail) {
            MapDetail.DISTRICTS, MapDetail.COLLECTED -> false
            MapDetail.MAJOR_STREETS -> file.major(edge)
            MapDetail.STREETS -> kind == RoadKind.STREET || (kind == RoadKind.RAIL && file.major(edge))
            MapDetail.ALL -> true
        }
    }
}
