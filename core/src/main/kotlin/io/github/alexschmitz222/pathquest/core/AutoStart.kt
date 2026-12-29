// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

/** WAITING: receiver off, the motion sensor wakes it. PROBING: looks whether somebody really travels. HELD: not now. */
enum class StandbyPhase { WAITING, PROBING, HELD }

/** Why a search began no recording. */
enum class SearchEnd { NO_RECEPTION, NOT_FAR }

/**
 * Decides when an automatic recording begins. Knows no clock, like [Recorder]. The points of a search are only in memory and
 * gone if nothing comes of it. [accuracy] is asked every time, so that a change holds at once. [searched] is told how long the
 * receiver ran for every search, whatever came of it.
 */
class AutoStart(
    private val accuracy: () -> Accuracy = { Accuracy.DEFAULT },
    private val searched: (millis: Long) -> Unit = {},
) {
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

    /** Searches in vain in a row: each makes the next times longer. */
    private var vain = 0

    /** Until then the motion sensor is ignored. */
    private var restUntil = Long.MIN_VALUE

    /** Until then only a movement that lasts begins a search: the way to the kitchen is short, a journey is not. */
    private var doubtUntil = Long.MIN_VALUE

    /** When the movement that goes on began, and how often the sensor has told about it. */
    private var movingSince = 0L
    private var reports = 0

    /** The sensor of this device tells again while a movement lasts. If it tells only once, nobody can know how long it lasts. */
    private var repeats = false

    /** The motion sensor. [charging]: the battery does not matter, so no rest after a search in vain. */
    fun moved(now: Long, charging: Boolean = false) {
        check(now)
        if (lastMoved.let { it == null || now - it > PAUSE_MILLIS }) {
            movingSince = now
            reports = 0
        }
        reports++
        if (reports >= REPEATED_REPORTS) repeats = true
        lastMoved = now
        when (phase) {
            StandbyPhase.WAITING ->
                if (charging || now >= restUntil && (doubtfulUntil(now) == null || lasts(now))) enter(StandbyPhase.PROBING, now)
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
        vain = 0
        restUntil = Long.MIN_VALUE
        doubtUntil = Long.MIN_VALUE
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
            restUntil = now + REST_MILLIS[minOf(vain, REST_MILLIS.lastIndex)]
            doubtUntil = now + DOUBT_MILLIS[minOf(vain, DOUBT_MILLIS.lastIndex)]
            vain++
        }
        enter(StandbyPhase.WAITING, now)
    }

    /** [Long.MAX_VALUE] while waiting: only the motion sensor ends that. */
    fun nextCheck(): Long = when (phase) {
        StandbyPhase.WAITING -> Long.MAX_VALUE
        StandbyPhase.PROBING -> {
            val still = when {
                // The sensor would have told if the movement went on.
                repeats && vain > 0 && accuracy().lasting != null -> STILL_MILLIS
                heard -> SEARCH_MILLIS
                else -> SILENT_MILLIS
            }
            minOf(stirred + still, since + if (heard) LONGEST_SEARCH_MILLIS else LONGEST_SILENT_MILLIS)
        }
        StandbyPhase.HELD -> since + HOLD_MILLIS
    }

    /** Until when the motion sensor is ignored; null if it is not. */
    fun ignoredUntil(now: Long, charging: Boolean = false): Long? = when (phase) {
        StandbyPhase.WAITING -> restUntil.takeIf { !charging }
        StandbyPhase.PROBING -> null
        StandbyPhase.HELD -> since + HOLD_MILLIS
    }?.takeIf { it > now }

    /** Until when a short movement begins nothing, because the last searches were in vain; null if any movement does. */
    fun doubtfulUntil(now: Long, charging: Boolean = false): Long? =
        doubtUntil.takeIf { phase == StandbyPhase.WAITING && repeats && !charging && accuracy().lasting != null && it > now }

    private fun lasts(now: Long): Boolean = now - movingSince >= (accuracy().lasting ?: 0) * 1000L

    /** The receiver goes off for another reason: standby ends, or a recording by hand begins. */
    fun stop(now: Long) {
        if (phase == StandbyPhase.PROBING) enter(StandbyPhase.WAITING, now)
    }

    /**
     * The user stopped or discarded a recording: the same journey must not begin the next one at once. Movement does not make it
     * longer, because who carries the phone all day would never be recorded again.
     */
    fun hold(now: Long) = enter(StandbyPhase.HELD, now)

    private fun enter(next: StandbyPhase, now: Long) {
        if (phase == StandbyPhase.PROBING) searched(now - since)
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

        /** The same after a search in vain, if [repeats]. */
        const val STILL_MILLIS = 100_000L

        /** After the first, the second and every further search in vain. */
        val REST_MILLIS = longArrayOf(2 * 60_000L, 4 * 60_000L, 5 * 60_000L)
        val DOUBT_MILLIS = longArrayOf(10 * 60_000L, 20 * 60_000L, 30 * 60_000L)

        /** Reports with less than this between them belong to one movement. */
        const val PAUSE_MILLIS = 90_000L

        /** Two may be two movements by chance. */
        const val REPEATED_REPORTS = 3
        const val HOLD_MILLIS = 20 * 60_000L
    }
}
