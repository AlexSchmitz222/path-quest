// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import kotlin.test.Test
import kotlin.test.assertEquals

class TotalsTest {
    private fun recording(day: Long, meters: Double = 1000.0, night: Boolean = false, border: Boolean = false) =
        RecordingSummary(meters, day, night, border)

    @Test fun `short recordings change nothing`() {
        assertEquals(Totals(), Totals().plus(recording(20812, meters = 99.0, night = true, border = true)))
    }

    @Test fun `distances and flags add up`() {
        val totals = Totals()
            .plus(recording(20812, meters = 3000.0, night = true))
            .plus(recording(20812, meters = 100.0, border = true))
        assertEquals(3100.0, totals.meters)
        assertEquals(3000.0, totals.longestMeters)
        assertEquals(true, totals.night)
        assertEquals(true, totals.border)
    }

    @Test fun `days and streaks`() {
        val totals = listOf(20812L, 20812L, 20813L, 20815L, 20814L).fold(Totals()) { totals, day -> totals.plus(recording(day)) }
        assertEquals(3, totals.activeDays)
        assertEquals(1, totals.streak)
        assertEquals(2, totals.bestStreak)
        assertEquals(20815L, totals.lastActiveDay)
        assertEquals(5, totals.recordings)
    }

    @Test fun `the streak lasts until the end of the next day`() {
        val totals = Totals().plus(recording(20812)).plus(recording(20813))
        assertEquals(2, totals.currentStreak(20812))
        assertEquals(2, totals.currentStreak(20813))
        assertEquals(2, totals.currentStreak(20814))
        assertEquals(0, totals.currentStreak(20815))
        assertEquals(0, Totals().currentStreak(20812))
    }
}
