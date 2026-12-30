// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Places are metres east of 48° N, 11° E, times are seconds. */
class RecorderTest {
    private fun recorder(movement: Movement = Movement.WALK, canWake: Boolean = true) =
        Recorder(movement, ZoneOffset.UTC, canWake)

    private fun point(x: Double, seconds: Long, accuracy: Float = 5f) =
        TrackPoint(48.0, 11 + x / (111_195 * 0.6691306), seconds * 1000, accuracy)

    /** One point every [step] seconds, [speed] metres per second east of [x]. */
    private fun Recorder.drive(
        from: Long, to: Long, x: Double = 0.0, speed: Double = 1.4, step: Long = 10,
    ): List<Block> = (from..to step step).mapNotNull { add(point(x + (it - from) * speed, it)) }

    /** Standing at [x], jumping by [jitter] metres to both sides. */
    private fun Recorder.stand(from: Long, to: Long, x: Double = 0.0, jitter: Double = 15.0, step: Long = 10): List<Block> =
        (from..to step step).mapNotNull { add(point(x + if (it / step % 2 == 0L) jitter else -jitter, it)) }

    private fun assertNear(expected: Double, actual: Double, share: Double) =
        assertTrue(abs(expected - actual) <= expected * share, "$actual instead of $expected")

    private fun Block.times() = segments.map { segment -> segment.map { it.millis!! / 1000 } }

    @Test fun `a steady drive makes blocks that overlap by a minute`() {
        val recorder = recorder(Movement.CAR)
        val blocks = recorder.drive(0, 660, speed = 10.0)
        assertEquals(2, blocks.size)
        assertEquals(300_000, blocks[0].last)
        assertEquals(240, blocks[1].times().single().first())
        assertEquals((480L..660 step 10).toList(), recorder.finish()!!.times().single())
        assertNear(6600.0, recorder.meters, 0.001)
        assertEquals(660, recorder.seconds)
    }

    @Test fun `standing still for two minutes is resting`() {
        val recorder = recorder()
        recorder.stand(0, 110, jitter = 7.5)
        assertEquals(RecordingPhase.RUNNING, recorder.phase)
        assertTrue(recorder.speed != null)
        recorder.stand(120, 130, jitter = 7.5)
        assertEquals(RecordingPhase.RESTING, recorder.phase)
        assertNull(recorder.speed)
    }

    @Test fun `standing still for twenty minutes is a pause, if a sensor can end it`() {
        for ((canWake, late) in listOf(true to RecordingPhase.PAUSED, false to RecordingPhase.RESTING)) {
            val recorder = recorder(canWake = canWake)
            recorder.stand(0, 19 * 60, jitter = 7.5)
            assertEquals(RecordingPhase.RESTING, recorder.phase)
            recorder.stand(19 * 60 + 10, 21 * 60, jitter = 7.5)
            assertEquals(late, recorder.phase)
        }
    }

    @Test fun `resting points are left out but the last one before going on`() {
        val recorder = recorder(canWake = false)
        val blocks = recorder.drive(0, 300).toMutableList()
        blocks += recorder.stand(310, 420, x = 420.0, jitter = 0.0)
        blocks += recorder.stand(430, 1800, x = 420.0)
        blocks += recorder.drive(1810, 2110, x = 480.0)
        recorder.finish()?.let(blocks::add)
        val resting = blocks.flatMap { it.segments.flatten() }.map { it.millis!! / 1000 }.filter { it in 430..1800 }.distinct()
        assertEquals(listOf(1800L), resting)
        // 420 m to the café, then 420 m after it and the few metres from its door.
        assertNear(420.0 + 420.0 + 45.0, recorder.meters, 0.01)
    }

    @Test fun `after a pause the old place belongs to the way on`() {
        val recorder = recorder(Movement.CAR)
        recorder.drive(0, 100, speed = 2.0)
        recorder.stand(110, 1310, x = 200.0, jitter = 5.0)
        assertEquals(RecordingPhase.PAUSED, recorder.phase)
        recorder.moved(2000_000)
        assertEquals(RecordingPhase.RUNNING, recorder.phase)
        recorder.add(point(400.0, 2040))
        val last = recorder.finish()!!.segments.last()
        assertEquals(listOf(2000L, 2040L), last.map { it.millis!! / 1000 })
        assertNear(200.0, Geo.distance(last[0], last[1]), 0.05)
    }

