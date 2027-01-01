// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

/** WAITING: receiver off, the motion sensor or a [LeavingSign] wakes it. PROBING: looks whether somebody really travels. HELD: not now. */
enum class StandbyPhase { WAITING, PROBING, HELD }

/** Why a search began no recording. */
enum class SearchEnd { NO_RECEPTION, NOT_TRAVELLING }

/** What tells besides the motion sensor that somebody may leave: no Wi-Fi any more, headphones or a car connected, or a charger. */
enum class LeavingSign { WIFI_LOST, AUDIO, CHARGER }

/**
 * Decides when an automatic recording begins. Knows no clock, like [Recorder]. Everything is only in memory: the positions of a search
 * are gone if nothing comes of it, and the place where the phone rests is forgotten with the process. [searched] is told how long the
 * receiver ran for every search, whatever came of it, and [inVain] how one ended that began no recording.
 *
 * Searches are short, and so are the pauses between them: nearly every search finds somebody who only walked through the flat, and the
 * next movement may be the departure already. AutoStartReport shows what every number here costs and brings.
 */
class AutoStart(private val searched: (millis: Long) -> Unit = {}, private val inVain: (SearchEnd) -> Unit = {}) {
    private class Sign(val kind: LeavingSign, val at: Long)

    var phase = StandbyPhase.WAITING
        private set

    /** When the motion sensor last told anything, also while nothing may begin; null before that. */
    var lastMoved: Long? = null
        private set

    /** What told during the search that last began a recording; null if only a movement did. */
    var startedBy: LeavingSign? = null
        private set

    private val pause = SearchPause()

    /** On a charger the battery does not matter, so the pauses stay short. */
    var charging: Boolean by pause::charging

    /** When the phase began; two searches in a row differ only in this. */
    var since = 0L
        private set

    /** These two while [StandbyPhase.PROBING] only. */
    private var departure: Departure? = null
    private var sign: Sign? = null

    /**
     * Where the phone rested last; null if nobody knows. It changes only when the phone rests somewhere else: a place that followed
     * every search would creep along with somebody who walks away.
     */
    private var place: TrackPoint? = null

    /** Until then a movement begins no search; the last one that wanted to waits for the end, but not for longer than it goes on. */
    private var pauseUntil = Long.MIN_VALUE
    private var askedAt: Long? = null

    /** When the last search ended in vain. */
    private var endedAt = Long.MIN_VALUE

    /** Until then a sign says no more than a movement, and how long that takes after the next search in vain. */
    private var signsRestUntil = Long.MIN_VALUE
    private var signsRest = SIGNS_REST_MILLIS

    /** How often the sensor has told about the movement that goes on. */
    private var reports = 0

    /** The sensor of this device tells again while a movement lasts. If it tells only once, nobody can know whether it goes on. */
    private var repeats = false

    /** The motion sensor. */
    fun moved(now: Long) {
        check(now)
        reports = if (movedSince(now - MOVEMENT_MILLIS)) reports + 1 else 1
        if (reports >= REPEATED_REPORTS) repeats = true
        lastMoved = now
        signsRest = SIGNS_REST_MILLIS
        if (phase == StandbyPhase.WAITING) look(now)
    }

    /** Begins a search even in a pause. */
    fun sign(kind: LeavingSign, now: Long) {
        check(now)
        val moved = movedSince(now - BEFORE_SIGN_MILLIS)
        // Who puts on headphones or plugs in the charger at home does not leave.
        if (phase == StandbyPhase.HELD || kind != LeavingSign.WIFI_LOST && pause.connected && !moved) return
        if (phase == StandbyPhase.WAITING) {
            if (now < signsRestUntil) {
                if (moved) look(now)
                return
            }
            enter(StandbyPhase.PROBING, now)
        }
        sign = Sign(kind, now)
    }

    /** Every new connection and the end of the last one. A car may have a network of its own, so a new one need not be home. */
    fun wifi(connected: Boolean, now: Long) {
        pause.wifi(connected)
        pauseUntil = minOf(pauseUntil, now)
        check(now)
    }

