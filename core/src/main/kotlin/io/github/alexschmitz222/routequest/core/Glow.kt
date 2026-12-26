// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.round

/** The net in rings around the middle of the densest area. All lengths in metres (or units of the rank map). */
class GlowNet(
    val near: Float,
    /** How much wider than the net the great glow shows at its end. */
    val margin: Float,
    val midX: Float, val midY: Float, val minX: Float, val minY: Float, val maxX: Float, val maxY: Float,
    /** Per ring: x1, y1, x2, y2, … of its pieces; may be empty. */
    val rings: List<FloatArray>,
)

/** [x], [y], [width]: what the screen shows. [fronts]: how far each wave has come. */
class GlowFrame(val dark: Float, val x: Float, val y: Float, val width: Float, val fronts: List<Float>, val tail: Float, val all: Float)

/**
 * The hidden surprise: the collected roads light up in waves from the densest area. Only the distance to its middle decides
 * the light; the lines are never looked at in the order they came in, so that nothing shows where or when somebody travelled.
 */
object Glow {
    const val NEAR_METRES = 12_000f
    const val SECONDS = 3.2f
    const val GREAT_SECONDS = 6.8f

    private const val MAX_PIECES = 12_000
    private const val COARSENINGS = 6
    private const val FINE_COARSENINGS = 3
    private const val MARGIN = 1.1f

    /** Metres from the middle of the bounding box of all points, x to the east, y to the south. */
    fun metres(lines: Collection<Line>): List<FloatArray> {
        var minLat = Int.MAX_VALUE
        var maxLat = Int.MIN_VALUE
        var minLon = Int.MAX_VALUE
        var maxLon = Int.MIN_VALUE
        for (line in lines) for (i in 0 until line.e5.size - 1 step 2) {
            minLat = minOf(minLat, line.e5[i]); maxLat = maxOf(maxLat, line.e5[i])
            minLon = minOf(minLon, line.e5[i + 1]); maxLon = maxOf(maxLon, line.e5[i + 1])
        }
        val lat = (minLat.toDouble() + maxLat) / 2
        val lon = (minLon.toDouble() + maxLon) / 2
        val perE5 = PI / 180 / RoadFile.E5 * Geo.EARTH_RADIUS
        val east = perE5 * cos(lat / RoadFile.E5 * PI / 180)
        return lines.map { line ->
            FloatArray(line.e5.size / 2 * 2) { i ->
                if (i % 2 == 0) ((line.e5[i + 1] - lon) * east).toFloat() else (-(line.e5[i - 1] - lat) * perE5).toFloat()
            }
        }
    }

    /** A straight piece, always with the smaller end first, so that the same piece is equal in both directions. */
    private data class Piece(val x1: Float, val y1: Float, val x2: Float, val y2: Float) : Comparable<Piece> {
        val midX get() = (x1 + x2) / 2
        val midY get() = (y1 + y2) / 2
        val length get() = hypot((x2 - x1).toDouble(), (y2 - y1).toDouble())

        override fun compareTo(other: Piece): Int = compareValuesBy(this, other, Piece::x1, Piece::y1, Piece::x2, Piece::y2)

        companion object {
            fun of(ax: Float, ay: Float, bx: Float, by: Float) =
                if (ax < bx || ax == bx && ay <= by) Piece(ax, ay, bx, by) else Piece(bx, by, ax, ay)
        }
    }

    /** Null without any piece. */
    fun net(lines: List<FloatArray>, near: Float, margin: Float = MARGIN): GlowNet? {
        val pieces = ArrayList<Piece>()
        for (line in lines) for (i in 0 until line.size - 3 step 2) {
            val piece = Piece.of(line[i], line[i + 1], line[i + 2], line[i + 3])
            if (piece.x1 != piece.x2 || piece.y1 != piece.y2) pieces.add(piece)
        }
        if (pieces.isEmpty()) return null
        // Sorted, so that sums and ties do not depend on the order of the lines.
        pieces.sort()
        val (midX, midY) = densest(pieces, near)
        val minX = pieces.minOf { it.x1 }
        val maxX = pieces.maxOf { it.x2 }
        val minY = pieces.minOf { minOf(it.y1, it.y2) }
        val maxY = pieces.maxOf { maxOf(it.y1, it.y2) }
        val kept = thinned(pieces, midX, midY, near, maxOf(maxX - minX, maxY - minY))
        return GlowNet(near, margin, midX, midY, minX, minY, maxX, maxY, rings(kept, midX, midY, near))
    }

    /** The middle of the 3 x 3 cells (a third of [near] wide) with the most road, weighted by length. */
    private fun densest(pieces: List<Piece>, near: Float): Pair<Float, Float> {
        val size = near / 3.0
        fun cell(piece: Piece) = floor(piece.midX / size).toInt() to floor(piece.midY / size).toInt()
        val cells = HashMap<Pair<Int, Int>, Double>()
        for (piece in pieces) cells.merge(cell(piece), piece.length, Double::plus)
        val blocks = cells.keys.flatMap { (x, y) -> (-1..1).flatMap { dx -> (-1..1).map { dy -> x + dx to y + dy } } }.toSet()
        fun inBlock(centre: Pair<Int, Int>, other: Pair<Int, Int>) =
            abs(centre.first - other.first) <= 1 && abs(centre.second - other.second) <= 1
        fun sum(centre: Pair<Int, Int>) = (-1..1).sumOf { dx -> (-1..1).sumOf { dy -> cells[centre.first + dx to centre.second + dy] ?: 0.0 } }
        val order = compareByDescending<Pair<Pair<Int, Int>, Double>> { it.second }.thenBy { it.first.first }.thenBy { it.first.second }
        val best = blocks.map { it to sum(it) }.minWith(order).first
        var total = 0.0
        var x = 0.0
        var y = 0.0
        for (piece in pieces) if (inBlock(best, cell(piece))) {
            total += piece.length
            x += piece.midX * piece.length
            y += piece.midY * piece.length
        }
        return (x / total).toFloat() to (y / total).toFloat()
    }

