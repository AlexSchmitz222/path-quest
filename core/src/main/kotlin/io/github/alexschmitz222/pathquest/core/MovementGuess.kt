// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

/** [points] travelled in one way. Not [known]: the roads could not tell yet, and [movement] is only the likeliest. */
class Leg(val movement: Movement, val known: Boolean, val points: List<TrackPoint>) {
    /** Cleaned. While the movement is not known, nothing is dropped that one of them allows. */
    val segments: List<Segment> by lazy { Tracks.clean(listOf(points), if (known) movement else MovementGuess.WIDEST) }
}

/** [meters]: mean distance between the points and the way found for them. Only [points] of all [of] lie where road data is. */
class Fit(val meters: Double, val points: Int, val of: Int)

fun interface RoadFit {
    fun fit(movement: Movement, segments: List<Segment>): Fit
}

/**
 * Tells from unfiltered points how somebody travelled: by the speed, and where that leaves a choice, by the roads or railways
 * that fit better.
 */
class MovementGuess(private val roads: RoadFit) {
    /** The movements along [points], in order; neighbours share a point. [before]: the last leg of the way to the first point. */
    fun legs(points: List<TrackPoint>, before: Leg?): List<Leg> = legs(points, before, roads)

    /** By the speed alone, for numbers on the way: quick, reads no road data. */
    fun rough(points: List<TrackPoint>, before: Leg?): List<Leg> = legs(points, before, NO_ROADS)

    /** For points that waited because their movement was not known. [before]: the leg before them, if that is known by now. */
    fun late(points: List<TrackPoint>, before: Leg?): List<Leg> =
        legs(points, before ?: Leg(Movement.CAR, false, emptyList()), roads)

    private fun legs(all: List<TrackPoint>, before: Leg?, roads: RoadFit): List<Leg> {
        val points = ArrayList<TrackPoint>(all.size)
        for (point in all) if (points.isEmpty() || point.millis!! > points.last().millis!!) points += point
        if (points.isEmpty()) return emptyList()
        if (points.size == 1) return listOf(Leg(before?.movement ?: Movement.WALK, before?.known ?: true, points))
        val steps = steps(points)
        val legs = ArrayList<Leg>()
        for (range in stretches(steps)) {
            val last = legs.lastOrNull() ?: before
            val speed = speed(steps.subList(range.first, range.last + 1))
            val leg = decide(points.subList(range.first, range.last + 2), speed, last, roads)
            // The same as before after all, such as a traffic jam: in one piece, or the road at the seam would be lost.
            val same = legs.lastOrNull()?.takeIf { it.movement == leg.movement && it.known == leg.known }
            if (same != null) legs[legs.lastIndex] = Leg(leg.movement, leg.known, same.points + leg.points.drop(1)) else legs += leg
        }
        return legs
    }

    /** The way between two neighbouring points; [speed] in metres per second over at least [WINDOW_MILLIS] around it. */
    private class Step(val millis: Long, val speed: Double)

    private fun steps(points: List<TrackPoint>): List<Step> {
        fun millis(from: Int, to: Int) = points[to].millis!! - points[from].millis!!
        return List(points.size - 1) { i ->
            var from = i
            var to = i + 1
            while (millis(from, to) < WINDOW_MILLIS) {
                // A long way without a point says nothing about the time before and after it.
                val back = from > 0 && millis(from - 1, from) < WINDOW_MILLIS
                val on = to < points.lastIndex && millis(to, to + 1) < WINDOW_MILLIS
                if (back && (!on || millis(from, i) <= millis(i + 1, to))) from-- else if (on) to++ else break
            }
            Step(millis(i, i + 1), Geo.distance(points[from], points[to]) / (millis(from, to) / 1000.0))
        }
    }

    /** Cuts where somebody got in or out. What is too short for that belongs to its neighbours. */
    private fun stretches(steps: List<Step>): List<IntRange> {
        val riding = BooleanArray(steps.size) { steps[it].speed > WALK_SPEED }
        for (run in runs(riding)) {
            if (riding[run.first] && run.sumOf { steps[it].millis } < MIN_RIDE_MILLIS) run.forEach { riding[it] = false }
        }
        if (riding.any { it }) {
            for (run in runs(riding)) {
                if (!riding[run.first] && !walk(run.map(steps::get))) run.forEach { riding[it] = true }
            }
        }
        return runs(riding)
    }

    /** Not a traffic light, a station or a trembling position. */
    private fun walk(steps: List<Step>) =
        steps.sumOf { it.millis } >= MIN_WALK_MILLIS && steps.sumOf { it.speed * it.millis / 1000 } >= MIN_WALK_METERS

    private fun runs(values: BooleanArray): List<IntRange> {
        val starts = values.indices.filter { it == 0 || values[it] != values[it - 1] }
        return starts.mapIndexed { i, start -> start until (starts.getOrNull(i + 1) ?: values.size) }
    }

