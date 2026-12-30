// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.attribute.FileTime
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/** A stored track or a waiting part that cannot be read. [file] is relative to the folder, such as "tracks/t1.json". */
data class Unreadable(val file: String, val newer: Boolean)

/**
 * Everything the app stores about the user, as JSON files in [dir], packed with gzip. There must be only one instance per
 * folder: service and user interface share it. Every change reads the file first, so a damaged or newer one is never
 * overwritten. A change that cannot be written throws a [StorageException] with `failedWrite`, a file that cannot be opened
 * one with `failedRead`.
 */
class DataStore(private val dir: File) {
    internal val lock = Any()

    /** Told under [lock] which district was written, so that [RoadBook] can forget what it remembers of it. */
    internal var regionWritten: (String) -> Unit = {}

    /** Told under [lock] what lines a district was given, also if it had them already; [RoadBook.Marked] needs it. */
    internal var linesAdded: (String, Set<Line>) -> Unit = { _, _ -> }

    /** Told before a file or folder is written or deleted; a test lets it fail there. */
    internal var beforeWrite: (String) -> Unit = {}

    /** By file name, until the file changes: reading hundreds of tracks takes seconds. */
    private val trackInfos = HashMap<String, TrackInfo>()

    fun state(): State = synchronized(lock) { read(STATE, UserDataJson::readState) ?: State() }

    /** Empty if there is no file. */
    fun region(id: String): RegionData = synchronized(lock) {
        val name = regionFile(id)
        read(name, UserDataJson::readRegion)?.also { expect(it.region == id, name) } ?: RegionData(id, emptySet(), emptyMap())
    }

    /** Sorted. */
    fun regions(): List<String> = synchronized(lock) { ids(REGIONS, UserDataJson.REGION_ID) }

    fun addLines(region: String, lines: Set<Line>): Unit = synchronized(lock) {
        val data = region(region)
        if (!data.lines.containsAll(lines)) writeRegion(data.copy(lines = data.lines + lines))
        linesAdded(region, lines)
    }

    /** The user removed these lines from the map; also takes them out of the pending recording. */
    fun removeLines(region: String, lines: Set<Line>): Unit = synchronized(lock) {
        // Both are read before the first write, so that one damaged file leaves both as they are.
        val data = region(region)
        val pending = pending()
        val waitingLines = pending?.lines?.get(region).orEmpty()
        // The pending recording first: after a crash in between it cannot bring the lines back.
        if (pending != null && waitingLines.any { it in lines }) {
            writePending(pending.copy(lines = pending.lines + (region to waitingLines - lines)))
        }
        if (data.lines.any { it in lines }) writeRegion(data.copy(lines = data.lines - lines))
    }

    /**
     * The user no longer collects this kind and wants the lines gone; also clears it in [RegionData.done], the pending and the
     * open recording. A running one writes its lines again unless [RecordingSession.dropKind] told it to drop them.
     */
    fun removeKind(kind: RoadKind): Unit = synchronized(lock) {
        val others = RoadKind.entries.toSet() - kind
        fun Set<Line>.kept() = filterTo(mutableSetOf()) { it.kind != kind }
        // Everything is read before the first write, so that one damaged file leaves all as they are.
        val regions = regions().map(::region)
        val pending = pending()
        val open = openRecording()
        for (data in regions) {
            val cleared = data.copy(lines = data.lines.kept(), done = data.done.mapValues { it.value.only(others) })
            if (cleared != data) writeRegion(cleared)
        }
        if (pending != null) writePending(pending.copy(lines = pending.lines.mapValues { it.value.kept() }))
        if (open != null) {
            // Without the districts that are left empty: a recording without lines can be too short.
            val lines = open.lines.mapValues { it.value.kept() }.filterValues { it.isNotEmpty() }
            write(RECORDING, UserDataJson.openRecording(open.copy(lines = lines)))
        }
    }

    /** After new road data: the lines were matched again. */
    fun replaceRegion(data: RegionData): Unit = synchronized(lock) {
        region(data.region)
        writeRegion(data)
    }