    @Test fun `a tunnel without reception is no standstill`() {
        val recorder = recorder(Movement.TRAIN)
        recorder.drive(0, 120, speed = 15.0)
        recorder.check(480_000)
        assertEquals(RecordingPhase.RUNNING, recorder.phase)
        val block = recorder.add(point(120 * 15.0 + 720 * 15.0, 840))!!
        assertEquals(listOf((0L..120 step 10).toList() + 840), block.times())
    }

    @Test fun `a tunnel at the end of a block stays in one segment too`() {
        val recorder = recorder(Movement.TRAIN)
        assertEquals(1, recorder.drive(0, 300, speed = 15.0).size)
        val block = recorder.add(point(300 * 15.0 + 720 * 15.0, 1020))!!
        assertEquals(listOf((240L..300 step 10).toList() + 1020), block.times())
    }

    @Test fun `half an hour without a point is a pause, two hours without movement the end`() {
        val silent = recorder()
        silent.drive(0, 60)
        silent.check(60_000 + 29 * 60_000L)
        assertEquals(RecordingPhase.RUNNING, silent.phase)
        silent.check(60_000 + 31 * 60_000L)
        assertEquals(RecordingPhase.PAUSED, silent.phase)
        silent.check(60_000 + 121 * 60_000L)
        assertEquals(RecordingPhase.ENDED, silent.phase)

        for (canWake in listOf(true, false)) {
            val heard = recorder(canWake = canWake)
            heard.stand(0, 119 * 60, jitter = 7.5, step = 60)
            heard.check(119 * 60_000L)
            assertEquals(if (canWake) RecordingPhase.PAUSED else RecordingPhase.RESTING, heard.phase)
            heard.check(121 * 60_000L)
            assertEquals(RecordingPhase.ENDED, heard.phase)
            assertNull(heard.add(point(500.0, 122 * 60)))
            assertEquals(RecordingPhase.ENDED, heard.phase)
        }
    }

    /** Without road data. */
    private fun automatic(canWake: Boolean = true) =
        Recorder(null, ZoneOffset.UTC, canWake, MovementGuess { _, segments -> Fit(0.0, 0, segments.sumOf { it.size }) })

    @Test fun `an automatic recording ends after twenty minutes of standing still`() {
        for (canWake in listOf(true, false)) {
            val recorder = automatic(canWake)
            recorder.stand(0, 19 * 60, jitter = 7.5)
            assertEquals(RecordingPhase.RESTING, recorder.phase)
            recorder.stand(19 * 60 + 10, 21 * 60, jitter = 7.5)
            assertEquals(RecordingPhase.ENDED, recorder.phase)
        }
    }

    @Test fun `an automatic recording ends after half an hour without a point, but not in a tunnel`() {
        val recorder = automatic()
        recorder.drive(0, 60, speed = 15.0)
        recorder.check(60_000 + 12 * 60_000L)
        assertEquals(RecordingPhase.RUNNING, recorder.phase)
        recorder.add(point(60 * 15.0 + 720 * 15.0, 780))
        assertEquals(RecordingPhase.RUNNING, recorder.phase)
        assertEquals(780_000 + 30 * 60_000L, recorder.nextCheck())
        recorder.check(780_000 + 29 * 60_000L)
        assertEquals(RecordingPhase.RUNNING, recorder.phase)
        recorder.check(780_000 + 30 * 60_000L)
        assertEquals(RecordingPhase.ENDED, recorder.phase)
    }

    @Test fun `the recorder knows where the phone rests, also after the end`() {
        val recorder = automatic()
        assertNull(recorder.restingPlace)
        recorder.drive(0, 60, speed = 15.0)
        assertEquals(point(900.0, 60), recorder.restingPlace)
        recorder.stand(70, 21 * 60 + 10, x = 1000.0, jitter = 7.5)
        assertEquals(RecordingPhase.ENDED, recorder.phase)
        recorder.finish()
        assertTrue(Geo.distance(point(1000.0, 0), recorder.restingPlace!!) < 10)
    }