    /** Where a recording ended because nobody moved any more; null if nobody knows. */
    fun rested(place: TrackPoint?) {
        this.place = place
    }

    /**
     * The points a recording begins with, once somebody travels; then this waits for the time after it. [speed] in metres per second as
     * the receiver measured it, null if it cannot tell.
     */
    fun add(point: TrackPoint, speed: Float? = null): List<TrackPoint>? {
        val millis = requireNotNull(point.millis) { "a recorded point has a time" }
        check(millis)
        val departure = departure
        // The receiver may first tell where it was hours ago.
        if (departure == null || millis < since) return null
        departure.add(point, speed)
        if (departure.travelling) return begin(departure, millis)
        if (departure.atPlace && (sign == null || isBack(departure, millis))) end(departure, millis)
        return null
    }

    /** When the time of [nextCheck] has come. */
    fun check(now: Long) {
        if (now < nextCheck()) return
        when (phase) {
            StandbyPhase.WAITING -> enter(StandbyPhase.PROBING, now)
            StandbyPhase.PROBING -> end(departure!!, now)
            StandbyPhase.HELD -> enter(StandbyPhase.WAITING, now)
        }
    }

    /** [Long.MAX_VALUE] if only the motion sensor or a sign can end the waiting. */
    fun nextCheck(): Long = when (phase) {
        StandbyPhase.WAITING -> if (goesOn()) pauseUntil else Long.MAX_VALUE
        StandbyPhase.PROBING -> searchEnds(departure!!)
        StandbyPhase.HELD -> since + HOLD_MILLIS
    }

    /** Until then no movement begins a search; null if one would. */
    fun pausedUntil(now: Long): Long? = when (phase) {
        StandbyPhase.WAITING -> pauseUntil
        StandbyPhase.PROBING -> null
        StandbyPhase.HELD -> since + HOLD_MILLIS
    }?.takeIf { it > now }

    /** The receiver goes off for another reason: standby ends, or a recording by hand begins. */
    fun stop(now: Long) {
        if (phase == StandbyPhase.PROBING) enter(StandbyPhase.WAITING, now)
    }

    /**
     * The user stopped or discarded a recording: the same journey must not begin the next one at once. Movement does not make it
     * longer, because who carries the phone all day would never be recorded again.
     */
    fun hold(now: Long) {
        enter(StandbyPhase.HELD, now)
        place = null
        pauseUntil = Long.MIN_VALUE
    }

    private fun movedSince(time: Long): Boolean = lastMoved.let { it != null && it >= time }

    private fun look(now: Long) {
        if (now >= pauseUntil) enter(StandbyPhase.PROBING, now) else askedAt = now
    }

    /** A way to the kitchen is over when the pause ends, a departure is not. */
    private fun goesOn(): Boolean = askedAt.let { it != null && (!repeats || it >= pauseUntil - GOES_ON_MILLIS) }

    private fun searchEnds(departure: Departure): Long {
        val sign = sign
        val quiet = departure.movedAt
        val moved = lastMoved ?: since
        val longest = since + LONGEST_MILLIS
        return when {
            departure.moving -> longest
            quiet != null -> minOf(longest, (if (sign == null) quiet else maxOf(quiet, moved, sign.at)) + PATIENCE_MILLIS)
            // A car park underground.
            sign != null -> if (movedSince(sign.at - BEFORE_SIGN_MILLIS)) longest else minOf(longest, sign.at + SIGN_MILLIS)
            // Whoever first walks through the house and then leaves must not lose the search at the door.
            else -> minOf(since + PATIENCE_MILLIS, maxOf(since, moved) + SILENT_MILLIS)
        }
    }

    /** The Wi-Fi was only gone for a moment. */
    private fun isBack(departure: Departure, now: Long): Boolean =
        sign?.kind == LeavingSign.WIFI_LOST && pause.connected && now - departure.heardAt!! >= BACK_MILLIS

