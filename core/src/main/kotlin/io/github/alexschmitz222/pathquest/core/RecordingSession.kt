// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import java.time.ZoneId
import java.util.UUID

/** What [RecordingSession.finish] leaves behind: a pending recording, or nothing because nobody moved. */
enum class RecordingResult { PENDING, TOO_SHORT }

/**
 * Connects positions, matching and storage. Everything on one thread that is not the main thread. Every call may throw a
 * [StorageException]; what was collected stays in memory and goes into the next save.
 */
class RecordingSession private constructor(
    private val store: DataStore,
    private val book: RoadBook,
    private val collectors: Collectors,
    val recorder: Recorder,
    private val number: Long,
    private val epochDay: Long,
    /** Null if tracks are not saved. */
    private var track: MutableList<MutableList<TrackPoint>>?,
) {
    /** [parts] of [block] wait for road data; [movement] is null if that has to tell it. */
    private class Unstored(val block: Block, val movement: Movement?, val parts: Map<String, List<Segment>>)

    /** Lines and borders of all blocks so far. What waits is stored at once and not held here. */
    private var found = Found()
    private var countedUntil = 0L

    /** Kinds the user stopped collecting while this recording ran, and wanted gone. */
    private val dropped = HashSet<RoadKind>()

    /** What should wait but could not be written yet. */
    private val unstored = ArrayDeque<Unstored>()

    fun add(point: TrackPoint, onBlock: () -> Unit = {}) {
        val before = recorder.phase
        val block = recorder.add(point)
        // Before the matching, so that a crash in it comes after the call.
        block?.let {
            onBlock()
            collect(it)
        }
        if (block != null || startedResting(before)) save(point.millis!!)
    }

    fun moved(now: Long) = recorder.moved(now)

    /** The user no longer wants tracks to be saved. */
    fun dropTrack(nowMillis: Long) {
        if (track == null) return
        track = null
        save(nowMillis)
    }

    /** The user no longer collects [kind] and wants its lines gone; that holds for the rest of this recording. */
    fun dropKind(kind: RoadKind, nowMillis: Long) {
        dropped += kind
        found = found.withoutDropped()
        save(nowMillis)
    }

    private fun Found.withoutDropped() =
        if (dropped.isEmpty()) this
        else copy(lines = lines.mapValues { (_, lines) -> lines.filterTo(HashSet()) { it.kind !in dropped } }.filterValues { it.isNotEmpty() })

    fun check(now: Long) {
        val before = recorder.phase
        recorder.check(now)
        if (startedResting(before)) save(now)
    }

    fun save(nowMillis: Long) = store.saveOpenRecording(
        OpenRecording(
            number, recorder.movement, epochDay, nowMillis, recorder.meters, recorder.seconds, recorder.night,
            found.inside, found.outside, found.lines, track?.map { it.toList() }, countedUntil, openPoints(),
            recorder.automatic, recorder.metersBy,
        ),
    )

    /** With the points of blocks that are not stored completely: after a crash they are matched once more. */
    private fun openPoints(): List<TrackPoint> =
        if (unstored.isEmpty()) recorder.points
        else (unstored.flatMap { it.block.segments.flatten() } + recorder.points).distinctBy { it.millis }.sortedBy { it.millis }

    /** Leaves a pending recording and no open one. If that fails, the open one holds all of it, as far as it can be written. */
    fun finish(nowMillis: Long): RecordingResult = try {
        leave(nowMillis)
    } catch (e: StorageException) {
        // What was collected since the last save is only in memory.
        try {
            save(nowMillis)
        } catch (second: StorageException) {
            e.addSuppressed(second)
        }
        throw e
    }

    private fun leave(nowMillis: Long): RecordingResult {
        recorder.finish()?.let(::collect)
        storeWaiting()
        if (recorder.meters < MIN_METERS && found.lines.isEmpty() && !waitingMoved()) {
            discard()
            return RecordingResult.TOO_SHORT
        }
        val saved = track?.takeIf { it.isNotEmpty() }
            ?.let { Track(trackId(it), recorder.mainMovement, null, it) }
        saved?.let(store::saveTrack)
        val summary = RecordingSummary(recorder.meters, epochDay, recorder.night, found.inside && found.outside)
        try {
            store.setPending(Pending(number, nowMillis, summary, found.lines, saved?.id))
        } catch (e: StorageException) {
            // Or a second try would leave two tracks.
            saved?.let { store.deleteTrack(it.id) }
            throw e
        }
        // Last, so that a crash loses nothing; [resume] knows it from the number.
        store.deleteOpenRecording()
        return RecordingResult.PENDING
    }

    /** Ends it and leaves nothing behind. Only deletes, so that it also works when the storage is full. */
    fun discard() {
        // The open one last: as long as it is there, nothing of what waits is matched and collected.
        store.waiting().filter { it.recording == number }.forEach { store.removeWaiting(it.id) }
        store.deleteOpenRecording()
    }

    /** Whether something waits for road data that is more than the trembling of a position while standing still. */
    private fun waitingMoved(): Boolean = store.waiting().any { part ->
        part.recording == number && part.track().any { segment -> segment.any { Geo.distance(segment.first(), it) > STANDING_METERS } }
    }

    /** The same when a crash came right after saving it and the recording ends a second time; so there is only one. */
    private fun trackId(segments: List<Segment>): String =
        UUID.nameUUIDFromBytes("$number ${segments.first().first().millis}".toByteArray()).toString()

    private fun startedResting(before: RecordingPhase) = recorder.phase != before &&
        (recorder.phase == RecordingPhase.RESTING || recorder.phase == RecordingPhase.PAUSED)

    private fun collect(block: Block) {
        countedUntil = block.last
        for (leg in block.legs) {
            val new = leg.segments.map(collectors.of(leg.movement)::collect).fold(Found(), Found::plus)
            found = (found + new.withoutDropped()).copy(waiting = emptyMap())
            // At once, so that the deadlines and "discard" hold also after a crash.
            if (new.waiting.isNotEmpty()) unstored += Unstored(block, leg.movement.takeIf { leg.known }, new.waiting)
        }
        extendTrack(block.segments)
        storeWaiting()
    }

    private fun storeWaiting() {
        while (unstored.isNotEmpty()) {
            val next = unstored.first()
            book.wait(number, next.movement, epochDay, next.block.segments.first().first().millis!!, next.parts)
            unstored.removeFirst()
        }
    }

    /** Appends what the track does not have yet; blocks overlap. */
    private fun extendTrack(segments: List<Segment>) {
        val track = track ?: return
        for (segment in segments) {
            val end = track.lastOrNull()?.last()?.millis ?: Long.MIN_VALUE
            val new = segment.filter { it.millis!! > end }
            if (new.isEmpty()) continue
            if (new.size < segment.size) track.last().addAll(new) else track.add(new.toMutableList())
        }
    }

    companion object {
        /** Metres. Shorter than this and without a road, nobody was on the way. */
        private const val MIN_METERS = 100.0

        /** Metres; like the recorder, which sees no movement in less. */
        private const val STANDING_METERS = 40.0

        /**
         * The previous recording can no longer be discarded, and points that waited too long are deleted: with automatic recording the
         * app may not be opened for weeks. An interrupted recording is replaced: resume or delete it first. Without a [movement] it is
         * automatic: it tells the movement itself, begins with the [points] of [AutoStart] and ends instead of pausing.
         */
        fun start(
            store: DataStore, book: RoadBook, districts: Districts, library: RoadSource, kinds: Set<RoadKind>,
            movement: Movement?, saveTrack: Boolean, zone: ZoneId, canWake: Boolean, nowMillis: Long, today: Long,
            points: List<TrackPoint> = emptyList(),
        ): RecordingSession {
            book.keep()
            store.applyDeadlines(nowMillis, today)
            val collectors = Collectors(districts, kinds, library)
            val recorder = Recorder(movement, zone, canWake, if (movement == null) MovementGuess(collectors) else null)
            val session = RecordingSession(
                store, book, collectors, recorder, store.nextRecording(), today, if (saveTrack) ArrayList() else null,
            )
            session.save(0)
            points.forEach(session::add)
            return session
        }

        /** Goes on with the interrupted one; null without one. */
        fun resume(
            store: DataStore, book: RoadBook, districts: Districts, library: RoadSource, kinds: Set<RoadKind>,
            saveTrack: Boolean, zone: ZoneId, canWake: Boolean,
        ): RecordingSession? {
            val open = store.openRecording() ?: return null
            // The crash came between the last two steps of [finish].
            if (store.pending()?.recording == open.number) {
                store.deleteOpenRecording()
                return null
            }
            val collectors = Collectors(districts, kinds, library)
            val recorder = Recorder(open.movement, zone, canWake, if (open.automatic) MovementGuess(collectors) else null)
            recorder.restore(open.meters, open.seconds, open.night, open.countedUntil, open.points, open.metersBy)
            // Switched off it holds at once, switched on from the next recording.
            val track = if (saveTrack) open.track?.mapTo(ArrayList()) { it.toMutableList() } else null
            val session = RecordingSession(store, book, collectors, recorder, open.number, open.epochDay, track)
            session.found = Found(open.lines, inside = open.inside, outside = open.outside)
            session.countedUntil = open.countedUntil
            return session
        }
    }
}