    @Test fun `without reception the last position counts as the resting place`() {
        val recorder = automatic()
        recorder.drive(0, 400, speed = 15.0)
        recorder.add(point(9000.0, 410, accuracy = 80f))
        recorder.check(410_000 + 30 * 60_000L)
        assertEquals(RecordingPhase.ENDED, recorder.phase)
        assertEquals(point(6000.0, 400), recorder.restingPlace)
    }

    @Test fun `the motion sensor does not prolong an automatic recording`() {
        val recorder = automatic()
        recorder.stand(0, 15 * 60, jitter = 7.5)
        recorder.moved(15 * 60_000L)
        recorder.stand(15 * 60 + 10, 21 * 60, jitter = 7.5)
        assertEquals(RecordingPhase.ENDED, recorder.phase)
    }

    @Test fun `an automatic recording follows the movement and counts every metre once`() {
        val recorder = automatic()
        recorder.drive(0, 400)
        assertEquals(Movement.WALK, recorder.movement)
        recorder.drive(410, 1200, x = 560.0 + 15 * 10, speed = 15.0)
        assertEquals(Movement.CAR, recorder.movement)
        recorder.finish()
        assertNear(560.0 + 800 * 15, recorder.meters, 0.01)
        assertEquals(1200, recorder.seconds)
        assertEquals(Movement.CAR, recorder.mainMovement)
        assertNear(recorder.meters, recorder.metersBy.values.sum(), 0.001)
        assertTrue(recorder.metersBy.getValue(Movement.WALK) in 400.0..600.0)
    }

    @Test fun `without a sensor missing reception never switches the receiver off`() {
        val recorder = recorder(canWake = false)
        recorder.drive(0, 60)
        recorder.check(60_000 + 31 * 60_000L)
        assertEquals(RecordingPhase.RUNNING, recorder.phase)
        assertEquals(60_000 + 120 * 60_000L, recorder.nextCheck())
    }

    @Test fun `very slow walking loses hardly a metre`() {
        val recorder = recorder()
        recorder.drive(0, 1200, speed = 1 / 3.6, step = 5)
        assertTrue(recorder.phase == RecordingPhase.RUNNING || recorder.phase == RecordingPhase.RESTING)
        recorder.finish()
        assertNear(1200 / 3.6, recorder.meters, 0.05)
    }

    @Test fun `inaccurate points are reception but neither movement nor part of a block`() {
        val recorder = recorder()
        recorder.drive(0, 60)
        for (seconds in 120L..2400 step 60) recorder.add(point(1000.0 + seconds, seconds, accuracy = 80f))
        recorder.check(2400_000)
        assertEquals(RecordingPhase.RUNNING, recorder.phase)
        assertEquals(7, recorder.points.size)
        // The anchor is still the one of the sixth point: two hours from there.
        assertTrue(recorder.nextCheck() <= 60_000 + 120 * 60_000L)
    }

    @Test fun `inaccurate points around the old place agree with standing still`() {
        val recorder = recorder()
        recorder.drive(0, 60)
        recorder.stand(70, 90, x = 84.0, jitter = 5.0)
        fun indoors(from: Long, to: Long) {
            for (seconds in from..to step 10) {
                recorder.add(point(84.0 + if (seconds % 20 == 0L) 50 else -50, seconds, accuracy = 65f))
            }
        }
        indoors(100, 170)
        assertEquals(RecordingPhase.RUNNING, recorder.phase)
        indoors(180, 200)
        assertEquals(RecordingPhase.RESTING, recorder.phase)
        indoors(210, 60 + 20 * 60)
        assertEquals(RecordingPhase.PAUSED, recorder.phase)
        // None of them is part of the way, but it goes on from the last good place.
        recorder.moved(3000_000)
        recorder.add(point(200.0, 3030))
        val last = recorder.finish()!!.segments.last()
        assertEquals(listOf(3000L, 3030L), last.map { it.millis!! / 1000 })
        assertTrue(Geo.distance(last[0], last[1]) in 105.0..125.0)
    }