    fun setDone(region: String, done: Map<String, AreaSum>): Unit = synchronized(lock) {
        val data = region(region)
        if (data.done != done) writeRegion(data.copy(done = done))
    }

    fun addStickers(ids: Set<String>): Unit = synchronized(lock) {
        val state = state()
        if (!state.stickers.containsAll(ids)) writeState(state.copy(stickers = state.stickers + ids))
    }

    /** One more than any number in use. */
    fun nextRecording(): Long = synchronized(lock) {
        val used = waiting().map { it.recording } + state().lastRecording + (pending()?.recording ?: 0) +
            (openRecording()?.number ?: 0)
        1 + used.max()
    }

    /** Whether a recording is open. Only looks for the file, so it may be asked on the main thread. */
    fun hasOpenRecording(): Boolean = File(dir, RECORDING).exists()

    /** The running or interrupted recording, null without one. */
    fun openRecording(): OpenRecording? = synchronized(lock) { read(RECORDING, UserDataJson::readOpenRecording) }

    fun saveOpenRecording(open: OpenRecording): Unit = synchronized(lock) {
        require(open.lines.keys.all(UserDataJson.REGION_ID::matches)) { "invalid region id" }
        openRecording()
        write(RECORDING, UserDataJson.openRecording(open))
    }

    /** Also removes a damaged file. */
    fun deleteOpenRecording(): Unit = synchronized(lock) { delete(RECORDING) }

    /** Tracks are no longer saved: that holds for the running or interrupted recording, too. */
    fun dropOpenTrack(): Unit = synchronized(lock) {
        val open = openRecording() ?: return
        if (open.track != null) write(RECORDING, UserDataJson.openRecording(open.copy(track = null)))
    }

    /** Null without a recording that can be read. */
    internal fun openNumber(): Long? = synchronized(lock) { readable { openRecording() }?.number }

    fun pending(): Pending? = synchronized(lock) { read(PENDING, UserDataJson::readPending) }

    /** Keeps an older pending one first. */
    fun setPending(pending: Pending): Unit = synchronized(lock) {
        require(pending.lines.keys.all(UserDataJson.REGION_ID::matches)) { "invalid region id" }
        require(pending.trackId == null || UserDataJson.FILE_ID.matches(pending.trackId)) { "invalid track id" }
        keepPending()
        writePending(pending)
    }

    /** Adds lines that were matched later to the pending recording. Does nothing without one. */
    fun addPending(lines: Map<String, Set<Line>>) {
        require(lines.keys.all(UserDataJson.REGION_ID::matches)) { "invalid region id" }
        changePending { pending ->
            val merged = pending.lines.toMutableMap()
            lines.forEach { (region, added) -> merged[region] = merged[region].orEmpty() + added }
            pending.copy(lines = merged)
        }
    }

    /** Does nothing without a pending recording. */
    internal fun changePending(change: (Pending) -> Pending): Unit = synchronized(lock) {
        val pending = pending() ?: return
        val changed = change(pending)
        if (changed != pending) writePending(changed)
    }

    /**
     * Puts the pending recording to the rest: it can no longer be discarded. The order matters: after a crash a second call
     * finishes the work. Adding lines twice does no harm, and the number of the recording, written together with the totals, keeps
     * it from being counted twice.
     */
    fun keepPending(): Unit = synchronized(lock) {
        val pending = pending() ?: return
        for ((region, lines) in pending.lines) {
            val data = region(region)
            val kept = data.copy(lines = data.lines + lines, done = pending.done[region] ?: data.done)
            if (kept != data) writeRegion(kept)
            linesAdded(region, lines)
        }
        val state = state()
        if (pending.recording > state.lastRecording) {
            val stickers = state.stickers + pending.stickers.orEmpty()
            writeState(state.copy(totals = state.totals.plus(pending.summary), stickers = stickers, lastRecording = pending.recording))
        }
        delete(PENDING)
    }

