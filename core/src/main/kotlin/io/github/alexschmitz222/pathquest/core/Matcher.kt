// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.math.abs
import kotlin.math.hypot

/**
 * Finds the most likely connected way through the road network for a recorded segment: a hidden Markov model after
 * Newson and Krumm (2009), solved with the Viterbi algorithm. A point near a road is not enough to collect it; the way
 * as a whole has to make sense, which keeps crossed and neighbouring roads out.
 */
class Matcher(private val network: RoadNetwork, private val tuning: Tuning = Tuning.of(network.movement)) {
    /**
     * [spacing]: points closer together than this only add noise. [gap]: longest distance without a point that is filled along the
     * network. Railways branch so rarely that even a long tunnel leaves only one way. [spread]: how much further apart the points
     * must be per metre of a poor accuracy. Its errors wander slowly, so for somebody on foot many close points all point to the
     * same wrong road, and each of them would count as a proof of its own.
     */
    data class Tuning(
        val spacing: Double, val sigma: Double, val radius: Double, val detour: Double, val gap: Double = 1500.0, val spread: Double = 0.0,
    ) {
        /** Metres to the point before. Points that do not know their accuracy count as good ones. */
        fun spacing(accuracy: Float?): Double =
            maxOf(spacing, minOf(MAX_SPACING, spread * ((accuracy ?: 0f) - GOOD_ACCURACY)))

        companion object {
            fun of(movement: Movement) = when (movement) {
                Movement.CAR -> Tuning(spacing = 15.0, sigma = 7.0, radius = 45.0, detour = 12.0)
                Movement.BIKE -> Tuning(spacing = 12.0, sigma = 7.0, radius = 40.0, detour = 8.0)
                Movement.WALK -> Tuning(spacing = 8.0, sigma = 8.0, radius = 40.0, detour = 6.0, spread = 3.0)
                Movement.TRAIN -> Tuning(spacing = 20.0, sigma = 8.0, radius = 50.0, detour = 12.0, gap = 12_000.0)
            }

            private const val GOOD_ACCURACY = 4.0

            /** Less than somebody walks while two blocks of a recording overlap (60 s), or their seam would be lost. */
            private const val MAX_SPACING = 60.0
        }
    }

    private class State(val position: RoadPosition, val score: Double, val previous: Int)
    private class Step(val x: Double, val y: Double, val millis: Long?, val states: List<State>)

    private val search = network.Search()

    /** The stretches travelled, in order. Gaps stay where no way fits. */
    fun match(segment: Segment): List<Stretch> {
        val out = ArrayList<Stretch>()
        val chain = ArrayList<Step>()
        fun finish() {
            out += trace(chain)
            chain.clear()
        }
        for (point in thin(segment)) {
            val x = network.toX(point.lon)
            val y = network.toY(point.lat)
            val candidates = network.near(x, y, tuning.radius).take(MAX_CANDIDATES)
            if (candidates.isEmpty()) continue // off the network, or an outlier: the next point decides
            val sigma = maxOf(tuning.sigma, (point.accuracy ?: 0f) * 0.6)
            val last = chain.lastOrNull()
            val states = if (last == null) emptyList() else follow(last, candidates, x, y, point.millis, sigma)
            if (states.isEmpty()) {
                finish()
                chain += Step(x, y, point.millis, candidates.map { State(it.position, fit(it.distance, sigma), -1) })
            } else {
                chain += Step(x, y, point.millis, states)
            }
        }
        finish()
        return out
    }

    /** Metres between every point and the way that [match] finds; [FAR] where there is none. */
    fun distances(segment: Segment): List<Double> {
        val way = match(segment).groupBy { it.edge }
        return segment.map { point ->
            network.near(network.toX(point.lon), network.toY(point.lat), FAR).firstOrNull { near ->
                way[near.position.edge].orEmpty().any { near.position.offset in it.from - 1..it.to + 1 }
            }?.distance ?: FAR
        }
    }

