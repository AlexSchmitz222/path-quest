// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

object Ranks {
    /** Collected km from which each rank applies. */
    val thresholds: List<Int> = listOf(0, 10, 50, 200, 500, 2000, 10000)

    /** Index into [thresholds]. */
    fun of(collectedMeters: Double): Int = thresholds.indexOfLast { collectedMeters >= it * 1000.0 - EPSILON }.coerceAtLeast(0)

    /** How far the way from the threshold of the rank to the next one is, 0 to 1; 1 at the top rank. */
    fun share(collectedMeters: Double): Float {
        val rank = of(collectedMeters)
        val to = thresholds.getOrNull(rank + 1) ?: return 1f
        val from = thresholds[rank]
        return ((collectedMeters / 1000 - from) / (to - from)).toFloat().coerceIn(0f, 1f)
    }

    /** Null at the top rank. */
    fun missingMeters(collectedMeters: Double): Double? =
        thresholds.getOrNull(of(collectedMeters) + 1)?.let { it * 1000.0 - collectedMeters }
}
