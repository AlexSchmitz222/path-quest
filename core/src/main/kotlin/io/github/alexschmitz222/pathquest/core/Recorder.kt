// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import java.time.Instant
import java.time.ZoneId
import kotlin.math.max

/**
 * RESTING: standing still, one position a minute. PAUSED: receiver off, the motion sensor wakes it. ENDED: for 2 hours no position
 * showed movement; an automatic recording ends where another one would pause.
 */
enum class RecordingPhase { RUNNING, RESTING, PAUSED, ENDED }

/** Points ready for matching. [last]: time of the newest one. */
class Block(val legs: List<Leg>, val last: Long) {
    /** Cleaned. */
    val segments: List<Segment> get() = legs.flatMap { it.segments }
}

/**
 * Decides when to measure and cuts the points into blocks. It knows no clock: every time comes in as milliseconds of one clock that
 * never jumps. Without reception nobody is standing still: only points can say so.
 *
 * [canWake]: a motion sensor can end a pause. Without one the receiver is never switched off. [guess]: the recording is automatic,
 * and this tells the movement; [chosen] is then only a first idea, such as the one before a crash.
 */
class Recorder(
    private val chosen: Movement?, private val zone: ZoneId, private var canWake: Boolean, private val guess: MovementGuess? = null,
) {
    init {
        require(chosen != null || guess != null) { "only an automatic recording begins without a movement" }
    }

    private class Length(val meters: Double, val millis: Long)

    var phase = RecordingPhase.RUNNING
        private set
    var night = false
        private set

    val automatic: Boolean get() = guess != null

    /** The last leg of the block before. */
    private var before = chosen?.let { Leg(it, guess == null, emptyList()) }

    /** Of an automatic recording it may change with every point. */
    val movement: Movement
        get() = if (guess == null) chosen!! else (legs().lastOrNull() ?: before)?.movement ?: Movement.WALK

    /** Metres of the finished blocks. */
    var metersBy: Map<Movement, Double> = emptyMap()
        private set

    /** The one that went farthest. */
    val mainMovement: Movement get() = metersBy.maxByOrNull { it.value }?.key ?: movement

    private val block = ArrayList<TrackPoint>()

    /** The end of the block before: what lies up to it is counted already. */
    private var countedUntil = 0L
    private var countedMeters = 0.0
    private var countedMillis = 0L

    /** Where movement was seen last, and when; [movedAt] is null until something happened. */
    private var anchor: TrackPoint? = null
    private var movedAt: Long? = null

    /** Like [movedAt], but the motion sensor does not count: a few steps at home must not keep a forgotten recording alive. */
    private var travelledAt: Long? = null
    private var heardAt = 0L

    /** So long there may be no reception before the receiver is switched off. */
    private var patience = NO_RECEPTION_MILLIS

    /** The newest point while standing still; it goes in front of the first one after that. */
    private var held: TrackPoint? = null

    /** Of the open block. */
    val points: List<TrackPoint> get() = block.toList()

    /** Where the phone was last; after the end it is where the next journey begins. */
    val restingPlace: TrackPoint? get() = held ?: block.lastOrNull()

    val meters: Double get() = countedMeters + length(clean()).meters

    /** From the first to the last point, without pauses. */
    val seconds: Long get() = (countedMillis + length(clean()).millis) / 1000

    /** Metres per second over about the last 10 seconds, null at rest. */
    val speed: Double?
        get() {
            if (phase != RecordingPhase.RUNNING) return null
            val segment = clean().lastOrNull() ?: return null
            val end = segment.last().millis!!
            val from = segment.indexOfLast { it.millis!! <= end - SPEED_MILLIS }.coerceAtLeast(0)
            val millis = end - segment[from].millis!!
            if (millis > MAX_SPEED_MILLIS) return null
            return Tracks.length(listOf(segment.subList(from, segment.size))) / (millis / 1000.0)
        }

    /** The finished block if [point] completed one. */
    fun add(point: TrackPoint): Block? {
        if (phase == RecordingPhase.ENDED) return null
        val millis = requireNotNull(point.millis) { "a recorded point has a time" }
        // A bad position still shows that there is reception.
        heardAt = millis
        patience = NO_RECEPTION_MILLIS
        if (point.accuracy != null && point.accuracy > Tracks.MAX_ACCURACY) {
            confirmStanding(point, point.accuracy, millis)
            return null
        }
        phase = phaseAt(point, millis)
        if (phase != RecordingPhase.RUNNING) {
            held = point
            return null
        }
        held?.let(::append)
        held = null
        append(point)
        return if (millis - block.first().millis!! >= BLOCK_MILLIS) cut() else null
    }

    /** The motion sensor. */
    fun moved(now: Long) {
        // An automatic one is woken by [AutoStart] after its end; once it has a position, only positions tell.
        if (phase == RecordingPhase.ENDED || (automatic && travelledAt != null)) return
        if (phase == RecordingPhase.PAUSED) {
            // Until now one was still there.
            held = held?.copy(millis = now)
            // Inside a building there is nothing to find; whoever really leaves wakes it again.
            patience = WOKEN_MILLIS
        }
        phase = RecordingPhase.RUNNING
        movedAt = now
        heardAt = now
        if (travelledAt == null) travelledAt = now
    }

    /** The motion sensor failed: from now on the receiver stays on. */
    fun cannotWake() {
        canWake = false
        if (phase == RecordingPhase.PAUSED) phase = RecordingPhase.RESTING
    }

    /** When the time of [nextCheck] has come. */
    fun check(now: Long) {
        val travelled = travelledAt ?: return
        if (phase == RecordingPhase.ENDED) return
        if (now - travelled >= END_MILLIS) {
            phase = RecordingPhase.ENDED
        } else if (canPause && now - heardAt >= patience) {
            phase = pause
        }
    }

    /** [Long.MAX_VALUE] as long as nothing happened. */
    fun nextCheck(): Long {
        val travelled = travelledAt ?: return Long.MAX_VALUE
        val end = travelled + END_MILLIS
        return if (canPause && phase != RecordingPhase.PAUSED) minOf(end, heardAt + patience) else end
    }

    private val canPause get() = canWake || automatic
    private val pause get() = if (automatic) RecordingPhase.ENDED else RecordingPhase.PAUSED

    /** The rest; null without a usable point. */
    fun finish(): Block? = if (clean().isEmpty()) null else cut()

    /** Goes on with what was stored; [meters] and [seconds] include the open block [points]. */
    fun restore(
        meters: Double, seconds: Long, night: Boolean, countedUntil: Long, points: List<TrackPoint>,
        metersBy: Map<Movement, Double> = emptyMap(),
    ) {
        this.metersBy = metersBy
        block.clear()
        block.addAll(points)
        this.countedUntil = countedUntil
        this.night = night
        val open = length(clean())
        countedMeters = meters - open.meters
        countedMillis = seconds * 1000 - open.millis
    }

    private fun phaseAt(point: TrackPoint, millis: Long): RecordingPhase {
        val from = anchor
        if (from == null || Geo.distance(from, point) > max(MOVE_METERS, point.accuracy?.toDouble() ?: 0.0)) {
            anchor = point
            movedAt = millis
            travelledAt = millis
            return RecordingPhase.RUNNING
        }
        return standing(millis)
    }

    /**
     * An inaccurate position says nothing about movement, but one that may well be the old place agrees with standing still.
     * Otherwise the receiver would run at full speed for hours inside a building.
     */
    private fun confirmStanding(point: TrackPoint, accuracy: Float, millis: Long) {
        val from = anchor ?: return
        if (accuracy > STANDING_ACCURACY || Geo.distance(from, point) > accuracy) return
        phase = standing(millis)
        if (phase != RecordingPhase.RUNNING) held = (held ?: block.lastOrNull())?.copy(millis = millis)
    }

    private fun standing(millis: Long): RecordingPhase {
        val still = millis - movedAt!!
        return when {
            millis - travelledAt!! >= END_MILLIS -> RecordingPhase.ENDED
            still >= PAUSE_MILLIS && canPause -> pause
            still >= REST_MILLIS -> RecordingPhase.RESTING
            else -> RecordingPhase.RUNNING
        }
    }

    private fun append(point: TrackPoint) {
        block.add(point)
        if (Instant.ofEpochMilli(point.millis!!).atZone(zone).hour < NIGHT_END_HOUR) night = true
    }

    /** Without road data, which would take too long for every point. */
    private fun legs(): List<Leg> = guess?.rough(block, before) ?: listOf(Leg(chosen!!, true, block))

    private fun clean(): List<Segment> = legs().flatMap { it.segments }

    /** What [segments] add to the blocks before: an overlapping pair counts once. */
    private fun length(segments: List<Segment>): Length {
        var meters = 0.0
        var millis = 0L
        for (segment in segments) {
            for ((a, b) in segment.zipWithNext()) {
                if (b.millis!! <= countedUntil) continue
                meters += Geo.distance(a, b)
                millis += b.millis - a.millis!!
            }
        }
        return Length(meters, millis)
    }

    /** The next block begins with the last points of this one, so that nothing is lost at the seam. */
    private fun cut(): Block {
        // The points are copied: the legs clean them only when asked.
        val points = block.toList()
        val legs = guess?.legs(points, before) ?: listOf(Leg(chosen!!, true, points))
        val by = HashMap(metersBy)
        for (leg in legs) {
            val length = length(leg.segments)
            countedMeters += length.meters
            countedMillis += length.millis
            by.merge(leg.movement, length.meters, Double::plus)
        }
        metersBy = by
        before = legs.lastOrNull() ?: before
        val last = block.last().millis!!
        countedUntil = last
        block.removeAll { it.millis!! < last - OVERLAP_MILLIS }
        return Block(legs, last)
    }

    private companion object {
        /** Metres from the anchor that count as movement, more with a worse accuracy. */
        const val MOVE_METERS = 40.0

        /** Metres. A worse accuracy could hide a real way. */
        const val STANDING_ACCURACY = 200f
        const val REST_MILLIS = 2 * 60_000L
        const val PAUSE_MILLIS = 20 * 60_000L

        /** A car park underground; the longest tunnel of a city line takes 12 minutes. */
        const val NO_RECEPTION_MILLIS = 30 * 60_000L

        /** The same after the motion sensor ended a pause and no position has come yet. */
        const val WOKEN_MILLIS = 5 * 60_000L
        const val END_MILLIS = 120 * 60_000L
        const val BLOCK_MILLIS = 5 * 60_000L
        const val OVERLAP_MILLIS = 60_000L
        const val SPEED_MILLIS = 10_000L
        const val MAX_SPEED_MILLIS = 30_000L
        const val NIGHT_END_HOUR = 5
    }
}
