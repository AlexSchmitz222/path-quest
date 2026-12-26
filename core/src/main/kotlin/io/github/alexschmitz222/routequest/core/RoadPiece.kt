// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

/**
 * What a user can choose to collect. [id] is stored. Tracks include service roads, paths everything for feet and bicycles, rails
 * trains and trams but no undergrounds. The order is the one of the road files.
 */
enum class RoadKind(val id: String) {
    STREET("street"),
    TRACK("track"),
    PATH("path"),
    RAIL("rail"),
    ;

    companion object {
        fun of(id: String): RoadKind? = entries.firstOrNull { it.id == id }
    }
}

/** A countable piece of the road network. [street] is null for unnamed roads and ignored for everything but streets. */
data class RoadPiece(val id: Int, val kind: RoadKind, val meters: Double, val municipality: String, val street: String?)

/** A collected piece as it is stored: lat, lon, lat, lon … in 1/100 000 degree. Equal lines are the same piece. */
data class Line(val kind: RoadKind, val e5: List<Int>) {
    fun meters(): Double = (0 until e5.size / 2 - 1).sumOf {
        val i = 2 * it
        Geo.distance(e5[i] / RoadFile.E5, e5[i + 1] / RoadFile.E5, e5[i + 2] / RoadFile.E5, e5[i + 3] / RoadFile.E5)
    }
}
