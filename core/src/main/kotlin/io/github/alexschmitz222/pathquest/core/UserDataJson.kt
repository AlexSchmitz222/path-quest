// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

/**
 * The stored form of the user's data. Reading throws [JsonException] for anything unexpected and [StorageException] for a
 * newer version. Writing sorts everything that has no order of its own, so that a file says nothing about what came first.
 */
internal object UserDataJson {
    const val VERSION = 1

    // Ids become file names, also ids from an imported file, so nothing that could leave the folder is allowed.
    val REGION_ID = Regex("[0-9]{5}|[A-Z]{2}-[A-Za-z0-9-]{1,20}")
    val FILE_ID = Regex("[A-Za-z0-9-]{1,100}")

    private val lineOrder = Comparator<List<Int>> { a, b ->
        for (i in 0 until minOf(a.size, b.size)) {
            if (a[i] != b[i]) return@Comparator a[i].compareTo(b[i])
        }
        a.size - b.size
    }

    fun state(state: State): Map<String, Any?> = mapOf(
        "version" to VERSION,
        "totals" to totals(state.totals),
        "stickers" to state.stickers.sorted(),
        "lastRecording" to state.lastRecording,
    )

    fun readState(value: Any?, file: String): State {
        val map = versioned(value, file)
        return State(
            readTotals(obj(map["totals"])),
            list(map["stickers"]).mapTo(mutableSetOf()) { string(it) },
            long(map["lastRecording"]),
        )
    }

    fun region(data: RegionData): Map<String, Any?> = mapOf(
        "version" to VERSION,
        "region" to data.region,
        "lines" to lines(data.lines),
        "done" to done(data.done),
    )

    fun readRegion(value: Any?, file: String): RegionData {
        val map = versioned(value, file)
        return RegionData(id(map["region"], REGION_ID), readLines(map["lines"]), readDone(map["done"]))
    }

    private fun done(done: Map<String, AreaSum>): Map<String, Any?> = done.toSortedMap().mapValues { (_, sum) ->
        listOf(sum.streetMeters, sum.trackMeters, sum.pathMeters, sum.railMeters, sum.streets)
    }

    private fun readDone(value: Any?): Map<String, AreaSum> = obj(value).mapValues { (_, sum) ->
        val values = list(sum)
        if (values.size != 5) fail()
        AreaSum(number(values[0]), number(values[1]), number(values[2]), number(values[3]), int(values[4]))
    }

    fun pending(pending: Pending): Map<String, Any?> = mapOf(
        "version" to VERSION,
        "recording" to pending.recording,
        "savedMillis" to pending.savedMillis,
        "summary" to mapOf(
            "meters" to finite(pending.summary.meters),
            "epochDay" to pending.summary.epochDay,
            "night" to pending.summary.night,
            "border" to pending.summary.border,
        ),
        "lines" to pending.lines.toSortedMap().mapValues { lines(it.value) },
        "trackId" to pending.trackId,
        "stickers" to pending.stickers?.sorted(),
        "done" to pending.done.toSortedMap().mapValues { done(it.value) },
    )

    fun readPending(value: Any?, file: String): Pending {
        val map = versioned(value, file)
        val summary = obj(map["summary"])
        return Pending(
            long(map["recording"]),
            long(map["savedMillis"]),
            RecordingSummary(
                number(summary["meters"]), long(summary["epochDay"]), boolean(summary["night"]), boolean(summary["border"]),
            ),
            obj(map["lines"]).entries.associate { id(it.key, REGION_ID) to readLines(it.value) },
            map["trackId"]?.let { id(it, FILE_ID) },
            // Files from before a recording counted at once have neither.
            map["stickers"]?.let(::list)?.mapTo(mutableSetOf()) { string(it) },
            map["done"]?.let(::obj).orEmpty().mapValues { readDone(it.value) },
        )
    }

    fun waiting(waiting: Waiting): Map<String, Any?> = mapOf(
        "version" to VERSION,
        "id" to waiting.id,
        "recording" to waiting.recording,
        "region" to waiting.region,
        "movement" to waiting.movement?.id,
        "day" to waiting.epochDay,
        "segments" to waiting.segments.map { segment -> segment.map { listOf(it.latE5, it.lonE5, it.seconds, it.accuracy) } },
    )

    fun readWaiting(value: Any?, file: String): Waiting {
        val map = versioned(value, file)
        return Waiting(
            id(map["id"], FILE_ID),
            long(map["recording"]),
            id(map["region"], REGION_ID),
            map["movement"]?.let(::movement),
            long(map["day"]),
            points(map["segments"]) { WaitingPoint(int(it[0]), int(it[1]), int(it[2]), it[3]?.let(::int)) },
        )
    }

    fun track(track: Track): Map<String, Any?> = mapOf(
        "version" to VERSION,
        "id" to track.id,
        "movement" to track.movement.id,
        "name" to track.name,
        "segments" to track.segments.map { segment -> segment.map(::point) },
    )

    fun readTrack(value: Any?, file: String): Track {
        val map = versioned(value, file)
        return Track(
            id(map["id"], FILE_ID),
            movement(map["movement"]),
            map["name"]?.let(::string),
            points(map["segments"], ::readPoint),
        )
    }

