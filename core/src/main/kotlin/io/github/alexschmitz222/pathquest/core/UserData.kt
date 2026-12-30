// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import java.io.IOException

/** [done] is a cache, so that progress stays visible after the road data of the region was deleted. */
data class RegionData(val region: String, val lines: Set<Line>, val done: Map<String, AreaSum>)

data class State(val totals: Totals = Totals(), val stickers: Set<String> = emptySet(), val lastRecording: Long = 0)

/**
 * The last recording as long as it can be discarded. It counts like everything else and is only stored apart from it, so that
 * discarding it leaves nothing to take back. [recording] is a plain counter. [stickers]: the ids of those that came with it; null
 * until [RoadBook] has told what it brought. [done]: as in [RegionData], of its districts together with what is stored there, so
 * that not every start of the app has to count them again.
 */
data class Pending(
    val recording: Long, val savedMillis: Long, val summary: RecordingSummary,
    val lines: Map<String, Set<Line>>, val trackId: String?, val stickers: Set<String>? = null,
    val done: Map<String, Map<String, AreaSum>> = emptyMap(),
)

/** Points that wait for the road data of [region]. [movement] is null if only the roads there can tell it. */
data class Waiting(
    val id: String, val recording: Long, val region: String, val movement: Movement?, val epochDay: Long,
    val segments: List<List<WaitingPoint>>,
)

/**
 * A recording that is running or was interrupted. The only file with times of day besides saved tracks; it is deleted when the
 * recording ends. [inside], [outside]: see [Found]. [automatic]: it began by itself, and [movement] is only the last one of it.
 * [metersBy]: how far each movement went in the blocks that are finished.
 */
data class OpenRecording(
    val number: Long, val movement: Movement, val epochDay: Long, val savedMillis: Long,
    val meters: Double, val seconds: Long, val night: Boolean, val inside: Boolean, val outside: Boolean,
    val lines: Map<String, Set<Line>>, val track: List<Segment>?, val countedUntil: Long, val points: List<TrackPoint>,
    val automatic: Boolean = false, val metersBy: Map<Movement, Double> = emptyMap(),
)

/** [seconds] since the start of the recording, never a time of day. */
data class WaitingPoint(val latE5: Int, val lonE5: Int, val seconds: Int, val accuracy: Int?)

/**
 * A stored file is damaged or from a newer app; it is never overwritten or deleted because of that. Or, with [failedWrite],
 * it could not be written or deleted, or, with [failedRead], not be opened, which says
 * nothing about its content. The message names the file or folder only, never its contents.
 */
class StorageException(
    val file: String, val newer: Boolean, cause: Throwable? = null, val failedWrite: Boolean = false,
    val failedRead: Boolean = false,
) : Exception(
    when {
        failedWrite -> "$file could not be written"
        failedRead -> "$file could not be opened"
        newer -> "$file is from a newer version of the app"
        else -> "$file is damaged"
    },
    cause,
) {
    /** Null if the content of the file is the reason. */
    val problem: StorageProblem? = (cause as? IOException)?.takeIf { failedWrite || failedRead }?.let(StorageProblem::of)

    /** [StorageProblem.message]; null together with [problem]. */
    val systemMessage: String? = problem?.let { StorageProblem.message(cause as IOException) }
}
