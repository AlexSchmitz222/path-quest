// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

/** How the user moves. Stored by [id], never by name. [maxSpeed] in metres per second. */
enum class Movement(val id: String, val maxSpeed: Double) {
    CAR("car", 70.0),
    BIKE("bike", 25.0),
    WALK("walk", 10.0),
    ;

    companion object {
        fun of(id: String): Movement? = entries.firstOrNull { it.id == id }
    }
}

/** [millis] is null for imported points without a time. [accuracy] in metres, null if unknown. */
data class TrackPoint(val lat: Double, val lon: Double, val millis: Long?, val accuracy: Float? = null)

/** Points between two segments were not recorded (pause, gap): never draw or measure across. */
typealias Segment = List<TrackPoint>

data class Track(val id: String, val movement: Movement, val name: String?, val segments: List<Segment>)
