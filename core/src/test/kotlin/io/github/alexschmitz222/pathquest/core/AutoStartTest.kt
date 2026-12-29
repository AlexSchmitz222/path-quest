// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Places are metres east of 48° N, 11° E, times are seconds. */
class AutoStartTest {
    private var accuracy = Accuracy.SAVING
    private val start = AutoStart({ accuracy })

    private fun point(x: Double, seconds: Long, accuracy: Float? = 5f) =
        TrackPoint(48.0, 11 + x / (111_195 * 0.6691306), seconds * 1000, accuracy)

    private fun moved(seconds: Long) = start.moved(seconds * 1000)
    private fun check(seconds: Long) = start.check(seconds * 1000)

    /** Trembling by 30 m from [from] until the search is over, three minutes after its first point. */
    private fun tremble(from: Long) {
        for (second in from until from + 3 * MINUTE step 10) {
            assertNull(start.add(point(if (second % 20 == 0L) 0.0 else 30.0, second)))
            assertEquals(StandbyPhase.PROBING, start.phase)
        }
        assertEquals((from + 3 * MINUTE) * 1000, start.nextCheck())
        check(from + 3 * MINUTE)
        assertEquals(StandbyPhase.WAITING, start.phase)
        assertEquals(SearchEnd.NOT_FAR, start.lastSearch)
        assertEquals(Long.MAX_VALUE, start.nextCheck())
    }

    /** The sensor is ignored for [minutes] after [from], then it begins a search. */
    private fun assertRests(from: Long, minutes: Long): Long {
        val end = (from + minutes * MINUTE) * 1000
        assertEquals(end, start.ignoredUntil(from * 1000))
        moved(from + minutes * MINUTE - 1)
        assertEquals(StandbyPhase.WAITING, start.phase)
        assertEquals(end - 1000, start.lastMoved)
        assertNull(start.ignoredUntil(end))
        moved(from + minutes * MINUTE)
        assertEquals(StandbyPhase.PROBING, start.phase)
        return from + minutes * MINUTE
    }

    @Test fun `trembling at one place begins nothing, and the sensor rests longer every time`() {
        var now = 0L
        moved(now)
        for (minutes in listOf(2L, 4, 5, 5)) {
            tremble(now)
            now = assertRests(now + 3 * MINUTE, minutes)
        }
    }

    @Test fun `without any point the search ends after two minutes`() {
        moved(0)
        check(2 * MINUTE - 1)
        assertEquals(StandbyPhase.PROBING, start.phase)
        check(2 * MINUTE)
        assertEquals(StandbyPhase.WAITING, start.phase)
        assertEquals(SearchEnd.NO_RECEPTION, start.lastSearch)
    }

    @Test fun `who keeps moving is looked for longer, but not forever`() {
        for (minute in 0L..3) moved(minute * MINUTE)
        assertEquals(4 * MINUTE * 1000, start.nextCheck())
        start.add(point(0.0, 3 * MINUTE))
        for (minute in 4L..7) moved(minute * MINUTE)
        assertEquals(StandbyPhase.PROBING, start.phase)
        assertEquals(8 * MINUTE * 1000, start.nextCheck())
        moved(8 * MINUTE)
        assertEquals(StandbyPhase.WAITING, start.phase)
    }

    @Test fun `who walks through the house first and leaves then is recorded`() {
        for (second in 0L..180 step 20) moved(second)
        // The first position comes only outside, more than two minutes after the first movement.
        val found = (190L..400 step 10).firstNotNullOf { moved(it); start.add(point((it - 180) * 1.3, it)) }
        assertTrue(found.last().millis!! < 300_000)
    }

    /** Never further than 180 m away: with 200 m needed, such a walk was never recorded. */
    @Test fun `a walk round the block is recorded`() {
        moved(0)
        val found = (30L..400 step 5).firstNotNullOf { second ->
            val angle = second * 1.3 / 90
            start.add(TrackPoint(48 + 90 * sin(angle) / 111_195, 11 + 90 * (1 - cos(angle)) / (111_195 * 0.6691306), second * 1000, 8f))
        }
        assertTrue(found.last().millis!! < 180_000)
    }