    private fun begin(departure: Departure, now: Long): List<TrackPoint> {
        startedBy = sign?.kind
        enter(StandbyPhase.WAITING, now)
        place = null
        pause.clear()
        pauseUntil = Long.MIN_VALUE
        signsRestUntil = Long.MIN_VALUE
        return departure.points()
    }

    /** In vain. */
    private fun end(departure: Departure, now: Long) {
        val heard = departure.heardAt != null
        if (sign != null) {
            signsRestUntil = now + signsRest
            signsRest = minOf(2 * signsRest, LONGEST_SIGNS_REST_MILLIS)
        }
        enter(StandbyPhase.WAITING, now)
        inVain(if (heard) SearchEnd.NOT_TRAVELLING else SearchEnd.NO_RECEPTION)
        place = if (departure.elsewhere) departure.position else departure.place ?: departure.position
        pauseUntil = now + pause.after(heard)
        // A sensor that tells only once has told all it can: look once more, but not again and again.
        if (!repeats && movedSince(endedAt)) askedAt = now
        endedAt = now
    }

    private fun enter(next: StandbyPhase, now: Long) {
        if (phase == StandbyPhase.PROBING) searched(now - since)
        phase = next
        since = now
        departure = if (next == StandbyPhase.PROBING) Departure(place) else null
        sign = null
        askedAt = null
    }

    companion object {
        /** Metres per second. A speed the receiver is less sure of says nothing. */
        const val SPEED_ACCURACY = 2f

        /** Without any position: so long after the last movement. */
        private const val SILENT_MILLIS = 35_000L

        /** At most that long without any position, and for somebody who has left but may still sit in the car. */
        private const val PATIENCE_MILLIS = 90_000L

        /** For somebody who moves. */
        private const val LONGEST_MILLIS = 3 * 60_000L

        /** After a sign without any movement: it may mean nothing. */
        private const val SIGN_MILLIS = 60_000L
        private const val BACK_MILLIS = 5_000L

        /** A connection that comes and goes all day must not search all day. */
        private const val SIGNS_REST_MILLIS = 10 * 60_000L
        private const val LONGEST_SIGNS_REST_MILLIS = 120 * 60_000L

        /** A movement so shortly before a sign belongs to it: on the way to the car. */
        private const val BEFORE_SIGN_MILLIS = 3 * 60_000L

        /** Reports with less than this between them belong to one movement; it goes on that long before the end of a pause. */
        private const val MOVEMENT_MILLIS = 90_000L
        private const val GOES_ON_MILLIS = 45_000L

        /** Two may be two movements by chance. */
        private const val REPEATED_REPORTS = 3
        private const val HOLD_MILLIS = 20 * 60_000L
    }
}

/** How long the receiver rests after a search in vain. */
private class SearchPause {
    var charging = false
    var connected = false
        private set

    /** Searches in vain during the same connection. */
    private var calm = 0

    /** Searches in a row without any reception. */
    private var silent = 0

    fun wifi(connected: Boolean) {
        this.connected = connected
        clear()
    }

    fun clear() {
        calm = 0
        silent = 0
    }

    fun after(heard: Boolean): Long {
        silent = if (heard) 0 else silent + 1
        return when {
            charging -> SHORT_MILLIS
            // The end of the connection tells about a departure, so there is less and less to look for.
            connected -> WIFI_MILLIS[minOf(calm++, WIFI_MILLIS.lastIndex)]
            // Somebody works in a hall.
            silent >= SILENT_SEARCHES -> SILENT_MILLIS
            else -> SHORT_MILLIS
        }
    }

    private companion object {
        const val SHORT_MILLIS = 40_000L
        const val SILENT_SEARCHES = 5
        const val SILENT_MILLIS = 90_000L
        val WIFI_MILLIS = longArrayOf(SHORT_MILLIS, 2 * 60_000L, 5 * 60_000L, 15 * 60_000L)
    }
}
