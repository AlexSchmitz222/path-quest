// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

/** WAITING: receiver off, the motion sensor wakes it. PROBING: looks whether somebody really travels. HELD: not now. */
enum class StandbyPhase { WAITING, PROBING, HELD }

/** Why a search began no recording. */
enum class SearchEnd { NO_RECEPTION, NOT_FAR }

/**
 * Decides when an automatic recording begins. Knows no clock, like [Recorder]. The points of a search are only in memory and
 * gone if nothing comes of it.
 */
class AutoStart {
    var phase = StandbyPhase.WAITING
        private set

    /** When the motion sensor last told anything, also while it is ignored; null before that. */
    var lastMoved: Long? = null
        private set

    /** How the last search ended; null if there was none or it began a recording. */
    var lastSearch: SearchEnd? = null
        private set

    private val points = ArrayList<TrackPoint>()

    /** When the phase began. */
    private var since = 0L

    /** The last movement during a search, or its first point if that came later: the time to get away counts from there. */
    private var stirred = 0L

    /** Whether the search heard anything at all, however inaccurate. */
    private var heard = false

    /** Until then the motion sensor is ignored, longer after every search in vain. */
    private var restUntil = Long.MIN_VALUE
    private var rest = FIRST_REST_MILLIS

    /** The motion sensor. [charging]: the battery does not matter, so no rest after a search in vain. */
    fun moved(now: Long, charging: Boolean = false) {
        check(now)
        lastMoved = now
        when (phase) {
            StandbyPhase.WAITING -> if (charging || now >= restUntil) enter(StandbyPhase.PROBING, now)
            // Who first walks through the house and then leaves must not lose the search at the door.
            StandbyPhase.PROBING -> stirred = now
            StandbyPhase.HELD -> Unit
        }
    }

    /** The points so far once somebody travels: they begin the recording, and this waits for the time after it. */
    fun add(point: TrackPoint): List<TrackPoint>? {
        val millis = requireNotNull(point.millis) { "a recorded point has a time" }
        check(millis)
        // The receiver may first tell where it was hours ago.
        if (phase != StandbyPhase.PROBING || millis < since) return null
        if (!heard) {
            heard = true
            stirred = maxOf(stirred, millis)
        }
        if (point.accuracy != null && point.accuracy > Tracks.MAX_ACCURACY) return null
        points += point
        if (!travelled()) return null
        val found = points.toList()
        rest = FIRST_REST_MILLIS
        restUntil = Long.MIN_VALUE
        lastSearch = null
        enter(StandbyPhase.WAITING, millis)
        return found
    }

    /** When the time of [nextCheck] has come. */
    fun check(now: Long) {
        if (now < nextCheck()) return
        if (phase == StandbyPhase.PROBING) {
            lastSearch = if (heard) SearchEnd.NOT_FAR else SearchEnd.NO_RECEPTION
            // Or it would look for satellites all day in an office.
            restUntil = now + rest
            rest = minOf(rest * 2, LONGEST_REST_MILLIS)
        }
        enter(StandbyPhase.WAITING, now)
    }

    /** [Long.MAX_VALUE] while waiting: only the motion sensor ends that. */
    fun nextCheck(): Long = when (phase) {
        StandbyPhase.WAITING -> Long.MAX_VALUE
        StandbyPhase.PROBING ->
            if (heard) minOf(stirred + SEARCH_MILLIS, since + LONGEST_SEARCH_MILLIS)
            else minOf(stirred + SILENT_MILLIS, since + LONGEST_SILENT_MILLIS)
        StandbyPhase.HELD -> since + HOLD_MILLIS
    }

    /** Until when the motion sensor is ignored; null if it is not. */
    fun ignoredUntil(now: Long, charging: Boolean = false): Long? = when (phase) {
        StandbyPhase.WAITING -> restUntil.takeIf { !charging }
        StandbyPhase.PROBING -> null
        StandbyPhase.HELD -> since + HOLD_MILLIS
    }?.takeIf { it > now }

    /**
     * The user stopped or discarded a recording: the same journey must not begin the next one at once. Movement does not make it
     * longer, because who carries the phone all day would never be recorded again.
     */
    fun hold(now: Long) = enter(StandbyPhase.HELD, now)

    private fun enter(next: StandbyPhase, now: Long) {
        phase = next
        since = now
        stirred = now
        heard = false
        points.clear()
    }

    /**
     * Two points in a row far from where the search began. Far from its second point too, because the first one may be the
     * outlier; then all others are far away from it. The worse the reception, the further: indoors a position wanders.
     */
    private fun travelled(): Boolean {
        if (points.size < 4) return false
        val first = points.take(2)
        val last = points.takeLast(2)
        val worst = (first + last).maxOf { it.accuracy ?: Tracks.MAX_ACCURACY }
        val far = maxOf(TRAVEL_METERS, worst * TRAVEL_PER_ACCURACY)
        return last.all { late -> first.all { Geo.distance(it, late) >= far } }
    }

    // Estimated and tried with simulated days only.
    private companion object {
        const val TRAVEL_METERS = 100.0
        const val TRAVEL_PER_ACCURACY = 4.0

        /** Counts from [stirred], the longest one from the first movement. Longer finds hardly more, but costs battery at home. */
        const val SEARCH_MILLIS = 3 * 60_000L
        const val LONGEST_SEARCH_MILLIS = 8 * 60_000L

        /** The same without any point. */
        const val SILENT_MILLIS = 2 * 60_000L
        const val LONGEST_SILENT_MILLIS = 4 * 60_000L
        const val FIRST_REST_MILLIS = 2 * 60_000L
        const val LONGEST_REST_MILLIS = 5 * 60_000L
        const val HOLD_MILLIS = 20 * 60_000L
    }
}
