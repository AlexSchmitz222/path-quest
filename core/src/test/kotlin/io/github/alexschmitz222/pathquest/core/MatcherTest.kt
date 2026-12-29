// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import java.util.Random
import kotlin.math.exp
import kotlin.math.sqrt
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

    /** A street with a double track right beside it. */
    private fun railwayBesideStreet() = RoadFixture().apply {
        road(0 to 0, 100 to 0, 200 to 0)
        road(0 to 15, 100 to 15, 200 to 15, kind = RoadKind.RAIL)
        road(0 to 19, 100 to 19, 200 to 19, kind = RoadKind.RAIL, links = listOf(listOf(2), listOf(3)))
    }.file()

    @Test fun `a train collects the railway and a car the street`() {
        val between = RoadFixture.walk(0 to 8, 200 to 8, step = 40.0, seconds = 2)
        assertEquals(setOf(2, 3), collect(railwayBesideStreet(), Movement.TRAIN, between))
        assertEquals(setOf(0, 1), collect(railwayBesideStreet(), Movement.CAR, between))
    }

    @Test fun `the second track collects the line`() =
        assertEquals(setOf(2, 3), collect(railwayBesideStreet(), Movement.TRAIN, RoadFixture.walk(200 to 20, 0 to 20, step = 40.0, seconds = 2)))

    @Test fun `a long tunnel is filled for trains only`() {
        fun line(kind: RoadKind) = RoadFixture().apply { road(0 to 0, 1000 to 0, 5000 to 500, 9000 to 0, 10000 to 0, kind = kind) }.file()
        val outside = RoadFixture.walk(0 to 0, 1000 to 0, step = 100.0, seconds = 5)
        val after = RoadFixture.walk(9000 to 0, 10000 to 0, step = 100.0, seconds = 5)
            .map { it.copy(millis = it.millis!! + outside.last().millis!! + 600_000) }
        assertEquals(setOf(0, 1, 2, 3), collect(line(RoadKind.RAIL), Movement.TRAIN, outside + after))
        assertEquals(setOf(0, 3), collect(line(RoadKind.STREET), Movement.CAR, outside + after))
    }

    @Test fun `far from any road nothing is collected`() =
        assertTrue(collect(crossing(), Movement.WALK, RoadFixture.walk(0 to 300, 300 to 300)).isEmpty())

    @Test fun `a single outlier does not matter`() {
        val track = RoadFixture.walk(0 to 0, 300 to 0).toMutableList()
        track[12] = track[12].copy(lat = track[12].lat + 0.002)
        assertEquals((0..5).toSet(), collect(crossing(), Movement.WALK, track))
    }

    /** A street of 1000 m, pieces 0 to 19, with a dead end of 25 m every 50 m. */
    private fun deadEnds() = RoadFixture().apply {
        for (x in 0 until 1000 step 50) road(x to 0, x + 50 to 0)
        for (x in 50 until 1000 step 50) road(x to 0, x to 25)
    }.file()

    /** Straight along the street, but the error of the receiver wanders slowly, as in [Reception.BAD]. */
    private fun wandering(random: Random): Segment {
        val keep = exp(-1.0 / 40)
        val kick = 6.4 * sqrt(1 - keep * keep)
        var x = 0.0
        var y = 0.0
        return RoadFixture.walk(0 to 0, 1000 to 0, step = 1.3, seconds = 1).map {
            x = x * keep + random.nextGaussian() * kick
            y = y * keep + random.nextGaussian() * kick
            it.copy(
                lat = it.lat + (y + random.nextGaussian() * 3) / 111_195, lon = it.lon + (x + random.nextGaussian() * 3) / 74_400,
                accuracy = 11f,
            )
        }
    }

    @Test fun `with poor reception few dead ends are collected that nobody entered`() {
        val network = RoadNetwork(listOf(deadEnds()), Movement.WALK)
        val street = (0..19).toSet()
        val tracks = Random(1).let { random -> List(20) { wandering(random) } }
        fun wrong(tuning: Matcher.Tuning) = tracks.sumOf { track ->
            val found = Matcher(network, tuning).collect(track)[0].orEmpty()
            assertTrue((street - found).size <= 1, "$found")
            (found - street).size
        }
        val tuning = Matcher.Tuning.of(Movement.WALK)
        val before = wrong(tuning.copy(spread = 0.0))
        val now = wrong(tuning)
        assertTrue(before >= 10 && now * 3 <= before, "$now instead of $before")
    }

    /** A settlement: a street of 200 m, a loop beside it and four dead ends of 40 to 60 m. */
    @Test fun `a round through a settlement with dead ends is collected completely`() {
        val f = RoadFixture().apply {
            road(0 to 0, 50 to 0) // 0
            road(50 to 0, 100 to 0) // 1
            road(100 to 0, 150 to 0) // 2
            road(150 to 0, 200 to 0) // 3
            road(50 to 0, 50 to 40) // 4
            road(100 to 0, 100 to -50) // 5
            road(150 to 0, 150 to 50) // 6
            road(150 to 50, 200 to 50) // 7
            road(200 to 50, 200 to 0) // 8
            road(200 to 50, 260 to 50) // 9
            road(150 to 50, 110 to 50) // 10
        }.file()
        val round = arrayOf(0 to 0, 50 to 0, 50 to 40, 50 to 0, 100 to 0, 100 to -50, 100 to 0, 150 to 0, 150 to 50, 110 to 50, 150 to 50,
            200 to 50, 260 to 50, 200 to 50, 200 to 0, 150 to 0)
        for (seconds in listOf(1, 3, 5)) for (accuracy in listOf(null, 3f, 5f, 6f)) {
            val track = RoadFixture.walk(*round, step = 1.3 * seconds, seconds = seconds).map { it.copy(accuracy = accuracy) }
            assertEquals((0..10).toSet(), collect(f, Movement.WALK, track), "every $seconds s, accuracy $accuracy")
        }
    }

    @Test fun `only on foot a poor accuracy asks for more distance, up to a limit`() {
        val walk = Matcher.Tuning.of(Movement.WALK)
        assertEquals(listOf(8.0, 8.0, 8.0, 18.0, 60.0), listOf(null, 3f, 6f, 10f, 50f).map(walk::spacing))
        for (movement in Movement.entries - Movement.WALK) {
            val tuning = Matcher.Tuning.of(movement)
            assertEquals(tuning.spacing, tuning.spacing(50f))
        }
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
