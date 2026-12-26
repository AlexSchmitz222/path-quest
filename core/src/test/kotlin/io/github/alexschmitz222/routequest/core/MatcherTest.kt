// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MatcherTest {
    private fun collect(f: RoadFile, movement: Movement, segment: Segment): Set<Int> =
        Matcher(RoadNetwork(listOf(f), movement)).collect(segment)[0].orEmpty()

    /** A main road of six pieces, crossed in the middle by a side road. */
    private fun crossing() = RoadFixture().apply {
        road(0 to 0, 50 to 0, 100 to 0, 150 to 0) // 0, 1, 2
        road(150 to 0, 200 to 0, 250 to 0, 300 to 0) // 3, 4, 5
        road(150 to 0, 150 to 50, 150 to 100) // 6, 7
        road(150 to -100, 150 to -50, 150 to 0) // 8, 9
    }.file()

    @Test fun `a crossed road is not collected`() =
        assertEquals((0..5).toSet(), collect(crossing(), Movement.WALK, RoadFixture.walk(0 to 3, 300 to -3)))

    @Test fun `turning at the crossing collects the side road`() =
        assertEquals(setOf(0, 1, 2, 6, 7), collect(crossing(), Movement.WALK, RoadFixture.walk(0 to 0, 150 to 0, 150 to 100)))

    @Test fun `a piece counts only when most of it was travelled`() =
        assertEquals(setOf(0, 1), collect(crossing(), Movement.WALK, RoadFixture.walk(0 to 0, 120 to 0)))

    @Test fun `long intervals are filled along the network`() {
        val f = RoadFixture().apply {
            road(0 to 0, 100 to 0, 200 to 0, 200 to 100, 200 to 200)
        }.file()
        assertEquals(setOf(0, 1, 2, 3), collect(f, Movement.CAR, RoadFixture.walk(0 to 0, 200 to 0, 200 to 200, step = 130.0, seconds = 10)))
    }

    @Test fun `the sidewalk collects the street`() {
        val f = RoadFixture().apply {
            road(0 to 0, 50 to 0, 100 to 0)
            road(0 to 12, 50 to 12, 100 to 12, kind = RoadKind.PATH, modes = 4, links = listOf(listOf(0), listOf(1)))
        }.file()
        assertEquals(setOf(0, 1), collect(f, Movement.WALK, RoadFixture.walk(0 to 13, 100 to 13)))
    }

    @Test fun `the second carriageway collects the first, and cars obey one-way roads`() {
        val f = RoadFixture().apply {
            road(0 to 0, 100 to 0, 200 to 0, oneway = true, modes = 1)
            road(200 to 15, 100 to 15, 0 to 15, oneway = true, modes = 1, links = listOf(listOf(1), listOf(0)))
        }.file()
        // Exactly between both carriageways only the direction tells which one it was.
        val back = Matcher(RoadNetwork(listOf(f), Movement.CAR)).match(RoadFixture.walk(200 to 7, 0 to 7, step = 20.0, seconds = 1))
        assertEquals(setOf(1), back.map { it.edge }.toSet())
        assertEquals(setOf(0, 1), collect(f, Movement.CAR, RoadFixture.walk(200 to 12, 0 to 12, step = 20.0, seconds = 1)))
    }

    @Test fun `a car does not collect a footpath`() {
        val f = RoadFixture().apply { road(0 to 0, 100 to 0, kind = RoadKind.PATH, modes = 4) }.file()
        assertTrue(collect(f, Movement.CAR, RoadFixture.walk(0 to 0, 100 to 0)).isEmpty())
        assertEquals(setOf(0), collect(f, Movement.WALK, RoadFixture.walk(0 to 0, 100 to 0)))
    }

    @Test fun `far from any road nothing is collected`() =
        assertTrue(collect(crossing(), Movement.WALK, RoadFixture.walk(0 to 300, 300 to 300)).isEmpty())

    @Test fun `a single outlier does not matter`() {
        val track = RoadFixture.walk(0 to 0, 300 to 0).toMutableList()
        track[12] = track[12].copy(lat = track[12].lat + 0.002)
        assertEquals((0..5).toSet(), collect(crossing(), Movement.WALK, track))
    }

    @Test fun `empty input and an empty network`() {
        assertTrue(collect(crossing(), Movement.WALK, emptyList()).isEmpty())
        assertTrue(collect(crossing(), Movement.WALK, RoadFixture.walk(0 to 0, 5 to 0).take(1)).isEmpty())
        assertTrue(collect(RoadFixture().file(), Movement.WALK, RoadFixture.walk(0 to 0, 100 to 0)).isEmpty())
        assertTrue(Matcher(RoadNetwork(emptyList(), Movement.WALK)).collect(RoadFixture.walk(0 to 0, 100 to 0)).isEmpty())
    }

    @Test fun `two districts are joined at the border`() {
        val west = RoadFixture().apply { road(0 to 0, 50 to 0, 100 to 0) }.file()
        val east = RoadFixture().apply { road(100 to 0, 150 to 0, 200 to 0) }.file()
        val found = Matcher(RoadNetwork(listOf(west, east), Movement.WALK)).collect(RoadFixture.walk(0 to 0, 200 to 0))
        assertEquals(mapOf(0 to setOf(0, 1), 1 to setOf(0, 1)), found)
    }
}