    fun discardPending(): Unit = synchronized(lock) {
        val pending = pending() ?: return
        waiting().filter { it.recording == pending.recording }.forEach { removeWaiting(it.id) }
        pending.trackId?.let(::deleteTrack)
        delete(PENDING)
    }

    /** Sorted by id. Leaves out what cannot be read, see [unreadable]. */
    fun waiting(): List<Waiting> = synchronized(lock) {
        ids(WAITING, UserDataJson.FILE_ID).mapNotNull { readable { readWaiting(it) } }
    }

    /** Also of unreadable files. Quick: reads none of them. */
    internal fun waitingIds(): List<String> = synchronized(lock) { ids(WAITING, UserDataJson.FILE_ID) }

    fun addWaiting(waiting: Waiting): Unit = synchronized(lock) {
        require(UserDataJson.REGION_ID.matches(waiting.region)) { "invalid region id" }
        readWaiting(waiting.id)
        write(waitingFile(waiting.id), UserDataJson.waiting(waiting), date = waiting.epochDay * DAY_MILLIS)
    }

    /** Also removes a damaged file: here the user or the deadline asks for it. */
    fun removeWaiting(id: String): Unit = synchronized(lock) { delete(waitingFile(id)) }

    /** Sorted by id. Leaves out what cannot be read, see [unreadable]. */
    fun tracks(): List<Track> = synchronized(lock) {
        ids(TRACKS, UserDataJson.FILE_ID).mapNotNull { readable { readTrack(it) } }
    }

    /** For one track after the other: [tracks] holds the points of all of them at once. */
    fun trackIds(): List<String> = synchronized(lock) { ids(TRACKS, UserDataJson.FILE_ID) }

    /** Null if there is none or it cannot be read; then [unreadable] names it. */
    fun track(id: String): Track? = synchronized(lock) { readable { readTrack(id) } }

    /** Like [track], but remembered. */
    fun trackInfo(id: String): TrackInfo? = synchronized(lock) {
        val name = trackFile(id)
        trackInfos[name] ?: track(id)?.let(::TrackInfo)?.also { trackInfos[name] = it }
    }

    /**
     * Tracks and waiting points that [tracks] and [waiting] leave out, sorted by file name. One damaged file must not take
     * the whole list, the deadlines and the next recording with it, but it must not vanish silently either.
     */
    fun unreadable(): List<Unreadable> = synchronized(lock) { unreadableTracks() + unreadableWaiting() }

    /** Quick after [trackInfo] of all tracks: what it remembers can be read. */
    fun unreadableTracks(): List<Unreadable> = synchronized(lock) {
        ids(TRACKS, UserDataJson.FILE_ID).filter { trackFile(it) !in trackInfos }
            .mapNotNull { problem(trackFile(it)) { readTrack(it) } }
    }

    fun unreadableWaiting(): List<Unreadable> = synchronized(lock) {
        ids(WAITING, UserDataJson.FILE_ID).mapNotNull { problem(waitingFile(it)) { readWaiting(it) } }
    }

    /** Only for names that [unreadable] returned; anything else does nothing. */
    fun removeUnreadable(file: String): Unit = synchronized(lock) {
        if (unreadable().any { it.file == file }) delete(file)
    }

