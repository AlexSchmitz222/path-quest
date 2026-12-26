// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

/** [done] is a cache, so that progress stays visible after the road data of the region was deleted. */
data class RegionData(val region: String, val lines: Set<Line>, val done: Map<String, AreaSum>)

data class State(val totals: Totals = Totals(), val stickers: Set<String> = emptySet(), val lastRecording: Long = 0)

/** The last recording until it is kept or discarded. [recording] is a plain counter. */
data class Pending(
    val recording: Long, val savedMillis: Long, val summary: RecordingSummary,
    val lines: Map<String, Set<Line>>, val trackId: String?,
)

/** Points that wait for the road data of [region]. */
data class Waiting(
    val id: String, val recording: Long, val region: String, val movement: Movement, val epochDay: Long,
    val segments: List<List<WaitingPoint>>,
)

/** [seconds] since the start of the recording, never a time of day. */
data class WaitingPoint(val latE5: Int, val lonE5: Int, val seconds: Int, val accuracy: Int?)

/**
 * A stored file is damaged or from a newer app. It is never overwritten or deleted because of that. The message names the
 * file only, never its contents.
 */
class StorageException(val file: String, val newer: Boolean, cause: Throwable? = null) :
    Exception(if (newer) "$file is from a newer version of the app" else "$file is damaged", cause)
