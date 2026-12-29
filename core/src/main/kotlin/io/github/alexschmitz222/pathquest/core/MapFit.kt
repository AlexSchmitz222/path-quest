// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.log2
import kotlin.math.min
import kotlin.math.tan

/** Whether something fits on the map, which is drawn in Web Mercator with tiles of 512 dp. */
object MapFit {
    private const val TILE = 512.0

    /** The zoom at which an area in degrees just fits into [width] × [height] dp. Both must be more than 0. */
    fun zoom(south: Double, west: Double, north: Double, east: Double, width: Double, height: Double): Double =
        log2(min(width / ((east - west) / 360), height / (y(north) - y(south))) / TILE)

    /** As a share of the world's height, growing to the north. */
    private fun y(lat: Double) = asinh(tan(lat * PI / 180)) / (2 * PI)
}