    @Test fun `a very inaccurate point does not agree with anything`() {
        val recorder = recorder()
        recorder.drive(0, 60)
        for (seconds in 120L..1800 step 60) recorder.add(point(84.0, seconds, accuracy = 300f))
        assertEquals(RecordingPhase.RUNNING, recorder.phase)
    }

    @Test fun `woken without reception the receiver goes off after five minutes`() {
        val recorder = recorder()
        recorder.drive(0, 60)
        recorder.check(1860_000)
        assertEquals(RecordingPhase.PAUSED, recorder.phase)
        recorder.moved(2000_000)
        assertEquals(2300_000, recorder.nextCheck())
        recorder.check(2299_000)
        assertEquals(RecordingPhase.RUNNING, recorder.phase)
        recorder.check(2300_000)
        assertEquals(RecordingPhase.PAUSED, recorder.phase)
        // With a position it is a journey again, which may have a long tunnel.
        recorder.moved(2400_000)
        recorder.add(point(900.0, 2410))
        assertEquals(2410_000 + 30 * 60_000L, recorder.nextCheck())
    }

    @Test fun `a few steps at home do not keep a forgotten recording alive`() {
        val recorder = recorder()
        recorder.drive(0, 60)
        for (minutes in 40L..110 step 35) {
            recorder.check(minutes * 60_000 - 1)
            assertEquals(RecordingPhase.PAUSED, recorder.phase)
            recorder.moved(minutes * 60_000)
        }
        recorder.check(60_000 + 120 * 60_000L)
        assertEquals(RecordingPhase.ENDED, recorder.phase)
    }

    @Test fun `if the sensor fails the pause becomes a rest`() {
        val recorder = recorder()
        recorder.stand(0, 21 * 60, jitter = 7.5)
        assertEquals(RecordingPhase.PAUSED, recorder.phase)
        recorder.cannotWake()
        assertEquals(RecordingPhase.RESTING, recorder.phase)
        recorder.stand(21 * 60 + 10, 40 * 60, jitter = 7.5)
        assertEquals(RecordingPhase.RESTING, recorder.phase)
    }

    @Test fun `night is between midnight and five`() {
        fun night(hour: Int, minute: Int): Boolean {
            val start = LocalDateTime.of(2026, 12, 27, hour, minute).toEpochSecond(ZoneOffset.UTC)
            val recorder = recorder()
            recorder.drive(start, start + 30)
            return recorder.night
        }
        assertTrue(!night(23, 58))
        val recorder = recorder()
        val beforeMidnight = LocalDateTime.of(2026, 12, 27, 23, 58).toEpochSecond(ZoneOffset.UTC)
        recorder.drive(beforeMidnight, beforeMidnight + 180)
        assertTrue(recorder.night)
        assertTrue(night(4, 59))
        assertTrue(!night(5, 1))
    }

    @Test fun `the next check is the nearer of the two times`() {
        val recorder = recorder()
        assertEquals(Long.MAX_VALUE, recorder.nextCheck())
        recorder.moved(0)
        assertEquals(30 * 60_000L, recorder.nextCheck())
        recorder.drive(0, 60)
        assertEquals(60_000 + 30 * 60_000L, recorder.nextCheck())
        recorder.stand(70, 1300, x = 84.0, jitter = 5.0)
        assertEquals(RecordingPhase.PAUSED, recorder.phase)
        assertEquals(60_000 + 120 * 60_000L, recorder.nextCheck())
    }

    @Test fun `a restored recording counts the overlap once`() {
        val whole = recorder().apply { drive(0, 600) }
        val first = recorder()
        first.drive(0, 330)
        val restored = recorder()
        restored.restore(first.meters, first.seconds, first.night, 300_000, first.points)
        assertNear(first.meters, restored.meters, 0.001)
        restored.drive(340, 600, x = 340 * 1.4)
        assertNear(whole.meters, restored.meters, 0.001)
        assertEquals(600, restored.seconds)
    }
}
