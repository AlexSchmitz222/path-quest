// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot

/** A position on a directed way along an edge: [offset] metres from the first point of [edge]. */
data class RoadPosition(val edge: Int, val offset: Double)

/** A stretch of an edge, [from] <= [to] in metres from its first point. */
data class Stretch(val edge: Int, val from: Double, val to: Double)

/**
 * The road files of one or more districts as one graph for one kind of movement. Edges are numbered through all files;
 * they meet where their ends have the same coordinates, which also joins neighbouring districts. Only edges that [allows]
 * accepts have a place in it; ask nothing else about the others.
 */
class RoadNetwork(val files: List<RoadFile>, val movement: Movement) {
    private val firstEdge = IntArray(files.size + 1).also { for (i in files.indices) it[i + 1] = it[i] + files[i].edgeCount }
    val edgeCount: Int get() = firstEdge[files.size]

    // Points of all edges in metres on a plane around the middle of the network.
    private val firstPoint = IntArray(edgeCount + 1)
    private val x: FloatArray
    private val y: FloatArray
    /** Metres from the start of the edge to each point. */
    private val along: FloatArray

    private val originLat: Double
    private val originLon: Double
    private val metersPerLon: Double

    private val startNode = IntArray(edgeCount)
    private val endNode = IntArray(edgeCount)
    private val nodeCount: Int
    /** Node -> edges that leave it: edge * 2, plus 1 when driven against its direction. */
    private val firstExit: IntArray
    private val exits: IntArray

    /** Line segments by grid cell, sorted: cell in the upper half, point index in the lower. */
    private val grid: LongArray
    private val edgeOfPoint: IntArray

    init {
        var points = 0
        for (e in 0 until edgeCount) {
            firstPoint[e] = points
            // Edges of other movements stay empty: for trains nearly the whole file, for cars all paths.
            if (allows(e)) points += pointsOf(e).let { it.last - it.first + 1 }
        }
        firstPoint[edgeCount] = points
        val lats = files.filter { it.latE5.isNotEmpty() }
        originLat = if (lats.isEmpty()) 0.0 else lats.map { it.latE5.average() }.average() / RoadFile.E5
        originLon = if (lats.isEmpty()) 0.0 else lats.map { it.lonE5.average() }.average() / RoadFile.E5
        metersPerLon = METERS_PER_LAT * cos(Math.toRadians(originLat))
        x = FloatArray(points)
        y = FloatArray(points)
        along = FloatArray(points)
        edgeOfPoint = IntArray(points)

        val nodes = HashMap<Long, Int>()
        for (e in 0 until edgeCount) {
            if (!allows(e)) continue
            val file = file(e)
            val source = pointsOf(e)
            for ((k, i) in source.withIndex()) {
                val at = firstPoint[e] + k
                x[at] = toX(file.lonE5[i] / RoadFile.E5).toFloat()
                y[at] = toY(file.latE5[i] / RoadFile.E5).toFloat()
                along[at] = if (k == 0) 0f else along[at - 1] + hypot(x[at] - x[at - 1], y[at] - y[at - 1])
                edgeOfPoint[at] = e
            }
            fun node(i: Int) = nodes.getOrPut(file.latE5[i].toLong() shl 32 or (file.lonE5[i].toLong() and 0xffffffffL)) { nodes.size }
            startNode[e] = node(source.first)
            endNode[e] = node(source.last)
        }
        nodeCount = nodes.size

        val degree = IntArray(nodeCount + 1)
        forEachExit { node, _ -> degree[node + 1]++ }
        for (n in 0 until nodeCount) degree[n + 1] += degree[n]
        firstExit = degree
        exits = IntArray(degree[nodeCount])
        val fill = degree.copyOf()
        forEachExit { node, exit -> exits[fill[node]++] = exit }

        var cells = LongArray(points * 2)
        var count = 0
        for (e in 0 until edgeCount) {
            if (!allows(e)) continue
            for (i in firstPoint[e] until firstPoint[e + 1] - 1) {
                for (cx in cell(minOf(x[i], x[i + 1]))..cell(maxOf(x[i], x[i + 1]))) {
                    for (cy in cell(minOf(y[i], y[i + 1]))..cell(maxOf(y[i], y[i + 1]))) {
                        if (count == cells.size) cells = cells.copyOf(count * 2)
                        cells[count++] = key(cx, cy) shl 32 or i.toLong()
                    }
                }
            }
        }
        grid = cells.copyOf(count).also { it.sort() }
    }

