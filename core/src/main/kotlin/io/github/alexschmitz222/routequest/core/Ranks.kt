// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

object Ranks {
    /** Collected km from which each rank applies. */
    val thresholds: List<Int> = listOf(0, 10, 50, 200, 500, 2000, 10000)

    /** Index into [thresholds]. */
    fun of(collectedMeters: Double): Int = thresholds.indexOfLast { collectedMeters >= it * 1000.0 - EPSILON }.coerceAtLeast(0)

    /** Null at the top rank. */
    fun missingMeters(collectedMeters: Double): Double? =
        thresholds.getOrNull(of(collectedMeters) + 1)?.let { it * 1000.0 - collectedMeters }
}
