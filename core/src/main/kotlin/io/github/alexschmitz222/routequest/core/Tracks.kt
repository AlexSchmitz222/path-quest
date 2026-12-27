// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import kotlin.math.cos
import kotlin.math.hypot

object Tracks {
    /** Metres. A position with a worse accuracy says too little about the road. */
    internal const val MAX_ACCURACY = 50f

    /** This many impossible speeds in a row mean that the point they are measured from was the wrong one. */
    private const val JUMPS_TO_RESTART = 3

    /** Drops unusable points and jumps, and splits at long gaps. Segments of fewer than 2 points are removed. */
    fun clean(segments: List<Segment>, movement: Movement): List<Segment> =
        segments.flatMap { cleanSegment(it, movement) }.drawable()

    private fun cleanSegment(segment: Segment, movement: Movement): List<Segment> {
        val parts = mutableListOf(mutableListOf<TrackPoint>())
        var jumps = 0
        for (point in segment) {
            if (!usable(point)) continue
            val last = parts.last().lastOrNull()
            val millis = if (last?.millis != null && point.millis != null) point.millis - last.millis else null
            var restart = false
            if (last != null && millis != null) {
                if (millis <= 0) continue
                val seconds = millis / 1000.0
                if (seconds > movement.maxGap) {
                    restart = true
                } else if (Geo.distance(last, point) / seconds > movement.maxSpeed) {
                    if (++jumps < JUMPS_TO_RESTART) continue
                    restart = true
                }
            }
            if (restart) parts.add(mutableListOf())
            parts.last().add(point)
            jumps = 0
        }
        return parts
    }

    // NaN and infinity fail the range checks, too.
    private fun usable(point: TrackPoint): Boolean =
        point.lat in -90.0..90.0 && point.lon in -180.0..180.0 && (point.accuracy == null || point.accuracy <= MAX_ACCURACY)

    private fun List<Segment>.drawable(): List<Segment> = filter { it.size >= 2 }

    /** Metres, within the segments only. */
    fun length(segments: List<Segment>): Double =
        segments.sumOf { segment -> segment.zipWithNext { a, b -> Geo.distance(a, b) }.sum() }

    /** Milliseconds, without the pauses between segments. Null if a segment does not start and end with a time. */
    fun duration(segments: List<Segment>): Long? {
        if (segments.isEmpty()) return null
        var total = 0L
        for (segment in segments) {
            val start = segment.firstOrNull()?.millis ?: return null
            val end = segment.lastOrNull()?.millis ?: return null
            total += end - start
        }
        return total
    }

    /** Metres per second, null without a duration. */
    fun averageSpeed(segments: List<Segment>): Double? {
        val millis = duration(segments)
        if (millis == null || millis == 0L) return null
        return length(segments) / (millis / 1000.0)
    }

    /** Douglas-Peucker: drops points that are at most [tolerance] metres away from the simplified line. */
    fun simplify(segment: Segment, tolerance: Double): Segment {
        if (segment.size < 3) return segment
        // A flat projection around the first point is exact enough for the length of one track.
        val scale = cos(Math.toRadians(segment.first().lat))
        val x = DoubleArray(segment.size) { Math.toRadians(segment[it].lon) * Geo.EARTH_RADIUS * scale }
        val y = DoubleArray(segment.size) { Math.toRadians(segment[it].lat) * Geo.EARTH_RADIUS }
        val keep = BooleanArray(segment.size)
        keep[0] = true
        keep[segment.lastIndex] = true
        // An own stack instead of recursion: long tracks would overflow the call stack.
        val open = ArrayDeque(listOf(0 to segment.lastIndex))
        while (open.isNotEmpty()) {
            val (from, to) = open.removeLast()
            var farthest = -1
            var max = tolerance
            for (i in from + 1 until to) {
                val distance = distanceToSegment(x[i], y[i], x[from], y[from], x[to], y[to])
                if (distance > max) {
                    max = distance
                    farthest = i
                }
            }
            if (farthest < 0) continue
            keep[farthest] = true
            open.addLast(from to farthest)
            open.addLast(farthest to to)
        }
        return segment.filterIndexed { i, _ -> keep[i] }
    }

    private fun distanceToSegment(px: Double, py: Double, ax: Double, ay: Double, bx: Double, by: Double): Double {
        val dx = bx - ax
        val dy = by - ay
        val squared = dx * dx + dy * dy
        // Start and end coincide on a way there and back.
        val t = if (squared == 0.0) 0.0 else (((px - ax) * dx + (py - ay) * dy) / squared).coerceIn(0.0, 1.0)
        return hypot(px - ax - t * dx, py - ay - t * dy)
    }

    /**
     * Protects the home when sharing: removes every point within [radius] metres of the very first or last point, also where
     * the track passes by in between, and splits there.
     */
    fun trimEnds(segments: List<Segment>, radius: Double = 200.0): List<Segment> {
        val start = segments.firstNotNullOfOrNull { it.firstOrNull() } ?: return emptyList()
        val end = segments.asReversed().firstNotNullOf { it.lastOrNull() }
        return segments.flatMap { segment ->
            val parts = mutableListOf(mutableListOf<TrackPoint>())
            for (point in segment) {
                val hidden = Geo.distance(start, point) <= radius || Geo.distance(end, point) <= radius
                if (hidden) parts.add(mutableListOf()) else parts.last().add(point)
            }
            parts
        }.drawable()
    }
}