    @Test fun `the worse the reception, the further away it has to be`() {
        for ((accuracy, needed) in listOf(5f to 100.0, 25f to 100.0, 40f to 160.0, null to 200.0)) {
            for ((far, begins) in listOf(needed - 5 to false, needed + 5 to true)) {
                val start = AutoStart()
                start.moved(0)
                val points = listOf(0.0, 0.0, far, far).mapIndexed { i, x -> point(x, i * 10L, accuracy) }
                assertEquals(begins, points.mapNotNull(start::add).isNotEmpty(), "$accuracy at $far m")
            }
        }
    }

    /** The alarm is not on time. Whoever drives the receiver has to see it and switch it off. */
    @Test fun `a movement ends a search whose time is over, too`() {
        moved(0)
        moved(2 * MINUTE)
        assertEquals(StandbyPhase.WAITING, start.phase)
        assertRests(2 * MINUTE, 2)
    }

    @Test fun `an inaccurate point is reception but no movement`() {
        moved(0)
        for (second in 10L..100 step 10) assertNull(start.add(point(second * 20.0, second, accuracy = 80f)))
        assertEquals((10 + 3 * MINUTE) * 1000, start.nextCheck())
    }

    @Test fun `a single outlier begins nothing, not even as the first point`() {
        for (outlier in listOf(0, 1, 5)) {
            start.hold(0)
            check(20 * MINUTE)
            moved(30 * MINUTE)
            for (i in 0..15) assertNull(start.add(point(if (i == outlier) 500.0 else i % 2 * 10.0, 30 * MINUTE + i * 10)))
            assertEquals(StandbyPhase.PROBING, start.phase)
        }
    }

