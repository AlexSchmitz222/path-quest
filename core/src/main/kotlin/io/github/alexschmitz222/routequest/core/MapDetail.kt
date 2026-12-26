// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

/**
 * What the map shows at a zoom level (MapLibre's, with tiles of 512 dp). Each level keeps the number of lines on a screen
 * below about 10 000, measured in the centre of Munich.
 */
enum class MapDetail(val from: Int) {
    /** No roads at all, not even collected ones: only the districts, empty, hatched or filled. */
    DISTRICTS(0),
    COLLECTED(10),
    MAJOR_STREETS(12),
    STREETS(13),
    ALL(14),
    ;

    companion object {
        /** The cut: below this zoom only districts, from it on only roads. */
        val ROADS_FROM = COLLECTED.from

        fun at(zoom: Double): MapDetail = entries.last { zoom >= it.from || it == DISTRICTS }
    }
}