    private inline fun forEachExit(action: (node: Int, exit: Int) -> Unit) {
        for (e in 0 until edgeCount) {
            if (!allows(e)) continue
            action(startNode[e], e * 2)
            if (!forwardOnly(e)) action(endNode[e], e * 2 + 1)
        }
    }

    fun fileIndex(edge: Int): Int {
        var i = files.size - 1
        while (firstEdge[i] > edge) i--
        return i
    }

    private fun file(edge: Int) = files[fileIndex(edge)]
    /** The number of [edge] within its own file. */
    fun localEdge(edge: Int): Int = edge - firstEdge[fileIndex(edge)]

    private fun pointsOf(edge: Int): IntRange {
        val file = file(edge)
        val pieces = file.pieces(localEdge(edge))
        return file.points(pieces.first).first..file.points(pieces.last).last
    }

    fun allows(edge: Int): Boolean = file(edge).allows(localEdge(edge), movement)
    /** One-way rules only bind cars; people walk and often cycle both ways. */
    fun forwardOnly(edge: Int): Boolean = movement == Movement.CAR && file(edge).oneway(localEdge(edge))
    fun length(edge: Int): Double = along[firstPoint[edge + 1] - 1].toDouble()
    fun startNode(edge: Int): Int = startNode[edge]
    fun endNode(edge: Int): Int = endNode[edge]
    /** Edges that leave [node]: edge * 2, plus 1 when used against its direction. */
    fun exits(node: Int): IntArray = exits.copyOfRange(firstExit[node], firstExit[node + 1])

    fun toX(lon: Double): Double = (lon - originLon) * metersPerLon
    fun toY(lat: Double): Double = (lat - originLat) * METERS_PER_LAT
    fun toLon(x: Double): Double = x / metersPerLon + originLon
    fun toLat(y: Double): Double = y / METERS_PER_LAT + originLat

    /** The place on the plane [offset] metres along [edge]. */
    fun place(edge: Int, offset: Double): Pair<Double, Double> {
        var i = firstPoint[edge]
        val last = firstPoint[edge + 1] - 2
        while (i < last && along[i + 1] < offset) i++
        val step = along[i + 1] - along[i]
        val t = if (step > 0f) ((offset - along[i]) / step).coerceIn(0.0, 1.0) else 0.0
        return x[i] + (x[i + 1] - x[i]) * t to y[i] + (y[i + 1] - y[i]) * t
    }

    class Near(val position: RoadPosition, val distance: Double)

    /** The nearest position on every edge within [radius] metres of a place, nearest first. */
    fun near(px: Double, py: Double, radius: Double): List<Near> {
        val best = HashMap<Int, Near>()
        for (cx in cell((px - radius).toFloat())..cell((px + radius).toFloat())) {
            for (cy in cell((py - radius).toFloat())..cell((py + radius).toFloat())) {
                val key = key(cx, cy)
                var i = grid.binarySearch(key shl 32).let { if (it < 0) -it - 1 else it }
                while (i < grid.size && grid[i] shr 32 == key) {
                    val a = grid[i++].toInt()
                    val dx = (x[a + 1] - x[a]).toDouble()
                    val dy = (y[a + 1] - y[a]).toDouble()
                    val square = dx * dx + dy * dy
                    val t = if (square > 0) (((px - x[a]) * dx + (py - y[a]) * dy) / square).coerceIn(0.0, 1.0) else 0.0
                    val distance = hypot(px - x[a] - dx * t, py - y[a] - dy * t)
                    if (distance > radius) continue
                    val edge = edgeOfPoint[a]
                    val known = best[edge]
                    if (known == null || distance < known.distance) {
                        best[edge] = Near(RoadPosition(edge, along[a] + (along[a + 1] - along[a]) * t), distance)
                    }
                }
            }
        }
        return best.values.sortedWith(compareBy({ it.distance }, { it.position.edge }))
    }

