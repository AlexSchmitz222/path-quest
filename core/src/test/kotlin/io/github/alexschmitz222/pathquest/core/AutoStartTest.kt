// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

/** Places are metres east of 48° N, 11° E, times are seconds, speeds metres per second. */
class AutoStartTest {
    private val told = ArrayList<Long>()
    private var lastSearch: SearchEnd? = null
    private val start = AutoStart(told::add) { lastSearch = it }

    /** The time of the next position. */
    private var now = 0L

    private fun point(x: Double, seconds: Long, accuracy: Float? = 5f, north: Double = 0.0) =
        TrackPoint(48 + north / 111_195, 11 + x / (111_195 * 0.6691306), seconds * 1000, accuracy)

    private fun moved(seconds: Long) = start.moved(seconds * 1000)
    private fun check(seconds: Long) = start.check(seconds * 1000)
    private fun sign(kind: LeavingSign, seconds: Long) = start.sign(kind, seconds * 1000)
    private fun wifi(connected: Boolean, seconds: Long) = start.wifi(connected, seconds * 1000)

    /** One position a second, [count] of them, from [x] on. */
    private fun go(x: Double, speed: Double, count: Int, accuracy: Float? = 5f, measured: Boolean = true): List<TrackPoint>? {
        for (i in 0 until count) {
            val point = point(x + i * speed, now++, accuracy)
            start.add(point, speed.toFloat().takeIf { measured })?.let { return it }
        }
        return null
    }

    private fun assertSearching() = assertEquals(StandbyPhase.PROBING, start.phase)
    private fun assertWaiting() = assertEquals(StandbyPhase.WAITING, start.phase)

    /** The search that runs has [seconds] left if nothing else happens. */
    private fun assertEndsAt(seconds: Long) {
        check(seconds - 1)
        assertSearching()
        check(seconds)
        assertWaiting()
    }

    /** Nothing begins before [until], and a movement then does. */
    private fun assertPause(until: Long) {
        assertEquals(until * 1000, start.pausedUntil(until * 1000 - 1))
        assertNull(start.pausedUntil(until * 1000))
        moved(until)
        assertSearching()
    }

    /** From now on the sensor is known to tell again and again, and the phone rests at 0 m. Ends after a pause. */
    private fun atHome(): Long {
        start.rested(point(0.0, 0))
        for (second in 0L..30 step 10) moved(second)
        now = 31
        assertNull(go(0.0, 0.0, 3))
        assertWaiting()
        now = HOME
        return HOME
    }

    // What ends a search in vain.

    @Test fun `a search ends as soon as the phone is seen at the old place, and rests for 40 seconds`() {
        start.rested(point(0.0, 0))
        moved(0)
        now = 5
        assertNull(go(3.0, 0.2, 2))
        assertSearching()
        assertNull(go(3.0, 0.2, 1))
        assertWaiting()
        assertEquals(SearchEnd.NOT_TRAVELLING, lastSearch)
        assertPause(7 + 40)
    }

    @Test fun `without any position a search ends 35 seconds after the last movement`() {
        atHome()
        moved(HOME)
        assertEndsAt(HOME + 35)
        assertEquals(SearchEnd.NO_RECEPTION, lastSearch)
    }

    @Test fun `who walks through the house first is looked for longer, but not forever`() {
        atHome()
        for (second in 0L..80 step 10) moved(HOME + second)
        assertEndsAt(HOME + 90)
    }

    @Test fun `positions that are too inaccurate are no reception`() {
        atHome()
        moved(HOME)
        for (second in 1L..34) assertNull(start.add(point(second * 20.0, HOME + second, accuracy = 51f), 20f))
        assertEndsAt(HOME + 35)
        assertEquals(SearchEnd.NO_RECEPTION, lastSearch)
    }

    @Test fun `who moves near the old place is looked at for three minutes`() {
        atHome()
        moved(HOME)
        for (i in 0 until 179) assertNull(go(if (i % 2 == 0) 20.0 else 30.0, 1.2, 1))
        assertEndsAt(HOME + 180)
        assertEquals(SearchEnd.NOT_TRAVELLING, lastSearch)
    }

    /** The car waits in the street, and somebody has to sit down first: up to 0.1.3 such a journey was found much too late. */
    @Test fun `a search goes on while somebody sits in the car`() {
        atHome()
        moved(HOME)
        assertNull(go(0.0, 0.0, 2))
        assertNull(go(1.0, 1.3, 46))
        assertNull(go(60.0, 0.0, 85))
        assertSearching()
        val found = assertNotNull(go(60.0, 5.0, 10))
        // The way to the car belongs to the journey, the time at home does not.
        assertEquals(HOME + 1, found.first().millis!! / 1000)
        assertTrue(found.zipWithNext().all { (a, b) -> b.millis!! - a.millis!! >= 5000 || b === found.last() })
    }