    /** Ids of the counted pieces that were travelled, per file of the network. */
    fun collect(segment: Segment): Map<Int, Set<Int>> = collected(match(segment))

    fun collected(stretches: List<Stretch>): Map<Int, Set<Int>> {
        val out = HashMap<Int, MutableSet<Int>>()
        for ((edge, parts) in stretches.groupBy { it.edge }) {
            val index = network.fileIndex(edge)
            val file = network.files[index]
            val merged = merge(parts)
            var begin = 0.0
            for (piece in file.pieces(network.localEdge(edge))) {
                val end = begin + file.meters(piece)
                val covered = merged.sumOf { (minOf(it.to, end) - maxOf(it.from, begin)).coerceAtLeast(0.0) }
                if (covered >= COVERED * (end - begin)) {
                    file.counted(piece).forEach { out.getOrPut(index) { HashSet() } += it }
                }
                begin = end
            }
        }
        return out
    }

    private fun merge(parts: List<Stretch>): List<Stretch> {
        val out = ArrayList<Stretch>()
        for (part in parts.sortedBy { it.from }) {
            val last = out.lastOrNull()
            if (last != null && part.from <= last.to + 1) {
                out[out.size - 1] = last.copy(to = maxOf(last.to, part.to))
            } else {
                out += part
            }
        }
        return out
    }

    private fun thin(segment: Segment): List<TrackPoint> {
        val out = ArrayList<TrackPoint>()
        for (p in segment) if (out.isEmpty() || Geo.distance(out.last(), p) >= tuning.spacing(p.accuracy)) out += p
        // Or a poor accuracy would cut off the end of the way.
        if (out.isNotEmpty() && Geo.distance(out.last(), segment.last()) >= tuning.spacing) out += segment.last()
        return out
    }

    private fun fit(distance: Double, sigma: Double) = -0.5 * (distance / sigma) * (distance / sigma)

    private fun follow(
        last: Step, candidates: List<RoadNetwork.Near>, x: Double, y: Double, millis: Long?, sigma: Double,
    ): List<State> {
        val straight = hypot(x - last.x, y - last.y)
        if (straight > tuning.gap) return emptyList()
        var limit = straight * 2 + 150
        if (millis != null && last.millis != null) {
            limit = minOf(limit, (millis - last.millis) / 1000.0 * network.movement.maxSpeed + 50)
        }
        val best = DoubleArray(candidates.size) { Double.NEGATIVE_INFINITY }
        val origin = IntArray(candidates.size) { -1 }
        // A way much longer or shorter than the straight line is unlikely; long steps may wind more.
        val scale = tuning.detour + straight * 0.05
        last.states.forEachIndexed { i, state ->
            search.run(state.position, limit)
            candidates.forEachIndexed { j, candidate ->
                val way = search.distance(candidate.position)
                if (way <= limit) {
                    val score = state.score - abs(way - straight) / scale
                    if (score > best[j]) {
                        best[j] = score
                        origin[j] = i
                    }
                }
            }
        }
        return candidates.indices.filter { origin[it] >= 0 }
            .map { State(candidates[it].position, best[it] + fit(candidates[it].distance, sigma), origin[it]) }
    }

    private fun trace(chain: List<Step>): List<Stretch> {
        if (chain.size < 2) return emptyList()
        val path = arrayOfNulls<State>(chain.size)
        path[chain.size - 1] = chain.last().states.maxBy { it.score }
        for (i in chain.size - 1 downTo 1) path[i - 1] = chain[i - 1].states[path[i]!!.previous]
        return (1 until chain.size).flatMap { i ->
            val a = chain[i - 1]
            val b = chain[i]
            search.run(path[i - 1]!!.position, hypot(b.x - a.x, b.y - a.y) * 2 + 151)
            search.way(path[i]!!.position).asReversed()
        }
    }

    private companion object {
        const val MAX_CANDIDATES = 12
        const val COVERED = 0.8
        const val FAR = 50.0
    }
}