    @Test fun `who travels 100 metres begins a recording with all points so far`() {
        for ((speed, points) in listOf(1.4 to 11, 14.0 to 4)) {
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

    @Test fun `on a charger there is no rest, but the break after stopping stays`() {
        moved(0)
        tremble(0)
        assertNull(start.ignoredUntil(4 * MINUTE * 1000, charging = true))
        start.moved(4 * MINUTE * 1000, charging = true)
        assertEquals(StandbyPhase.PROBING, start.phase)
        start.hold(5 * MINUTE * 1000)
        start.moved(6 * MINUTE * 1000, charging = true)
        assertEquals(StandbyPhase.HELD, start.phase)
        assertEquals(25 * MINUTE * 1000, start.ignoredUntil(6 * MINUTE * 1000, charging = true))
    }

    @Test fun `a real journey ends the long rests`() {
        moved(0)
        tremble(0)
        val now = assertRests(3 * MINUTE, 2)
        for (i in 0..3L) start.add(point(i * 300.0, now + i * 10))
        assertNull(start.lastSearch)
        val later = now + 5 * MINUTE
        moved(later)
        assertEquals(StandbyPhase.PROBING, start.phase)
        tremble(later)
        assertRests(later + 3 * MINUTE, 2)
    }

    /** Tells often enough to show that this device tells again while a movement lasts, and ends with a first search in vain. */
    private fun shortMovement(from: Long): Long {
        for (second in from..from + 45 step 15) moved(second)
        assertEquals(StandbyPhase.PROBING, start.phase)
        check(from + 45 + 2 * MINUTE)
        assertEquals(StandbyPhase.WAITING, start.phase)
        return from + 45 + 2 * MINUTE
    }

    @Test fun `after a search in vain only a movement that lasts begins the next one`() {
        val ended = shortMovement(0)
        assertEquals((ended + 10 * MINUTE) * 1000, start.doubtfulUntil(ended * 1000))
        // To the kitchen, after the rest of two minutes.
        val kitchen = ended + 3 * MINUTE
        for (second in kitchen until kitchen + MINUTE step 15) moved(second)
        assertEquals(StandbyPhase.WAITING, start.phase)
        val leaves = kitchen + 3 * MINUTE
        for (second in leaves until leaves + MINUTE step 15) moved(second)
        assertEquals(StandbyPhase.WAITING, start.phase)
        moved(leaves + MINUTE)
        assertEquals(StandbyPhase.PROBING, start.phase)
        assertNull(start.doubtfulUntil((leaves + MINUTE) * 1000))
    }

    @Test fun `the doubt ends by itself, on a charger at once`() {
        val ended = shortMovement(0)
        assertNull(start.doubtfulUntil((ended + MINUTE) * 1000, charging = true))
        assertNull(start.doubtfulUntil((ended + 10 * MINUTE) * 1000))
        moved(ended + 10 * MINUTE)
        assertEquals(StandbyPhase.PROBING, start.phase)
    }

    @Test fun `a movement that began during the rest and goes on begins the next search`() {
        val ended = shortMovement(0)
        for (second in ended + 15 until ended + 2 * MINUTE step 15) moved(second)
        assertEquals(StandbyPhase.WAITING, start.phase)
        moved(ended + 2 * MINUTE)
        assertEquals(StandbyPhase.PROBING, start.phase)
    }

    /** Such a device never tells that a movement lasts: to wait for that would lose every journey. */
    @Test fun `with a sensor that tells once per movement any movement begins a search after the rest`() {
        moved(0)
        check(2 * MINUTE)
        assertNull(start.doubtfulUntil(2 * MINUTE * 1000))
        moved(4 * MINUTE)
        assertEquals(StandbyPhase.PROBING, start.phase)
    }

    @Test fun `balanced waits half as long`() {
        accuracy = Accuracy.BALANCED
        val leaves = shortMovement(0) + 3 * MINUTE
        for (second in leaves until leaves + 30 step 15) moved(second)
        assertEquals(StandbyPhase.WAITING, start.phase)
        moved(leaves + 30)
        assertEquals(StandbyPhase.PROBING, start.phase)
    }

    @Test fun `precise begins with any movement and searches as long as the first time`() {
        accuracy = Accuracy.PRECISE
        val ended = shortMovement(0)
        assertNull(start.doubtfulUntil(ended * 1000))
        moved(ended + 2 * MINUTE)
        assertEquals(StandbyPhase.PROBING, start.phase)
        assertEquals((ended + 4 * MINUTE) * 1000, start.nextCheck())
    }

    @Test fun `another accuracy holds at once`() {
        val ended = shortMovement(0)
        moved(ended + 3 * MINUTE)
        assertEquals(StandbyPhase.WAITING, start.phase)
        accuracy = Accuracy.PRECISE
        assertNull(start.doubtfulUntil((ended + 3 * MINUTE) * 1000))
        moved(ended + 3 * MINUTE + 1)
        assertEquals(StandbyPhase.PROBING, start.phase)
    }

    @Test fun `later searches end soon after the movement`() {
        val ended = shortMovement(0)
        val again = ended + 10 * MINUTE
        moved(again)
        assertEquals((again + 100) * 1000, start.nextCheck())
        assertNull(start.add(point(0.0, again + 10)))
        assertEquals((again + 110) * 1000, start.nextCheck())
    }

    @Test fun `every search is told with its length, whatever ended it`() {
        val told = ArrayList<Long>()
        val start = AutoStart(searched = told::add)
        start.moved(0)
        start.check(2 * MINUTE * 1000)
        start.moved(5 * MINUTE * 1000)
        for (i in 0..3) start.add(point(i * 300.0, 5 * MINUTE + i * 10))
        start.moved(10 * MINUTE * 1000)
        start.stop(11 * MINUTE * 1000)
        start.stop(12 * MINUTE * 1000)
        start.moved(20 * MINUTE * 1000)
        start.hold(21 * MINUTE * 1000)
        assertEquals(listOf(120_000L, 30_000, 60_000, 60_000), told)
    }

    @Test fun `points from before the search do not count`() {
        moved(1000)
        assertNull(start.add(point(5000.0, 500)))
        assertEquals((1000 + 2 * MINUTE) * 1000, start.nextCheck())
    }

    /** Who carries the phone moves it all day: a break that every movement makes longer would never end. */
    @Test fun `after stopping by hand nothing begins for twenty minutes, however much somebody moves`() {
        start.hold(0)
        for (now in MINUTE until 20 * MINUTE step MINUTE) {
            moved(now)
            assertNull(start.add(point(now * 20.0, now)))
            assertEquals(StandbyPhase.HELD, start.phase)
            assertEquals(20 * MINUTE * 1000, start.ignoredUntil(now * 1000))
        }
        moved(20 * MINUTE)
        assertEquals(StandbyPhase.PROBING, start.phase)
        assertNull(start.ignoredUntil(20 * MINUTE * 1000))
    }

    private companion object {
        const val MINUTE = 60L
    }
}