    @Test fun `who sits still elsewhere is looked at for 90 seconds, and then rests there`() {
        atHome()
        moved(HOME)
        assertNull(go(60.0, 0.0, 90))
        assertEndsAt(HOME + 90)
        now = HOME + 90 + 40
        moved(now)
        assertNull(go(60.0, 0.0, 3))
        assertWaiting()
    }

    /** If every search moved the place, nobody would ever be far enough from it. */
    @Test fun `the place does not creep along with somebody who walks away`() {
        atHome()
        moved(HOME)
        assertNull(go(5.0, 1.3, 15))
        assertNull(go(25.0, 0.1, 3))
        assertWaiting()
        now = HOME + 60
        moved(now)
        val found = assertNotNull(go(25.0, 1.3, 100))
        assertTrue(Geo.distance(point(0.0, 0), found.last()) < 125)
    }

    /** The alarm is not on time. Whoever drives the receiver has to see it and switch it off. */
    @Test fun `a movement ends a search whose time is over, too`() {
        atHome()
        moved(HOME)
        moved(HOME + 35)
        assertWaiting()
        assertPause(HOME + 35 + 40)
    }

    @Test fun `points from before the search do not count`() {
        moved(1000)
        assertNull(start.add(point(5000.0, 500), 30f))
        assertNull(start.add(point(5030.0, 501), 30f))
        assertEquals((1000 + 35) * 1000L, start.nextCheck())
    }

    // The pause after it.

    @Test fun `a movement that goes on at the end of the pause begins the next search`() {
        val ended = atHome() - 67
        assertEquals(33, ended)
        moved(ended + 39)
        assertEquals((ended + 40) * 1000, start.nextCheck())
        check(ended + 40)
        assertSearching()
    }

    @Test fun `a movement that is over by then does not`() {
        val ended = atHome() - 67
        // In a pause of 90 seconds.
        repeat(5) {
            moved(now)
            now += 35
            check(now)
            now += 40
        }
        assertTrue(ended < now)
        val pause = start.pausedUntil(now * 1000)!! / 1000
        moved(pause - 46)
        assertEquals(Long.MAX_VALUE, start.nextCheck())
        moved(pause - 45)
        assertEquals(pause * 1000, start.nextCheck())
    }

    /** Such a device never tells that a movement lasts. */
    @Test fun `a sensor that tells once gets one more search after the pause, but not a third`() {
        moved(0)
        check(35)
        assertEquals(75_000, start.nextCheck())
        check(75)
        assertSearching()
        check(75 + 35)
        assertWaiting()
        assertEquals(Long.MAX_VALUE, start.nextCheck())
    }

    @Test fun `in the same Wi-Fi the pause grows, and another connection ends it`() {
        atHome()
        wifi(true, HOME)
        for (seconds in listOf(40L, 120, 300, 900, 900)) {
            moved(now)
            assertNull(go(0.0, 0.0, 3))
            assertEquals((now - 1 + seconds) * 1000, start.pausedUntil(now * 1000))
            now += seconds
        }
        moved(now)
        assertNull(go(0.0, 0.0, 3))
        wifi(true, now)
        assertNull(start.pausedUntil(now * 1000))
        moved(now)
        assertNull(go(0.0, 0.0, 3))
        assertPause(now - 1 + 40)
    }

    @Test fun `without reception and Wi-Fi the pause gets longer after five searches`() {
        for (seconds in listOf(40L, 40, 40, 40, 90, 90)) {
            for (second in 0L..20 step 10) moved(now + second)
            now += 20 + 35
            check(now)
            assertEquals((now + seconds) * 1000, start.pausedUntil(now * 1000))
            now += seconds
        }
    }

    @Test fun `on a charger the pause stays short, but not the break after stopping`() {
        atHome()
        start.charging = true
        wifi(true, HOME)
        repeat(5) {
            moved(now)
            assertNull(go(0.0, 0.0, 3))
            assertEquals((now - 1 + 40) * 1000, start.pausedUntil(now * 1000))
            now += 40
        }
        start.hold(now * 1000)
        assertEquals((now + 20 * 60) * 1000, start.pausedUntil(now * 1000))
    }

    // Signs of leaving.