    /** The upper quartile over the time: traffic lights do not slow it down, outliers do not raise it. */
    private fun speed(steps: List<Step>): Double {
        val sorted = steps.sortedByDescending { it.speed }
        var left = sorted.sumOf { it.millis } / 4
        return sorted.first { left -= it.millis; left < 0 }.speed
    }

    /** What the speed allows. The first one is taken unless another one fits better. */
    private fun choice(speed: Double, last: Leg?): List<Movement> {
        val usual = when {
            speed <= WALK_SPEED -> listOf(Movement.WALK)
            // Trams are as slow as bicycles, and so are cars in a town, but only the roads can tell.
            speed <= BIKE_SPEED -> listOf(Movement.BIKE, Movement.TRAIN)
            speed <= FAST_BIKE_SPEED -> listOf(Movement.CAR, Movement.BIKE, Movement.TRAIN)
            else -> listOf(Movement.CAR, Movement.TRAIN)
        }
        val before = last?.movement
        return when {
            // Slow points after an unknown vehicle may come from a traffic jam.
            last?.known == false -> usual + (listOf(Movement.CAR, Movement.TRAIN) - usual.toSet())
            before == null -> usual
            before in usual -> listOf(before) + (usual - before)
            before == Movement.WALK -> if (speed <= WALK_SPEED * CLEARLY) listOf(before) else usual
            before == Movement.BIKE && speed > BIKE_SPEED -> usual
            // No train goes at walking pace for long.
            before == Movement.TRAIN -> usual + before
            // A car in a traffic jam stays a car, unless it leaves the road.
            else -> listOf(before) + usual
        }
    }

    private fun decide(points: List<TrackPoint>, speed: Double, last: Leg?, roads: RoadFit): Leg {
        val choice = choice(speed, last)
        val first = choice.first()
        if (choice.size == 1) return Leg(first, true, points)
        val segments = Tracks.clean(listOf(points), WIDEST).map(::moving)
        val fits = choice.associateWith { roads.fit(it, segments) }
        val usual = fits.getValue(first)
        if (usual.points < MIN_POINTS) return Leg(first, false, points)
        val before = last?.takeIf { it.known }?.movement
        val best = choice.minBy { fits.getValue(it).meters + doubt(it, first, before, speed) }
        // What a few points say must not decide about the rest of the way, unless they only confirm it.
        val enough = usual.points >= SURE_POINTS || best == before
        val known = enough && (best != first || usual.points * 2 > usual.of)
        return Leg(best, known, points)
    }

    /** Without the points of standing still: many of them at one place would outvote the way. */
    private fun moving(segment: Segment): Segment {
        val out = ArrayList<TrackPoint>()
        for (point in segment) if (out.isEmpty() || Geo.distance(out.last(), point) >= MOVED_METERS) out += point
        return out
    }

    /** Metres by which [movement] has to fit better. */
    private fun doubt(movement: Movement, first: Movement, before: Movement?, speed: Double): Double {
        val tie = when {
            movement == first -> 0.0
            // Bicycles may use nearly every road and the cycleway beside it, so a car always fits them a little better too.
            movement == Movement.BIKE && speed > BIKE_SPEED * CLEARLY -> CYCLEWAY_METERS
            else -> TIE_METERS
        }
        val road = movement == Movement.CAR || movement == Movement.BIKE
        // Hardly a train is as slow as a bicycle.
        val slow = first == Movement.BIKE
        // Some road is always near a railway, hardly ever the other way round. And nobody changes the vehicle without walking.
        return if (road && movement != before && !slow) tie + ROAD_METERS else tie
    }

    // Speeds are estimated and only measured with simulated journeys; to be checked on a phone.
    companion object {
        /** Allows the highest speed and the longest gap. */
        internal val WIDEST = Movement.TRAIN
        private val NO_ROADS = RoadFit { _, segments -> Fit(0.0, 0, segments.sumOf { it.size }) }

        private const val WALK_SPEED = 9 / 3.6
        private const val BIKE_SPEED = 24 / 3.6

        /** A racing bicycle; most who are as fast drive a car. */
        private const val FAST_BIKE_SPEED = 45 / 3.6

        /** So many times faster than usual is no longer the same movement. */
        private const val CLEARLY = 1.3
        private const val WINDOW_MILLIS = 30_000L

        // Both at most as long as the overlap of two blocks, so that the next block sees what was too short in this one.
        private const val MIN_RIDE_MILLIS = 45_000L
        private const val MIN_WALK_MILLIS = 60_000L
        private const val MIN_WALK_METERS = 80.0

        private const val MIN_POINTS = 4
        private const val SURE_POINTS = 8
        private const val TIE_METERS = 1.0
        private const val CYCLEWAY_METERS = 3.0
        private const val ROAD_METERS = 5.0
        private const val MOVED_METERS = 20.0
    }
}
