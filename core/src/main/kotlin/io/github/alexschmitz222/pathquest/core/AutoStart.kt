// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

/** WAITING: receiver off, the motion sensor wakes it. PROBING: looks whether somebody really travels. HELD: not now. */
enum class StandbyPhase { WAITING, PROBING, HELD }

/**
 * Decides when an automatic recording begins. Knows no clock, like [Recorder]. The points of a search are only in memory and
 * gone if nothing comes of it.
 */
class AutoStart {
    var phase = StandbyPhase.WAITING
        private set

    private val points = ArrayList<TrackPoint>()

    /** Start of the search; while [StandbyPhase.HELD] the last movement. */
    private var since = 0L

    /** Whether the search heard anything at all, however inaccurate. */
    private var heard = false

    /** Until then the motion sensor is ignored, longer after every search in vain. */
    private var restUntil = Long.MIN_VALUE
    private var rest = FIRST_REST_MILLIS

    /** The motion sensor. */
    fun moved(now: Long) {
        check(now)
        when (phase) {
            StandbyPhase.WAITING -> if (now >= restUntil) enter(StandbyPhase.PROBING, now)
            StandbyPhase.PROBING -> Unit
            StandbyPhase.HELD -> since = now
        }
    }

    /** The points so far once somebody travels: they begin the recording, and this waits for the time after it. */
    fun add(point: TrackPoint): List<TrackPoint>? {
        val millis = requireNotNull(point.millis) { "a recorded point has a time" }
        check(millis)
        // The receiver may first tell where it was hours ago.
        if (phase != StandbyPhase.PROBING || millis < since) return null
        heard = true
        if (point.accuracy != null && point.accuracy > Tracks.MAX_ACCURACY) return null
        points += point
        if (!travelled()) return null
        val found = points.toList()
        rest = FIRST_REST_MILLIS
        restUntil = Long.MIN_VALUE
        enter(StandbyPhase.WAITING, millis)
        return found
    }

    /** When the time of [nextCheck] has come. */
    fun check(now: Long) {
        if (now < nextCheck()) return
        if (phase == StandbyPhase.PROBING) {
            // Or it would look for satellites all day in an office.
            restUntil = now + rest
            rest = minOf(rest * 2, LONGEST_REST_MILLIS)
        }
        enter(StandbyPhase.WAITING, now)
    }

    /** [Long.MAX_VALUE] while waiting: only the motion sensor ends that. */
    fun nextCheck(): Long = when (phase) {
        StandbyPhase.WAITING -> Long.MAX_VALUE
        StandbyPhase.PROBING -> since + if (heard) SEARCH_MILLIS else SILENT_MILLIS
        StandbyPhase.HELD -> since + HOLD_MILLIS
    }

    /** The user stopped or discarded a recording: the same journey must not begin the next one. */
    fun hold(now: Long) = enter(StandbyPhase.HELD, now)

    private fun enter(next: StandbyPhase, now: Long) {
        phase = next
        since = now
        heard = false
        points.clear()
    }

    /**
     * Two points in a row far from where the search began. Far from its second point too, because the first one may be the
     * outlier; then all others are far away from it.
     */
    private fun travelled(): Boolean {
        if (points.size < 4) return false
        return points.takeLast(2).all { late -> points.take(2).all { Geo.distance(it, late) >= TRAVEL_METERS } }
    }

    // Estimated; to be checked on a phone.
    private companion object {
        const val TRAVEL_METERS = 200.0
        const val SEARCH_MILLIS = 5 * 60_000L

        /** The same without any point. */
        const val SILENT_MILLIS = 2 * 60_000L
        const val FIRST_REST_MILLIS = 2 * 60_000L
        const val LONGEST_REST_MILLIS = 15 * 60_000L
        const val HOLD_MILLIS = 20 * 60_000L
    }
}
