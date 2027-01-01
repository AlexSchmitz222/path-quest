// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

/**
 * What the positions of one search say: whether the phone is still at the [place] where it rested, has left it, or travels. If nobody
 * knows the place, the first positions tell it.
 */
internal class Departure(private val rested: TrackPoint?) {
    /** A position with the metres per second there; null if nobody can tell them. [measured]: by the receiver. */
    private class Fix(val point: TrackPoint, val speed: Double?, val measured: Boolean) {
        val accuracy = accuracy(point)
        val fast = measured && speed!! >= DRIVING && accuracy <= DRIVING_ACCURACY
        val slow = speed != null && speed < WALKING
    }

    var place = rested
        private set

    /** When the first usable position came. */
    var heardAt: Long? = null
        private set

    /** When the last position came that showed the phone [moving]; before that like [heardAt]. */
    var movedAt: Long? = null
        private set

    private val fixes = ArrayList<Fix>()
    private val latest get() = fixes.takeLast(LATEST_FIXES)

    /** Where the phone is, as well as anybody knows. */
    val position: TrackPoint? get() = fixes.takeLast(POSITION_FIXES).minByOrNull { it.accuracy }?.point

    /** Several positions, because a single slow one may be a walker at a kerb. */
    val atPlace: Boolean get() = latest.size == LATEST_FIXES && latest.all(::rests)

    /** Hardly moving, but not at the old place any more: in the car, or at the next stop. */
    val elsewhere: Boolean get() = latest.size == LATEST_FIXES && latest.all { it.slow && left(it) }

    val moving: Boolean get() = speed(latest) >= WALKING

    val travelling: Boolean get() = drives() || goesAway()

    /** [speed] as the receiver measured it, null if it cannot tell. */
    fun add(point: TrackPoint, speed: Float?) {
        if (point.accuracy != null && point.accuracy > Tracks.MAX_ACCURACY) return
        val millis = point.millis!!
        val first = heardAt ?: millis.also { heardAt = it }
        fixes += Fix(point, speed?.toDouble() ?: speedTo(point), speed != null)
        if (movedAt == null || moving) movedAt = millis
        if (place == null && millis - first >= PLACE_MILLIS) place = position
    }

    /**
     * What a recording begins with: from the last moment at the old place on, even if the search began too late to see it there. Not
     * every position, because so close together they would count the trembling of the reception as distance.
     */
    fun points(): List<TrackPoint> {
        val left = fixes.drop(fixes.indexOfLast(::rests).coerceAtLeast(0)).map { it.point }
        val kept = arrayListOf(left.first())
        for (point in left) if (point.millis!! - kept.last().millis!! >= STEP_MILLIS) kept += point
        if (kept.last() !== left.last()) kept += left.last()
        return listOfNotNull(missed()) + kept
    }

    /** The old place, at the time somebody this fast left it. The [Matcher] finds the way from there, unless it is too far. */
    private fun missed(): TrackPoint? {
        val first = fixes.first()
        val from = rested?.takeIf { left(first) && fixes.none(::rests) } ?: return null
        val meters = Geo.distance(from, first.point)
        // Who walked away may stand at a kerb right now.
        val speed = maxOf(speed(latest), WALKING)
        if (meters > reach(speed)) return null
        return from.copy(millis = first.point.millis!! - (meters / speed * 1000).toLong())
    }

    /** By car, train or bicycle: the receiver says that it is fast, and the positions say so too. */
    private fun drives(): Boolean {
        val fast = fixes.takeLast(DRIVE_FIXES).takeLastWhile { it.fast }
        if (fast.size < 2 || place != null && !left(fast.last())) return false
        val seconds = (fast.last().point.millis!! - fast.first().point.millis!!) / 1000.0
        return meters(fast) >= maxOf(DRIVEN_METERS, speed(fast) * seconds / 2)
    }

    /** On foot, or if the receiver is not good enough for [drives]. In a row and for some time, because indoors a position jumps. */
    private fun goesAway(): Boolean {
        val outside = fixes.takeLastWhile(::farAway)
        return outside.size >= WALK_FIXES && outside.last().point.millis!! - outside.first().point.millis!! >= WALK_MILLIS &&
            meters(outside) >= WALKED_METERS && speed(outside.takeLast(WALK_FIXES)) >= WALKING
    }

    private fun rests(fix: Fix) = fix.slow && !left(fix)

    /** Further than two inaccurate positions of the same place would be from each other. */
    private fun left(fix: Fix): Boolean {
        val from = place ?: return false
        return Geo.distance(from, fix.point) >= maxOf(LEFT_METERS, accuracy(from) + fix.accuracy)
    }

    /** The worse the reception, the further. */
    private fun farAway(fix: Fix): Boolean {
        val from = place ?: return false
        return Geo.distance(from, fix.point) >= maxOf(TRAVEL_METERS, TRAVEL_PER_ACCURACY * maxOf(accuracy(from), fix.accuracy))
    }

    private fun meters(row: List<Fix>) = Geo.distance(row.first().point, row.last().point)

    /** The one in the middle, so that single wrong ones do not count; 0 if none is known. */
    private fun speed(of: List<Fix>): Double = of.mapNotNull { it.speed }.sorted().let { if (it.isEmpty()) 0.0 else it[it.size / 2] }

    /** For a receiver that does not measure it. Over some time, because the trembling of the reception hides a walk. */
    private fun speedTo(point: TrackPoint): Double? {
        val from = fixes.firstOrNull { point.millis!! - it.point.millis!! <= LONGEST_SPEED_MILLIS } ?: return null
        val millis = point.millis!! - from.point.millis!!
        if (millis < SPEED_MILLIS) return null
        return maxOf(0.0, Geo.distance(from.point, point) - maxOf(from.accuracy, accuracy(point))) * 1000 / millis
    }

    private companion object {
        const val LEFT_METERS = 30.0
        const val TRAVEL_METERS = 100.0
        const val TRAVEL_PER_ACCURACY = 4.0

        /** Metres per second. */
        const val WALKING = 0.8
        const val DRIVING = 3.0

        /** Metres. */
        const val DRIVING_ACCURACY = 30.0
        const val DRIVEN_METERS = 15.0
        const val WALKED_METERS = 10.0

        const val LATEST_FIXES = 3
        const val DRIVE_FIXES = 10
        const val WALK_FIXES = 5
        const val WALK_MILLIS = 15_000L
        const val POSITION_FIXES = 10

        /** So long the first positions may still get better. */
        const val PLACE_MILLIS = 4_000L

        const val SPEED_MILLIS = 15_000L
        const val LONGEST_SPEED_MILLIS = 20_000L

        /** Between two points of a recording; as often as the most saving [Accuracy] asks for them on foot. */
        const val STEP_MILLIS = 5_000L

        /** As fast as most cars are soon, and hardly any bicycle. */
        const val CAR = 6.7

        /**
         * So far there are few enough ways to choose from: MatchReport found at most one percentage point more wrong roads. Whoever is
         * slower may take more of them.
         */
        fun reach(speed: Double): Double = if (speed >= CAR) 500.0 else if (speed >= DRIVING) 250.0 else 150.0

        fun accuracy(point: TrackPoint): Double = (point.accuracy ?: Tracks.MAX_ACCURACY).toDouble()
    }
}