    @Test fun `a sign begins a search in the middle of the pause`() {
        for (kind in LeavingSign.entries) {
            val start = AutoStart()
            start.moved(0)
            start.check(35_000)
            assertNotNull(start.pausedUntil(40_000))
            start.sign(kind, 40_000)
            assertEquals(StandbyPhase.PROBING, start.phase, "$kind")
        }
    }

    @Test fun `after a sign a search lasts 90 seconds, also at the old place`() {
        atHome()
        sign(LeavingSign.AUDIO, HOME)
        assertNull(go(0.0, 0.0, 60))
        moved(HOME + 60)
        assertNull(go(0.0, 0.0, 85))
        assertEndsAt(HOME + 60 + 90)
    }

    @Test fun `a sign during a search gives it more time`() {
        atHome()
        moved(HOME)
        assertNull(go(60.0, 0.0, 85))
        sign(LeavingSign.AUDIO, HOME + 85)
        assertEndsAt(HOME + 85 + 90)
    }

    @Test fun `a sign alone waits a minute for a position, one after a movement three`() {
        sign(LeavingSign.WIFI_LOST, 0)
        assertEndsAt(60)
        val later = 60L * 60
        moved(later)
        check(later + 35)
        sign(LeavingSign.CHARGER, later + 35)
        // The search before was in vain, but it was not begun by a sign.
        assertEndsAt(later + 35 + 180)
    }

    @Test fun `a plug that loses contact again and again does not search longer than three minutes`() {
        for (second in 0L..600 step 20) sign(LeavingSign.CHARGER, second)
        assertTrue(told.isNotEmpty() && told.all { it <= 180_000 }, "$told")
    }

    @Test fun `headphones and charger at home are no departure without a movement`() {
        atHome()
        wifi(true, HOME)
        val later = HOME + 60 * 60
        sign(LeavingSign.AUDIO, later)
        sign(LeavingSign.CHARGER, later)
        assertWaiting()
        sign(LeavingSign.WIFI_LOST, later)
        assertSearching()
    }

    @Test fun `signs that come again and again rest longer and longer`() {
        var at = 0L
        for (minutes in listOf(10L, 20, 40, 80, 120, 120)) {
            sign(LeavingSign.WIFI_LOST, at)
            check(at + 60)
            assertWaiting()
            sign(LeavingSign.WIFI_LOST, at + 60 + minutes * 60 - 1)
            assertWaiting()
            at += 60 + minutes * 60
        }
        moved(at)
        check(at + 35)
        at += 3600
        sign(LeavingSign.WIFI_LOST, at)
        check(at + 60)
        sign(LeavingSign.WIFI_LOST, at + 60 + 600)
        assertSearching()
    }

    @Test fun `while signs rest, one that follows a movement counts like a movement`() {
        val later = atHome() + 3600
        sign(LeavingSign.WIFI_LOST, later)
        check(later + 60)
        sign(LeavingSign.AUDIO, later + 200)
        assertWaiting()
        moved(later + 300)
        check(later + 335)
        assertEquals(Long.MAX_VALUE, start.nextCheck())
        sign(LeavingSign.AUDIO, later + 336)
        assertEquals((later + 335 + 40) * 1000, start.nextCheck())
    }

    @Test fun `a Wi-Fi that is back ends the search at the old place`() {
        atHome()
        wifi(true, HOME)
        wifi(false, HOME + 60)
        sign(LeavingSign.WIFI_LOST, HOME + 60)
        now = HOME + 61
        assertNull(go(0.0, 0.0, 10))
        assertSearching()
        wifi(true, now)
        assertNull(go(0.0, 0.0, 1))
        assertWaiting()
    }

    // What begins a recording.

    @Test fun `two fast positions that really get on begin a recording`() {
        for ((speed, positions) in listOf(3.1 to 6, 6.0 to 4, 14.0 to 3, 30.0 to 2)) {
            val start = AutoStart(inVain = { fail("the search was not in vain") })
            start.rested(point(0.0, 0))
            start.moved(0)
            val given = (0L..20).map { point(20 + it * speed, it) }
            val found = given.firstNotNullOf { start.add(it, speed.toFloat()) }
            assertEquals(positions, given.indexOf(found.last()) + 1, "$speed m/s")
            assertEquals(StandbyPhase.WAITING, start.phase)
            assertNull(start.startedBy)
        }
    }

