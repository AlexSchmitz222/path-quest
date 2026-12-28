// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

/**
 * How the user moves. Stored by [id], never by name. [maxSpeed] in metres per second. [maxGap]: seconds without a position that
 * still belong to one journey; trains get more, because city lines stop several times inside one tunnel.
 */
enum class Movement(val id: String, val maxSpeed: Double, val maxGap: Int) {
    CAR("car", 70.0, 300),
    BIKE("bike", 25.0, 300),
    WALK("walk", 10.0, 300),
    TRAIN("train", 95.0, 1200),
    ;

    companion object {
        fun of(id: String): Movement? = entries.firstOrNull { it.id == id }
    }
}

/** [millis] is null for imported points without a time. [accuracy] in metres, null if unknown. */
data class TrackPoint(val lat: Double, val lon: Double, val millis: Long?, val accuracy: Float? = null)

/** Points between two segments were not recorded (pause, gap): never draw or measure across. */
typealias Segment = List<TrackPoint>

data class Track(val id: String, val movement: Movement, val name: String?, val segments: List<Segment>) {
    /** The first time, null if there is none. */
    val start: Long? get() = segments.firstNotNullOfOrNull { segment -> segment.firstNotNullOfOrNull { it.millis } }

    /** Milliseconds, null if the times do not say how long it took. */
    val duration: Long? get() = Tracks.duration(segments)?.takeIf { it > 0 }
}

/** What a list shows of a track, without its points. */
data class TrackInfo(
    val id: String, val movement: Movement, val name: String?, val start: Long?, val meters: Double, val duration: Long?,
) {
    internal constructor(track: Track) :
        this(track.id, track.movement, track.name, track.start, Tracks.length(track.segments), track.duration)
}