    /**
     * Rounds the points to a grid, fine near the middle and coarse far away, and drops doubles and pieces that shrink to a
     * point. While too many remain, the coarse grid gets coarser, and if that is not enough the fine one too. The fine one
     * stops at eight times its size (120 m on real roads): any coarser and the streets would look angular. What remains then
     * is drawn, even if it is still too much.
     */
    private fun thinned(pieces: List<Piece>, midX: Float, midY: Float, near: Float, width: Float): Collection<Piece> {
        var fine = near / 800
        var coarse = maxOf(fine, width / 800)
        var result = rounded(pieces, midX, midY, near, fine, coarse)
        repeat(COARSENINGS) {
            if (result.size <= MAX_PIECES) return result
            coarse *= 2
            result = rounded(pieces, midX, midY, near, fine, coarse)
        }
        repeat(FINE_COARSENINGS) {
            if (result.size <= MAX_PIECES) return result
            fine *= 2
            coarse = maxOf(coarse, fine)
            result = rounded(pieces, midX, midY, near, fine, coarse)
        }
        return result
    }

    private fun rounded(pieces: List<Piece>, midX: Float, midY: Float, near: Float, fine: Float, coarse: Float): Set<Piece> {
        val result = LinkedHashSet<Piece>()
        fun grid(x: Float, y: Float) = if (hypot(x - midX, y - midY) <= 1.5f * near) fine else coarse
        for (piece in pieces) {
            val a = grid(piece.x1, piece.y1)
            val b = grid(piece.x2, piece.y2)
            val rounded = Piece.of(round(piece.x1 / a) * a, round(piece.y1 / a) * a, round(piece.x2 / b) * b, round(piece.y2 / b) * b)
            if (rounded.x1 != rounded.x2 || rounded.y1 != rounded.y2) result.add(rounded)
        }
        return result
    }

    private fun rings(pieces: Collection<Piece>, midX: Float, midY: Float, near: Float): List<FloatArray> {
        val byRing = HashMap<Int, ArrayList<Piece>>()
        for (piece in pieces) {
            val ring = ring(hypot(piece.midX - midX, piece.midY - midY), near)
            byRing.getOrPut(ring, ::ArrayList).add(piece)
        }
        return List((byRing.keys.maxOrNull() ?: -1) + 1) { ring ->
            val found = byRing[ring].orEmpty()
            FloatArray(found.size * 4) { i ->
                val piece = found[i / 4]
                when (i % 4) { 0 -> piece.x1; 1 -> piece.y1; 2 -> piece.x2; else -> piece.y2 }
            }
        }
    }

    /** The rings get wider the farther out they are. */
    fun ring(distance: Float, near: Float): Int = floor(ln(1 + 1.5 * distance / near) / ln(1.03)).toInt()

    /** Where a ring begins. */
    fun distance(ring: Int, near: Float): Float = ((1.03.pow(ring) - 1) * near / 1.5).toFloat()

    private fun lim(u: Float) = u.coerceIn(0f, 1f)

    private fun ease(u: Float) = u * u * (3 - 2 * u)

    /** What is seen [t] seconds after the start; [aspect] is the height of the screen divided by its width. Null after the end. */
    fun frame(net: GlowNet, great: Boolean, t: Float, aspect: Float): GlowFrame? {
        val end = if (great) GREAT_SECONDS else SECONDS
        if (t >= end) return null
        val dark = minOf(lim(t / 0.35f), lim((end - t) / 0.6f))
        val near = net.near
        if (!great) return GlowFrame(dark, net.midX, net.midY, near, listOf(1.645f * near * lim(t / 2.6f)), 0.61f * near, 0f)
        val total = maxOf(near, net.margin * maxOf(net.maxX - net.minX, (net.maxY - net.minY) / aspect))
        val p = ease(lim((t - 1) / 3.6f))
        val width = near * (total / near).pow(p)
        val x = net.midX + ((net.minX + net.maxX) / 2 - net.midX) * p
        val y = net.midY + ((net.minY + net.maxY) / 2 - net.midY) * p
        val all = lim((t - 4.7f) / 0.35f) * (1 - 0.45f * lim((t - 5.2f) / 1.2f))
        // With only one area there is nothing to zoom out to: three waves follow each other instead.
        if (total <= 1.5f * near) {
            val fronts = List(3) { 1.645f * near * lim((t - 1.7f * it) / 2.6f) }
            return GlowFrame(dark, x, y, width, fronts, 0.61f * near, all)
        }
        return GlowFrame(dark, x, y, width, listOf(1.44f * width * lim(t / 4.9f)), width * (0.6f - 0.3f * p), all)
    }

    /** How bright a ring at [distance] from the middle is, 0 to 1. */
    fun light(frame: GlowFrame, distance: Float): Float {
        var light = frame.all
        for (front in frame.fronts) {
            val x = (front - distance) / frame.tail
            if (x > 0) light = maxOf(light, maxOf(minOf(1f, 8 * x) * maxOf(0f, 1 - x), 0.28f))
        }
        return light
    }
}
