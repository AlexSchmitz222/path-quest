// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TracksTest {
    private fun p(lat: Double, lon: Double = 11.0, seconds: Int? = null, accuracy: Float? = null) =
        TrackPoint(lat, lon, seconds?.let { it * 1000L }, accuracy)

    private fun cleaned(movement: Movement, vararg points: TrackPoint) = Tracks.clean(listOf(points.toList()), movement)

    /** Points on one meridian, one step of 0.001 degrees is 111 m. */
    private fun north(vararg thousandths: Int) = thousandths.map { p((48_000 + it) / 1000.0) }

    @Test fun `nothing in, nothing out`() {
        assertEquals(emptyList(), Tracks.clean(emptyList(), Movement.WALK))
        assertEquals(0.0, Tracks.length(emptyList()))
        assertEquals(emptyList(), Tracks.trimEnds(emptyList()))
        assertNull(Tracks.duration(emptyList()))
    }

    @Test fun `a single point is no segment`() {
        assertEquals(emptyList(), cleaned(Movement.WALK, p(48.0)))
        assertEquals(0.0, Tracks.length(listOf(listOf(p(48.0)))))
    }

    @Test fun `only an accuracy worse than 50 m is dropped`() {
        val points = listOf(50f, 50.1f, null, 5f).map { p(48.0, accuracy = it) }
        assertEquals(listOf(listOf(points[0], points[2], points[3])), Tracks.clean(listOf(points), Movement.WALK))
    }

    @Test fun `a time that does not advance is dropped`() {
        val result = cleaned(Movement.WALK, p(48.0, seconds = 0), p(48.0, seconds = 5), p(48.0, seconds = 5), p(48.0, seconds = 10))
        assertEquals(3, result.single().size)
    }

    @Test fun `an outlier is dropped`() {
        val points = listOf(p(48.0, seconds = 0), p(48.0001, seconds = 5), p(48.01, seconds = 10), p(48.0003, seconds = 15))
        assertEquals(listOf(points - points[2]), Tracks.clean(listOf(points), Movement.WALK))
    }

    @Test fun `a wrong first point does not drop the rest`() {
        val points = listOf(49.0, 48.0, 48.0001, 48.0002, 48.0003).mapIndexed { i, lat -> p(lat, seconds = i * 5) }
        assertEquals(listOf(points.takeLast(2)), Tracks.clean(listOf(points), Movement.WALK))
    }

    private fun paused(movement: Movement, pause: Int) = cleaned(
        movement,
        p(48.0, seconds = 0), p(48.0001, seconds = 5), p(48.0002, seconds = 5 + pause), p(48.0003, seconds = 10 + pause),
    )

    @Test fun `a long gap starts a new segment`() = assertEquals(2, paused(Movement.WALK, 301).size)

    @Test fun `a gap of exactly the limit does not`() = assertEquals(1, paused(Movement.WALK, 300).size)

    @Test fun `trains bridge longer tunnels`() {
        assertEquals(1, paused(Movement.TRAIN, 1200).size)
        assertEquals(2, paused(Movement.TRAIN, 1201).size)
    }

    @Test fun `a fast train is a jump for a car`() {
        val points = arrayOf(p(48.0, seconds = 0), p(48.0075, seconds = 10))
        assertEquals(2, cleaned(Movement.TRAIN, *points).single().size)
        assertEquals(emptyList(), cleaned(Movement.CAR, *points))
    }

    @Test fun `points without a time all stay`() =
        assertEquals(3, cleaned(Movement.WALK, p(48.0), p(49.0), p(50.0)).single().size)

    @Test fun `invalid coordinates are dropped`() {
        val valid = listOf(p(48.0), p(48.001))
        val invalid = listOf(p(91.0), p(Double.NaN), p(48.0, 181.0), p(48.0, Double.POSITIVE_INFINITY))
        assertEquals(listOf(valid), Tracks.clean(listOf(invalid + valid), Movement.WALK))
    }

    @Test fun `the length skips the pause`() =
        assertEquals(222.39, Tracks.length(listOf(listOf(p(48.0), p(48.001)), listOf(p(49.001), p(49.002)))), 0.1)

    @Test fun `duration and speed add up the segments`() {
        val segments = listOf(
            listOf(p(48.0, seconds = 0), p(48.001, seconds = 10)),
            listOf(p(49.0, seconds = 100), p(49.001, seconds = 110)),
        )
        assertEquals(20_000L, Tracks.duration(segments))
        assertEquals(11.12, Tracks.averageSpeed(segments)!!, 0.01)
    }

    @Test fun `no duration without a time at an end`() {
        val segments = listOf(listOf(p(48.0, seconds = 0), p(48.001)))
        assertNull(Tracks.duration(segments))
        assertNull(Tracks.averageSpeed(segments))
    }

    @Test fun `no speed for a duration of zero`() =
        assertNull(Tracks.averageSpeed(listOf(listOf(p(48.0, seconds = 0)))))

    @Test fun `a straight line keeps its ends`() {
        val line = north(0, 1, 2)
        assertEquals(listOf(line[0], line[2]), Tracks.simplify(line, 1.0))
    }

    @Test fun `a corner stays above the tolerance`() {
        val corner = listOf(p(48.0), p(48.001, 11.0001), p(48.002))
        assertEquals(3, Tracks.simplify(corner, 7.0).size)
        assertEquals(2, Tracks.simplify(corner, 8.0).size)
    }

    @Test fun `there and back keeps the turning point`() = assertEquals(3, Tracks.simplify(north(0, 10, 0), 5.0).size)

    @Test fun `a very long track does not overflow the stack`() {
        val zigzag = List(20_000) { p(48.0 + it * 0.0001, 11.0 + (it % 2) * 0.0001) }
        assertEquals(zigzag, Tracks.simplify(zigzag, 0.0))
    }

    @Test fun `trimming cuts both ends`() {
        val track = north(*IntArray(11) { it })
        assertEquals(listOf(track.subList(2, 9)), Tracks.trimEnds(listOf(track)))
    }

    @Test fun `trimming a way there and back`() {
        val track = north(*IntArray(21) { 10 - kotlin.math.abs(it - 10) })
        val result = Tracks.trimEnds(listOf(track))
        assertEquals(listOf(track.subList(2, 19)), result)
        assertTrue(result.single().all { Geo.distance(it, track.first()) > 200 })
    }

    @Test fun `passing the start in between splits there`() {
        val track = north(0, 1, 2, 3, 4, 5, 4, 3, 2, 1, 0, -1, -2, -3, -4, -5)
        assertEquals(listOf(track.subList(2, 9), track.subList(12, 14)), Tracks.trimEnds(listOf(track)))
    }

    @Test fun `a short track is trimmed away`() =
        assertEquals(emptyList(), Tracks.trimEnds(listOf(listOf(p(48.0), p(48.000675), p(48.00135)))))

    @Test fun `movements are found by their stored id`() {
        assertEquals(Movement.BIKE, Movement.of("bike"))
        assertEquals(Movement.TRAIN, Movement.of("train"))
        assertNull(Movement.of("plane"))
    }
}