    fun openRecording(open: OpenRecording): Map<String, Any?> = mapOf(
        "version" to VERSION,
        "recording" to open.number,
        "movement" to open.movement.id,
        "day" to open.epochDay,
        "savedMillis" to open.savedMillis,
        "meters" to finite(open.meters),
        "seconds" to open.seconds,
        "night" to open.night,
        "inside" to open.inside,
        "outside" to open.outside,
        "lines" to open.lines.toSortedMap().mapValues { lines(it.value) },
        "track" to open.track?.map { segment -> segment.map(::point) },
        "countedUntil" to open.countedUntil,
        "points" to open.points.map(::point),
        "automatic" to open.automatic,
        "metersBy" to open.metersBy.entries.associate { it.key.id to finite(it.value) },
    )

    fun readOpenRecording(value: Any?, file: String): OpenRecording {
        val map = versioned(value, file)
        return OpenRecording(
            long(map["recording"]),
            movement(map["movement"]),
            long(map["day"]),
            long(map["savedMillis"]),
            number(map["meters"]),
            long(map["seconds"]),
            boolean(map["night"]),
            boolean(map["inside"]),
            boolean(map["outside"]),
            obj(map["lines"]).entries.associate { id(it.key, REGION_ID) to readLines(it.value) },
            map["track"]?.let { points(it, ::readPoint) },
            long(map["countedUntil"]),
            segment(map["points"], ::readPoint),
            // Files from before there were automatic recordings have neither.
            map["automatic"]?.let(::boolean) ?: false,
            map["metersBy"]?.let(::obj).orEmpty().entries.associate { movement(it.key) to number(it.value) },
        )
    }

    private fun point(point: TrackPoint): List<Any?> = listOf(
        finite(point.lat), finite(point.lon), point.millis,
        // Through the text of the Float, or 4.8 would be stored as 4.800000190734863.
        point.accuracy?.let { finite(it.toString().toDouble()) },
    )

    private fun readPoint(values: List<Any?>) =
        TrackPoint(number(values[0]), number(values[1]), values[2]?.let(::long), values[3]?.let(::number)?.toFloat())

    /** The object if its version can be read; a newer one is not looked at any further. */
    fun versioned(value: Any?, file: String): Map<String, Any?> {
        val map = obj(value)
        val version = number(map["version"])
        if (version > VERSION) throw StorageException(file, newer = true)
        if (version != VERSION.toDouble()) fail()
        return map
    }

    private fun totals(totals: Totals): Map<String, Any?> = mapOf(
        "recordings" to totals.recordings,
        "meters" to finite(totals.meters),
        "longestMeters" to finite(totals.longestMeters),
        "activeDays" to totals.activeDays,
        "streak" to totals.streak,
        "bestStreak" to totals.bestStreak,
        "lastActiveDay" to totals.lastActiveDay,
        "night" to totals.night,
        "border" to totals.border,
    )

    private fun readTotals(map: Map<String, Any?>) = Totals(
        int(map["recordings"]), number(map["meters"]), number(map["longestMeters"]), int(map["activeDays"]),
        int(map["streak"]), int(map["bestStreak"]), map["lastActiveDay"]?.let(::long), boolean(map["night"]),
        boolean(map["border"]),
    )

    private fun lines(lines: Set<Line>): Map<String, Any?> = RoadKind.entries.associate { kind ->
        kind.id to lines.filter { it.kind == kind }.map { it.e5 }.sortedWith(lineOrder)
    }

    /** A missing kind has no lines; kinds this version does not know are ignored. */
    private fun readLines(value: Any?): Set<Line> {
        val map = obj(value)
        return RoadKind.entries.flatMapTo(mutableSetOf()) { kind ->
            map[kind.id]?.let(::list).orEmpty().map { line ->
                val e5 = list(line).map(::int)
                if (e5.isEmpty() || e5.size % 2 != 0) fail()
                Line(kind, e5)
            }
        }
    }

    private fun <T> points(value: Any?, point: (List<Any?>) -> T): List<List<T>> = list(value).map { segment(it, point) }

    private fun <T> segment(value: Any?, point: (List<Any?>) -> T): List<T> = list(value).map {
        val values = list(it)
        if (values.size != 4) fail()
        point(values)
    }

    // Messages never repeat a value: it may be a position or a name.
    private fun fail(): Nothing = throw JsonException("unexpected value")

    @Suppress("UNCHECKED_CAST")
    fun obj(value: Any?): Map<String, Any?> = value as? Map<String, Any?> ?: fail()
    fun list(value: Any?): List<Any?> = value as? List<Any?> ?: fail()
    fun string(value: Any?): String = value as? String ?: fail()
    private fun boolean(value: Any?): Boolean = value as? Boolean ?: fail()
    private fun number(value: Any?): Double = (value as? Double)?.takeIf { it.isFinite() } ?: fail()
    private fun int(value: Any?): Int = number(value).toInt()
    private fun long(value: Any?): Long = number(value).toLong()
    private fun id(value: Any?, pattern: Regex): String = string(value).takeIf(pattern::matches) ?: fail()
    private fun movement(value: Any?): Movement = Movement.of(string(value)) ?: fail()

    /** NaN or infinity would be written as text that cannot be read again. */
    private fun finite(value: Double): Double = value.also { require(it.isFinite()) { "not a finite number" } }
}