    @Test fun `a recording knows the sign that came before it`() {
        for ((kind, after) in listOf(LeavingSign.AUDIO to 0L, LeavingSign.CHARGER to 1L)) {
            val start = AutoStart()
            start.rested(point(0.0, 0))
            // Also one that comes while the movement is being looked at.
            if (after > 0) start.moved(0)
            start.sign(kind, after * 1000)
            assertNotNull((after..20L).firstNotNullOfOrNull { start.add(point(20 + it * 14.0, it), 14f) })
            assertEquals(kind, start.startedBy)
            // The next one begins without.
            start.moved(3_600_000)
            assertNotNull((3600L..3620L).firstNotNullOfOrNull { start.add(point(9000 + it * 14.0, it), 14f) })
            assertNull(start.startedBy)
        }
    }

    @Test fun `a high speed alone begins nothing`() {
        atHome()
        moved(HOME)
        // It does not get on, it is still at the old place, or the reception is bad.
        for (i in 0 until 30) assertNull(start.add(point(60.0 + i % 2, now++), 9f))
        for (i in 0 until 4) assertNull(start.add(point(-20.0 + i * 5, now++), 5f))
        for (i in 0 until 5) assertNull(start.add(point(60.0 + i * 9, now++, accuracy = 31f), 9f))
        assertSearching()
    }

    @Test fun `a walk begins a recording 100 metres away from the old place`() {
        atHome()
        moved(HOME)
        val found = assertNotNull(go(0.0, 1.3, 180))
        val meters = Geo.distance(found.first(), found.last())
        assertTrue(meters in 100.0..125.0, "$meters m")
        assertEquals(HOME, found.first().millis!! / 1000)
    }

    /** Never further than 180 m away: with 200 m needed, such a walk was never recorded. */
    @Test fun `a walk round the block is recorded`() {
        start.rested(point(0.0, 0))
        moved(0)
        val found = (30L..180).firstNotNullOf { second ->
            val angle = second * 1.3 / 90
            start.add(point(90 * (1 - cos(angle)), second, 8f, north = 90 * sin(angle)), 1.3f)
        }
        assertTrue(found.last().millis!! < 180_000)
    }

    @Test fun `the worse the reception, the further away a walk has to be`() {
        for ((accuracy, needed) in listOf(5f to 100.0, 25f to 100.0, 40f to 160.0, null to 200.0)) {
            for ((far, begins) in listOf(needed - 25 to false, needed + 1 to true)) {
                val start = AutoStart()
                start.rested(point(0.0, 0))
                start.moved(0)
                val found = (0L..15).mapNotNull { start.add(point(far + it * 1.3, it, accuracy), 1.3f) }
                assertEquals(begins, found.isNotEmpty(), "$accuracy at $far m")
            }
        }
    }

    @Test fun `positions that jump begin nothing`() {
        atHome()
        moved(HOME)
        // Never for 15 seconds in a row, and the speed says nothing.
        for (i in 0 until 170) {
            val jump = if (i % 15 == 0) 10.0 else 300.0
            assertNull(start.add(point(jump + i % 7 * 5, now++, 20f), if (i % 5 == 0) 1.5f else 1f))
        }
        assertSearching()
    }

    @Test fun `who stands still far away travels no more`() {
        atHome()
        moved(HOME)
        assertNull(go(400.0, 0.0, 89))
        assertSearching()
    }

    @Test fun `without a speed the positions have to tell it`() {
        atHome()
        moved(HOME)
        assertNull(go(0.0, 0.0, 17, measured = false))
        assertSearching()
        assertNull(go(0.0, 0.0, 1, measured = false))
        assertWaiting()
        now = HOME + 200
        moved(now)
        val began = now
        assertNotNull(go(0.0, 13.0, 60, measured = false))
        assertTrue(now - began in 15..30, "after ${now - began} s")
    }

    @Test fun `if nobody knows the place, the first positions tell it`() {
        moved(0)
        assertNull(go(500.0, 1.3, 70))
        assertSearching()
        val found = assertNotNull(go(500.0 + 70 * 1.3, 1.3, 40))
        assertEquals(0, found.first().millis!! / 1000)
    }

    // The way from the old place, if the search began too late to see it.

    /** By sensor or sign, [away] metres from the old place and [speed] fast. */
    private fun startsAway(away: Double, speed: Double): List<TrackPoint> {
        start.rested(point(0.0, 0))
        moved(HOME)
        now = HOME + 5
        return assertNotNull(go(away, speed, 60))
    }

    @Test fun `a recording that begins late gets the way from the old place`() {
        val found = startsAway(400.0, 10.0)
        assertEquals(0.0, Geo.distance(point(0.0, 0), found[0]), 0.1)
        assertEquals((HOME + 5 - 40).toDouble(), found[0].millis!! / 1000.0, 0.1)
        assertEquals(400.0, Geo.distance(found[0], found[1]), 0.1)
        assertEquals(HOME + 5, found[1].millis!! / 1000)
    }

