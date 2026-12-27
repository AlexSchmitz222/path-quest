// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Places are metres east of 48° N, 11° E, times are seconds. */
class AutoStartTest {
    private val start = AutoStart()

    private fun point(x: Double, seconds: Long, accuracy: Float? = 5f) =
        TrackPoint(48.0, 11 + x / (111_195 * 0.6691306), seconds * 1000, accuracy)

    private fun moved(seconds: Long) = start.moved(seconds * 1000)
    private fun check(seconds: Long) = start.check(seconds * 1000)

    /** Trembling by 30 m from [from] until the search is over. */
    private fun tremble(from: Long) {
        for (second in from until from + 5 * MINUTE step 10) {
            assertNull(start.add(point(if (second % 20 == 0L) 0.0 else 30.0, second)))
            assertEquals(StandbyPhase.PROBING, start.phase)
        }
        assertEquals((from + 5 * MINUTE) * 1000, start.nextCheck())
        check(from + 5 * MINUTE)
        assertEquals(StandbyPhase.WAITING, start.phase)
        assertEquals(Long.MAX_VALUE, start.nextCheck())
    }

    /** The sensor is ignored for [minutes] after [from], then it begins a search. */
    private fun assertRests(from: Long, minutes: Long): Long {
        moved(from + minutes * MINUTE - 1)
        assertEquals(StandbyPhase.WAITING, start.phase)
        moved(from + minutes * MINUTE)
        assertEquals(StandbyPhase.PROBING, start.phase)
        return from + minutes * MINUTE
    }

    @Test fun `trembling at one place begins nothing, and the sensor rests longer every time`() {
        var now = 0L
        moved(now)
        for (minutes in listOf(2L, 4, 8, 15, 15)) {
            tremble(now)
            now = assertRests(now + 5 * MINUTE, minutes)
        }
    }

    @Test fun `without any point the search ends after two minutes`() {
        moved(0)
        check(2 * MINUTE - 1)
        assertEquals(StandbyPhase.PROBING, start.phase)
        check(2 * MINUTE)
        assertEquals(StandbyPhase.WAITING, start.phase)
    }

    /** The alarm is not on time. Whoever drives the receiver has to see it and switch it off. */
    @Test fun `a movement ends a search whose time is over, too`() {
        moved(0)
        moved(2 * MINUTE - 1)
        assertEquals(StandbyPhase.PROBING, start.phase)
        moved(2 * MINUTE)
        assertEquals(StandbyPhase.WAITING, start.phase)
        assertRests(2 * MINUTE, 2)
    }

    @Test fun `an inaccurate point is reception but no movement`() {
        moved(0)
        for (second in 10L..100 step 10) assertNull(start.add(point(second * 20.0, second, accuracy = 80f)))
        assertEquals(5 * MINUTE * 1000, start.nextCheck())
    }

    @Test fun `a single outlier begins nothing, not even as the first point`() {
        for (outlier in listOf(0, 1, 5)) {
            start.hold(0)
            check(20 * MINUTE)
            moved(30 * MINUTE)
            for (i in 0..20) assertNull(start.add(point(if (i == outlier) 500.0 else i % 2 * 10.0, 30 * MINUTE + i * 10)))
        }
    }

    @Test fun `who travels 200 metres begins a recording with all points so far`() {
        for ((speed, points) in listOf(1.4 to 18, 14.0 to 5)) {
            val start = AutoStart()
            start.moved(0)
            val given = generateSequence(0L) { it + 10 }.map { point(it * speed, it) }
            val seen = ArrayList<TrackPoint>()
            val found = given.firstNotNullOf { seen += it; start.add(it) }
            assertEquals(seen, found)
            assertEquals(points, found.size)
            assertEquals(StandbyPhase.WAITING, start.phase)
        }
    }

    @Test fun `a real journey ends the long rests`() {
        moved(0)
        tremble(0)
        val now = assertRests(5 * MINUTE, 2)
        for (i in 0..3L) start.add(point(i * 300.0, now + i * 10))
        moved(now + 60)
        assertEquals(StandbyPhase.PROBING, start.phase)
        tremble(now + 60)
        assertRests(now + 60 + 5 * MINUTE, 2)
    }

    @Test fun `points from before the search do not count`() {
        moved(1000)
        assertNull(start.add(point(5000.0, 500)))
        assertEquals((1000 + 2 * MINUTE) * 1000, start.nextCheck())
    }

    @Test fun `after stopping by hand nothing begins until twenty minutes are quiet`() {
        start.hold(0)
        for (now in 5 * MINUTE..120 * MINUTE step 5 * MINUTE) {
            moved(now)
            assertNull(start.add(point(now * 20.0, now)))
            assertEquals(StandbyPhase.HELD, start.phase)
        }
        check(140 * MINUTE - 1)
        assertEquals(StandbyPhase.HELD, start.phase)
        check(140 * MINUTE)
        assertEquals(StandbyPhase.WAITING, start.phase)
        moved(140 * MINUTE)
        assertEquals(StandbyPhase.PROBING, start.phase)
    }

    private companion object {
        const val MINUTE = 60L
    }
}
