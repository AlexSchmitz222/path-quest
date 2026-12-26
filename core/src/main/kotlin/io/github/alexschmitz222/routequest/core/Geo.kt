// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object Geo {
    /** Metres. */
    const val EARTH_RADIUS = 6_371_000.0

    /** Haversine distance in metres. */
    fun distance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val sinLat = sin(Math.toRadians(lat2 - lat1) / 2)
        val sinLon = sin(Math.toRadians(lon2 - lon1) / 2)
        val h = sinLat * sinLat + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sinLon * sinLon
        // Rounding can push the value above 1 for opposite points, and asin would answer NaN.
        return 2 * EARTH_RADIUS * asin(sqrt(h.coerceAtMost(1.0)))
    }

    fun distance(a: TrackPoint, b: TrackPoint): Double = distance(a.lat, a.lon, b.lat, b.lon)
}
