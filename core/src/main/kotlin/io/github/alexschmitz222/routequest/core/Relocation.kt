// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot

/**
 * Finds the collected pieces again after the road data changed. Only their lines are stored (no OpenStreetMap ids and no
 * tracks), so a piece of the new data counts as collected when it runs along collected lines of its kind for most of its
 * length.
 */
object Relocation {
    private const val NEAR = 6.0 // metres; corrections in the map are usually smaller
    private const val NEAR_RAIL = 25.0 // which of several parallel tracks is counted can change with the data
    private const val STEP = 5.0
    private const val COVERED = 0.8
    private const val ALIGNED = 0.85 // cosine of about 32 degrees, so that crossing roads do not count
    private const val CELL = 50.0
    private const val METERS_PER_E5 = Geo.EARTH_RADIUS * Math.PI / 180 / RoadFile.E5

    private class Part(val ax: Double, val ay: Double, val bx: Double, val by: Double) {
        val length = hypot(bx - ax, by - ay)

        fun near(x: Double, y: Double, distance: Double): Boolean {
            val t = (((x - ax) * (bx - ax) + (y - ay) * (by - ay)) / (length * length)).coerceIn(0.0, 1.0)
            return hypot(x - ax - (bx - ax) * t, y - ay - (by - ay) * t) <= distance
        }

        fun aligned(o: Part) = abs((bx - ax) * (o.bx - o.ax) + (by - ay) * (o.by - o.ay)) >= ALIGNED * length * o.length
    }

    /**
     * Ids of the counted pieces in [file] that the stored [lines] cover. [before] is the road file that is being replaced, if
     * it is still there: a piece that has not changed keeps its state, however close it is to a collected one. Without it
     * hardly more is wrong (measured over a year of changes: at most 0.3 % more, railways 1.2 %).
     */
    fun find(file: RoadFile, lines: Collection<Line>, before: RoadFile? = null): Set<Int> {
        if (lines.isEmpty()) return emptySet()
        val known = lines.toHashSet()
        val unchanged = before?.let { old ->
            (0 until old.pieceCount).filter { !old.beside(old.edge(it)) }.mapTo(HashSet()) { old.line(it) }
        }.orEmpty()
        val pieces = (0 until file.pieceCount).filter { !file.beside(file.edge(it)) }
        // A line that is still there explains only itself. What lies close to it was not collected before either.
        val gone = known.toHashSet().also { rest -> pieces.forEach { rest.remove(file.line(it)) } }
        val shrink = cos(Math.toRadians(lines.first().e5[0] / RoadFile.E5))
        fun parts(line: List<Int>): List<Part> = (0 until line.size / 2 - 1).map {
            Part(
                line[2 * it + 1] * METERS_PER_E5 * shrink, line[2 * it] * METERS_PER_E5,
                line[2 * it + 3] * METERS_PER_E5 * shrink, line[2 * it + 2] * METERS_PER_E5,
            )
        }.filter { it.length > 0 }

        val grid = HashMap<Triple<RoadKind, Int, Int>, MutableList<Part>>()
        for ((kind, part) in gone.flatMap { line -> parts(line.e5).map { line.kind to it } }) {
            val near = near(kind)
            for (cx in cell(minOf(part.ax, part.bx) - near)..cell(maxOf(part.ax, part.bx) + near)) {
                for (cy in cell(minOf(part.ay, part.by) - near)..cell(maxOf(part.ay, part.by) + near)) {
                    grid.getOrPut(Triple(kind, cx, cy)) { ArrayList() } += part
                }
            }
        }

        fun covered(line: Line): Boolean {
            var hits = 0
            var samples = 0
            for (part in parts(line.e5)) {
                val count = maxOf(1, (part.length / STEP).toInt())
                repeat(count) {
                    val t = (it + 0.5) / count
                    val x = part.ax + (part.bx - part.ax) * t
                    val y = part.ay + (part.by - part.ay) * t
                    samples++
                    if (grid[Triple(line.kind, cell(x), cell(y))].orEmpty().any { old -> old.aligned(part) && old.near(x, y, near(line.kind)) }) hits++
                }
            }
            return samples > 0 && hits >= COVERED * samples
        }

        return pieces.filterTo(HashSet()) { piece ->
            file.line(piece).let { it in known || (it !in unchanged && covered(it)) }
        }
    }

    private fun near(kind: RoadKind) = if (kind == RoadKind.RAIL) NEAR_RAIL else NEAR

    private fun cell(meters: Double): Int = floor(meters / CELL).toInt()
}
