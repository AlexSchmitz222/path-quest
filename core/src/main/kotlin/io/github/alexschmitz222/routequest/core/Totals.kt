// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import kotlin.math.max

/** One finished recording, as far as the totals need it. */
data class RecordingSummary(val meters: Double, val epochDay: Long, val night: Boolean, val border: Boolean)

/** Running totals. Deliberately no list of days or recordings (data minimisation). */
data class Totals(
    val recordings: Int = 0, val meters: Double = 0.0, val longestMeters: Double = 0.0,
    val activeDays: Int = 0, val streak: Int = 0, val bestStreak: Int = 0, val lastActiveDay: Long? = null,
    val night: Boolean = false, val border: Boolean = false,
) {
    fun plus(recording: RecordingSummary): Totals {
        if (recording.meters < MIN_RECORDING_METERS) return this
        return copy(
            recordings = recordings + 1,
            meters = meters + recording.meters,
            longestMeters = max(longestMeters, recording.meters),
            night = night || recording.night,
            border = border || recording.border,
        ).withDay(recording.epochDay)
    }

    fun currentStreak(today: Long): Int = if (lastActiveDay != null && lastActiveDay >= today - 1) streak else 0

    private fun withDay(day: Long): Totals {
        // The same day counts once; an earlier one means the clock was set back and is ignored.
        if (lastActiveDay != null && day <= lastActiveDay) return this
        val next = if (lastActiveDay != null && day == lastActiveDay + 1) streak + 1 else 1
        return copy(activeDays = activeDays + 1, streak = next, bestStreak = max(bestStreak, next), lastActiveDay = day)
    }

    private companion object {
        /** Shorter recordings are mostly GPS noise around one spot. */
        const val MIN_RECORDING_METERS = 100.0
    }
}