    /** Shortest ways from one position; reused for many searches, so not safe for several threads. */
    inner class Search {
        private val cost = DoubleArray(nodeCount)
        private val seen = IntArray(nodeCount)
        private val cameBy = IntArray(nodeCount)
        private var round = 0
        private var heap = LongArray(1024)
        private var size = 0
        private var from = RoadPosition(0, 0.0)

        /** Explores everything up to [limit] metres from [start]. */
        fun run(start: RoadPosition, limit: Double) {
            from = start
            round++
            size = 0
            offer(endNode[start.edge], length(start.edge) - start.offset, start.edge * 2, limit)
            if (!forwardOnly(start.edge)) offer(startNode[start.edge], start.offset, start.edge * 2 + 1, limit)
            while (size > 0) {
                val top = pop()
                val node = top.toInt()
                if ((top ushr 32) / COST_SCALE > cost[node] + 2 / COST_SCALE) continue // an older, longer entry
                for (i in firstExit[node] until firstExit[node + 1]) {
                    val exit = exits[i]
                    val edge = exit shr 1
                    offer(if (exit and 1 == 0) endNode[edge] else startNode[edge], cost[node] + length(edge), exit, limit)
                }
            }
        }

        private fun offer(node: Int, value: Double, exit: Int, limit: Double) {
            if (value > limit || (seen[node] == round && cost[node] <= value)) return
            seen[node] = round
            cost[node] = value
            cameBy[node] = exit
            push((value * COST_SCALE).toLong() shl 32 or node.toLong())
        }

        private fun reached(node: Int) = if (seen[node] == round) cost[node] else Double.POSITIVE_INFINITY

        /** Metres to [to], or infinity if it was not reached. Standing still may look like a short step back. */
        fun distance(to: RoadPosition): Double {
            if (to.edge == from.edge) {
                val step = to.offset - from.offset
                if (step >= 0 || !forwardOnly(to.edge)) return kotlin.math.abs(step)
                if (-step <= JITTER) return 0.0
            }
            val forward = reached(startNode[to.edge]) + to.offset
            val backward = if (forwardOnly(to.edge)) Double.POSITIVE_INFINITY else reached(endNode[to.edge]) + length(to.edge) - to.offset
            return minOf(forward, backward)
        }

        /** The stretches of the way to [to], which must have been reached. */
        fun way(to: RoadPosition): List<Stretch> {
            if (to.edge == from.edge) {
                val step = to.offset - from.offset
                if (step >= 0 || !forwardOnly(to.edge)) {
                    return listOf(Stretch(to.edge, minOf(from.offset, to.offset), maxOf(from.offset, to.offset)))
                }
                if (-step <= JITTER) return emptyList()
            }
            val forward = reached(startNode[to.edge]) + to.offset
            val backward = if (forwardOnly(to.edge)) Double.POSITIVE_INFINITY else reached(endNode[to.edge]) + length(to.edge) - to.offset
            val out = ArrayList<Stretch>()
            var node = if (forward <= backward) {
                out += Stretch(to.edge, 0.0, to.offset)
                startNode[to.edge]
            } else {
                out += Stretch(to.edge, to.offset, length(to.edge))
                endNode[to.edge]
            }
            while (true) {
                val exit = cameBy[node]
                val edge = exit shr 1
                val origin = if (exit and 1 == 0) startNode[edge] else endNode[edge]
                // The first step leaves the start position itself; it is the only entry that costs less than a whole edge.
                val first = edge == from.edge && cost[node] <=
                    (if (exit and 1 == 0) length(edge) - from.offset else from.offset) + 1e-6
                if (first) {
                    out += if (exit and 1 == 0) Stretch(edge, from.offset, length(edge)) else Stretch(edge, 0.0, from.offset)
                    return out
                }
                out += Stretch(edge, 0.0, length(edge))
                node = origin
            }
        }

        private fun push(value: Long) {
            if (size == heap.size) heap = heap.copyOf(size * 2)
            var i = size++
            while (i > 0) {
                val parent = (i - 1) / 2
                if (heap[parent] <= value) break
                heap[i] = heap[parent]
                i = parent
            }
            heap[i] = value
        }

        private fun pop(): Long {
            val top = heap[0]
            val value = heap[--size]
            var i = 0
            while (true) {
                var child = 2 * i + 1
                if (child >= size) break
                if (child + 1 < size && heap[child + 1] < heap[child]) child++
                if (heap[child] >= value) break
                heap[i] = heap[child]
                i = child
            }
            heap[i] = value
            return top
        }
    }

    private companion object {
        const val METERS_PER_LAT = Geo.EARTH_RADIUS * Math.PI / 180
        const val CELL = 100f
        const val COST_SCALE = 100.0 // centimetres
        const val JITTER = 25.0

        fun cell(meters: Float): Int = floor(meters / CELL).toInt()
        fun key(cx: Int, cy: Int): Long = ((cx + 0x4000).toLong() and 0x7fff) shl 15 or ((cy + 0x4000).toLong() and 0x7fff)
    }
}