    /**
     * Renames a damaged file of the collection to `<name>.damaged`, replacing an older one, so that the app goes on without it
     * and nothing is deleted. Only for [STATE], [PENDING], [RECORDING] and the files of the districts; anything else does nothing.
     */
    fun setAside(file: String): Unit = synchronized(lock) {
        val region = file.removePrefix("$REGIONS/").removeSuffix(SUFFIX).takeIf { "$REGIONS/$it$SUFFIX" == file }
            ?.takeIf(UserDataJson.REGION_ID::matches)
        if (region == null && file !in listOf(STATE, PENDING, RECORDING)) return
        writing(file) {
            val damaged = File(dir, file)
            if (damaged.exists()) {
                Files.move(damaged.toPath(), File(dir, "$file$SET_ASIDE").toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
            }
        }
        region?.let(regionWritten)
    }

    fun saveTrack(track: Track): Unit = synchronized(lock) {
        readTrack(track.id)
        write(trackFile(track.id), UserDataJson.track(track))
    }

    internal fun hasTrack(id: String): Boolean = synchronized(lock) { File(dir, trackFile(id)).exists() }

    /** Also removes a damaged file: the user asks for it. */
    fun deleteTrack(id: String): Unit = synchronized(lock) { delete(trackFile(id)) }

    /**
     * Also removes damaged and half written files, the track of the open recording and a damaged recording that was set aside:
     * no position may stay behind. A running recording writes its track again unless it was told to drop it.
     */
    fun deleteAllTracks(): Unit = synchronized(lock) {
        writing(TRACKS) { File(dir, TRACKS).listFiles().orEmpty().forEach { Files.delete(it.toPath()) } }
        delete(RECORDING + SET_ASIDE)
        // A damaged one is left to the user, like everywhere.
        if (openNumber() != null) dropOpenTrack()
    }

    /**
     * Keeps a pending recording after 24 hours, deletes waiting points after 30 days. An unreadable waiting file and a damaged
     * recording that was set aside hold positions too, but their day cannot be read, so the date of the file counts.
     */
    fun applyDeadlines(nowMillis: Long, today: Long): Unit = synchronized(lock) {
        deleteLeftovers()
        (unreadableWaiting().map { it.file } + listOf(RECORDING + SET_ASIDE).filter { File(dir, it).exists() })
            .filter { nowMillis - File(dir, it).lastModified() >= WAITING_MILLIS }
            .forEach(::delete)
        waiting()
            .filter { today - it.epochDay >= WAITING_DAYS || it.epochDay > today + 1 }
            .forEach { removeWaiting(it.id) }
        val pending = pending() ?: return
        val age = nowMillis - pending.savedMillis
        // Far in the future means that the clock was changed; waiting for it could take forever.
        if (age >= PENDING_MILLIS || age < -PENDING_MILLIS) keepPending()
    }

    internal fun writeState(state: State): Unit = synchronized(lock) { write(STATE, UserDataJson.state(state)) }

    private fun writeRegion(data: RegionData) {
        write(regionFile(data.region), UserDataJson.region(data), date = 0)
        regionWritten(data.region)
    }

    private fun writePending(pending: Pending) = write(PENDING, UserDataJson.pending(pending))

    private fun readWaiting(id: String): Waiting? {
        val name = waitingFile(id)
        return read(name, UserDataJson::readWaiting)?.also { expect(it.id == id, name) }
    }

    private fun readTrack(id: String): Track? {
        val name = trackFile(id)
        return read(name, UserDataJson::readTrack)?.also { expect(it.id == id, name) }
    }

    private fun regionFile(id: String): String {
        require(UserDataJson.REGION_ID.matches(id)) { "invalid region id" }
        return "$REGIONS/$id.json"
    }

    private fun waitingFile(id: String) = "$WAITING/${checked(id)}.json"

    private fun trackFile(id: String) = "$TRACKS/${checked(id)}.json"

    private fun checked(id: String): String = id.also { require(UserDataJson.FILE_ID.matches(it)) { "invalid id" } }

    private fun ids(folder: String, pattern: Regex): List<String> = File(dir, folder).list().orEmpty()
        .filter { it.endsWith(SUFFIX) }
        .map { it.removeSuffix(SUFFIX) }
        .filter(pattern::matches)
        .sorted()

    /** Null if there is no file. */
    private fun <T> read(name: String, parse: (Any?, String) -> T): T? {
        val file = File(dir, name)
        if (!file.exists()) return null
        // Apart from unpacking: a file that cannot be opened is not a damaged one.
        val bytes = try {
            file.readBytes()
        } catch (e: IOException) {
            throw StorageException(name, newer = false, e, failedRead = true)
        }
        return try {
            parse(Json.parse(unpack(bytes)), name)
        } catch (e: JsonException) {
            throw StorageException(name, newer = false, e)
        } catch (e: IOException) {
            throw StorageException(name, newer = false, e)
        }
    }

    /** The coordinates of the lines are long and alike: gzip takes about a quarter of the space. */
    private fun pack(text: String): ByteArray =
        ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(text.toByteArray()) } }.toByteArray()

    /** Plain JSON is read too: it starts with a brace, gzip never does. */
    private fun unpack(bytes: ByteArray): String {
        val packed = bytes.size >= 2 && bytes[0] == 0x1f.toByte() && bytes[1] == 0x8b.toByte()
        return String(if (packed) GZIPInputStream(bytes.inputStream()).use { it.readBytes() } else bytes)
    }

    private fun <T> readable(read: () -> T): T? = try {
        read()
    } catch (e: StorageException) {
        null // Not lost: [unreadable] names it.
    }

    private fun problem(name: String, read: () -> Unit): Unreadable? = try {
        read()
        null
    } catch (e: StorageException) {
        Unreadable(name, e.newer)
    }

    /** A file whose content belongs to another name is as useless as a damaged one. */
    private fun expect(matches: Boolean, name: String) {
        if (!matches) throw StorageException(name, newer = false)
    }

    /**
     * Through a temporary file in the same folder, so that there is always either the old or the new content. [date] for a content
     * that has no time on purpose: the date of the file would still tell when somebody was there.
     */
    private fun write(name: String, value: Map<String, Any?>, date: Long? = null): Unit = writing(name) {
        val file = File(dir, name)
        val folder = file.absoluteFile.parentFile!!
        Files.createDirectories(folder.toPath())
        val temporary = File.createTempFile(TEMPORARY_PREFIX, TEMPORARY_SUFFIX, folder)
        try {
            FileOutputStream(temporary).use {
                it.write(pack(Json.write(value)))
                // Without this a power cut can leave an empty file behind the new name.
                it.fd.sync()
            }
            if (date != null) Files.setLastModifiedTime(temporary.toPath(), FileTime.fromMillis(date))
            Files.move(temporary.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            temporary.delete()
        }
    }

    private fun delete(name: String): Unit = writing(name) {
        Files.deleteIfExists(File(dir, name).toPath())
    }

    private fun writing(name: String, change: () -> Unit) {
        if (name == TRACKS) trackInfos.clear() else trackInfos.remove(name)
        try {
            beforeWrite(name)
            change()
        } catch (e: IOException) {
            throw StorageException(name, newer = false, e, failedWrite = true)
        } finally {
            // Every change in a folder dates it anew, which would tell the same as the date of a file. Best effort.
            UNDATED.firstOrNull { name.startsWith("$it/") }?.let { File(dir, it).setLastModified(0) }
        }
    }

    /** Files of writes that a crash interrupted; they can hold positions. */
    private fun deleteLeftovers() {
        listOf("", REGIONS, WAITING, TRACKS)
            .flatMap { File(dir, it).listFiles().orEmpty().asList() }
            .filter { it.name.startsWith(TEMPORARY_PREFIX) && it.name.endsWith(TEMPORARY_SUFFIX) }
            .forEach { writing(it.relativeTo(dir).path) { Files.delete(it.toPath()) } }
    }

    private companion object {
        const val STATE = "state.json"
        const val PENDING = "pending.json"
        const val RECORDING = "recording.json"
        const val REGIONS = "regions"
        const val WAITING = "waiting"
        const val TRACKS = "tracks"

        /** What is in these folders has no time of day on purpose. */
        val UNDATED = listOf(REGIONS, WAITING)
        const val SUFFIX = ".json"
        const val SET_ASIDE = ".damaged"
        const val TEMPORARY_PREFIX = "write-"
        const val TEMPORARY_SUFFIX = ".tmp"
        const val DAY_MILLIS = 24 * 60 * 60 * 1000L
        const val PENDING_MILLIS = DAY_MILLIS
        const val WAITING_DAYS = 30
        const val WAITING_MILLIS = WAITING_DAYS * DAY_MILLIS
    }
}