    @Test fun `the slower somebody is, the nearer the old place has to be`() {
        for ((speed, reach) in listOf(10.0 to 500.0, 5.0 to 250.0, 1.4 to 150.0)) {
            for (away in listOf(reach - 10, reach + 10)) {
                val fresh = AutoStartTest()
                val begins = Geo.distance(point(0.0, 0), fresh.startsAway(away, speed).first())
                assertEquals(if (away < reach) 0.0 else away, begins, 0.1, "$away m away at $speed m/s")
            }
        }
    }

    @Test fun `who stands at a kerb when the recording begins did not leave long ago`() {
        start.rested(point(0.0, 0))
        moved(100)
        now = 101
        assertNull(go(105.0, 1.3, 14))
        val begun = assertNotNull(go(123.2, 0.0, 5))
        // 105 metres on foot.
        assertEquals(0.0, Geo.distance(point(0.0, 0), begun.first()), 0.1)
        assertTrue(begun.first().millis!! >= -40_000, "left at ${begun.first().millis}")
    }

    @Test fun `nothing is added if the search saw somebody leave, or nobody knows the place`() {
        start.rested(point(0.0, 0))
        moved(HOME)
        now = HOME + 5
        assertNull(go(0.0, 0.0, 2))
        assertEquals(HOME + 6, assertNotNull(go(2.0, 10.0, 60)).first().millis!! / 1000)
        // Stopping by hand forgets it.
        start.hold(now * 1000)
        now += 3600
        moved(now)
        val began = now
        assertEquals(began, assertNotNull(go(400.0, 10.0, 60)).first().millis!! / 1000)
    }

    @Test fun `after a recording nothing is left of the pauses`() {
        atHome()
        wifi(true, HOME)
        repeat(4) {
            moved(now)
            assertNull(go(0.0, 0.0, 3))
            now = start.pausedUntil(now * 1000)!! / 1000
        }
        sign(LeavingSign.WIFI_LOST, now)
        assertNotNull(go(40.0, 10.0, 10))
        assertNull(start.pausedUntil(now * 1000))
        start.rested(point(9000.0, now))
        now += 3600
        moved(now)
        assertNull(go(9000.0, 0.0, 3))
        assertPause(now - 1 + 40)
    }

    // The rest.

    /** The service has to notice it: the time and the positions of the first one say nothing about the second. */
    @Test fun `a sign when a search is over begins another one`() {
        moved(0)
        assertEquals(0, start.since)
        sign(LeavingSign.WIFI_LOST, 35)
        assertSearching()
        assertEquals(35_000, start.since)
    }

    /** Who carries the phone moves it all day: a break that every movement makes longer would never end. */
    @Test fun `after stopping by hand nothing begins for twenty minutes, however much somebody moves`() {
        start.hold(0)
        for (minute in 1L until 20) {
            moved(minute * 60)
            sign(LeavingSign.AUDIO, minute * 60)
            assertNull(start.add(point(minute * 900.0, minute * 60), 15f))
            assertEquals(StandbyPhase.HELD, start.phase)
            assertEquals(20 * 60_000L, start.pausedUntil(minute * 60_000))
        }
        assertEquals(20 * 60_000L, start.nextCheck())
        moved(20 * 60)
        assertSearching()
    }

    @Test fun `every search is told with its length, whatever ended it`() {
        moved(0)
        check(35)
        moved(100)
        now = 100
        assertNotNull(go(500.0, 20.0, 10))
        moved(200)
        start.stop(210_000)
        start.stop(220_000)
        moved(300)
        start.hold(320_000)
        assertEquals(listOf(35_000L, 1_000, 10_000, 20_000), told)
    }

    @Test fun `in a simulated world recordings begin soon, hardly ever by mistake, and the receiver runs little`() {
        for ((case, starts) in Departures.measureAll(runs = 1000, seed = 42)) with(starts) {
            assertTrue(seconds.within(0.9) <= case.limit.seconds, "${case.name}: ${seconds.within(0.9)} s")
            assertTrue(receiverMinutes <= case.limit.receiverMinutes, "${case.name}: $receiverMinutes min/h")
            assertTrue(falseStarts <= 0.01, "${case.name}: $falseStarts by mistake")
            assertTrue(missed <= case.limit.missed, "${case.name}: $missed missed")
        }
    }

    private companion object {
        const val HOME = 100L
    }
}
