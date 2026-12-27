// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import java.time.ZoneOffset
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Places in metres as in [RoadFixture]. A street, 25 m north of it a railway and 300 m north a cycleway, all 12 km long, and a
 * footpath of 500 m that leads away from the street at 6000 m.
 */
class MovementGuessTest {
    private val file = RoadFixture().apply {
        road(*(0..12_000 step 50).map { it to 0 }.toTypedArray())
        road(*(0..12_000 step 50).map { it to 25 }.toTypedArray(), kind = RoadKind.RAIL)
        road(*(0..500 step 50).map { 6000 to -it }.toTypedArray(), kind = RoadKind.PATH, modes = 4)
        road(*(0..12_000 step 50).map { it to 300 }.toTypedArray(), kind = RoadKind.PATH, modes = 6)
    }.file()

    private val square = District(
        "09182", "A", null,
        listOf(listOf(listOf(-9000 to -9000, 20_000 to -9000, 20_000 to 9000, -9000 to 9000).map(RoadFixture::e5).let { corners ->
            Ring(DoubleArray(4) { corners[it].first / RoadFile.E5 }, DoubleArray(4) { corners[it].second / RoadFile.E5 })
        })),
    )

    private fun collectors(loaded: Boolean = true) = Collectors(
        Districts("", listOf(square)), RoadKind.entries.toSet(),
        object : RoadSource {
            override fun has(district: String) = loaded
            override fun file(district: String) = file.takeIf { loaded }
        },
    )

    private val collectors = collectors()
    private val guess = MovementGuess(collectors)

    /** Goes on from the last point through [places] with [kmh], one point every 10 seconds. */
    private fun Segment.go(vararg places: Pair<Int, Int>, kmh: Double): Segment {
        val way = RoadFixture.walk(*places, step = kmh / 3.6 * 10, seconds = 10)
        val start = lastOrNull()?.millis ?: 0L
        return this + way.drop(if (isEmpty()) 0 else 1).map { it.copy(millis = start + it.millis!!) }
    }

    private fun way(vararg places: Pair<Int, Int>, kmh: Double): Segment = emptyList<TrackPoint>().go(*places, kmh = kmh)

    private fun known(movement: Movement) = Leg(movement, true, emptyList())
    private fun List<Leg>.movements() = map { it.movement }

    /** Everything through a recorder, as in the app. */
    private fun record(points: Segment, guess: MovementGuess = this.guess): List<Leg> {
        val recorder = Recorder(null, ZoneOffset.UTC, true, guess)
        return (points.mapNotNull(recorder::add) + listOfNotNull(recorder.finish())).flatMap { it.legs }
    }

    private fun lines(legs: List<Leg>): Set<Line> = legs.flatMapTo(HashSet()) { leg ->
        leg.segments.flatMap { collectors.of(leg.movement).collect(it).lines.values.flatten() }
    }

    @Test fun `the speed alone tells walking from cycling`() {
        assertEquals(listOf(Movement.WALK), guess.legs(way(0 to 0, 400 to 0, kmh = 5.0), null).movements())
        assertEquals(listOf(Movement.BIKE), guess.legs(way(0 to 0, 1300 to 0, kmh = 16.0), null).movements())
    }

    @Test fun `on the street beside a railway it is a car, on the railway a train`() {
        for ((north, movement, kind) in listOf(
            Triple(0, Movement.CAR, RoadKind.STREET), Triple(25, Movement.TRAIN, RoadKind.RAIL),
        )) {
            val legs = record(way(100 to north, 9000 to north, kmh = 60.0))
            assertEquals(setOf(movement), legs.movements().toSet())
            assertTrue(legs.all { it.known })
            assertEquals(setOf(kind), lines(legs).map { it.kind }.toSet())
        }
    }

    @Test fun `if both fit the same it stays what it was, else a car`() {
        val both = MovementGuess { _, segments -> Fit(3.0, segments.sumOf { it.size }, segments.sumOf { it.size }) }
        val fast = way(0 to 0, 4000 to 0, kmh = 60.0)
        for (before in listOf(Movement.CAR, Movement.TRAIN)) {
            assertEquals(listOf(before), both.legs(fast, known(before)).movements())
        }
        // Slightly worse than the railway, as most streets are that somebody really drives on.
        val street = MovementGuess { movement, segments ->
            Fit(if (movement == Movement.TRAIN) 12.0 else 3.0, segments.sumOf { it.size }, segments.sumOf { it.size })
        }
        assertEquals(listOf(Movement.CAR), street.legs(fast, null).movements())
        assertEquals(listOf(Movement.CAR), both.rough(fast, null).movements())
    }

    @Test fun `a racing bicycle on a cycleway is no car`() {
        for (kmh in listOf(28.0, 36.0, 44.0)) {
            val legs = record(way(100 to 300, 9000 to 300, kmh = kmh))
            assertEquals(setOf(Movement.BIKE), legs.movements().toSet(), "$kmh km/h")
            assertTrue(legs.all { it.known })
            assertEquals(setOf(RoadKind.PATH), lines(legs).map { it.kind }.toSet())
            assertEquals(setOf(Movement.CAR), record(way(100 to 0, 9000 to 0, kmh = kmh)).movements().toSet(), "$kmh km/h")
        }
    }

    @Test fun `a cycleway beside the road makes no bicycle of a fast car`() {
        /** The movement if the cycleway is [closer] metres nearer to the points than the road. */
        fun guess(closer: Double, kmh: Double, before: Leg? = null) = MovementGuess { movement, segments ->
            val meters = when (movement) {
                Movement.CAR -> 3.0 + closer
                Movement.BIKE -> 3.0
                else -> 100.0
            }
            Fit(meters, segments.sumOf { it.size }, segments.sumOf { it.size })
        }.legs(way(0 to 0, 4000 to 0, kmh = kmh), before).single().movement
        assertEquals(Movement.CAR, guess(closer = 2.0, kmh = 38.0))
        assertEquals(Movement.BIKE, guess(closer = 4.0, kmh = 38.0))
        assertEquals(Movement.BIKE, guess(closer = 2.0, kmh = 28.0))
        // Who is known to cycle does not change to a car on the way.
        assertEquals(Movement.BIKE, guess(closer = 0.0, kmh = 38.0, before = known(Movement.BIKE)))
        assertEquals(Movement.CAR, guess(closer = 4.0, kmh = 38.0, before = known(Movement.CAR)))
        // Too fast for a bicycle, wherever it is.
        assertEquals(Movement.CAR, guess(closer = 50.0, kmh = 50.0))
    }

    @Test fun `a traffic jam of five minutes is still a car`() {
        val way = way(0 to 0, 5000 to 0, kmh = 60.0).go(5000 to 0, 5420 to 0, kmh = 5.0).go(5420 to 0, 10_420 to 0, kmh = 60.0)
        val legs = record(way)
        assertEquals(setOf(Movement.CAR), legs.movements().toSet())
        assertTrue(lines(legs).all { it.kind == RoadKind.STREET })
        assertEquals(208, lines(legs).size)
    }

    @Test fun `who leaves the car for a footpath walks`() {
        val legs = record(way(1000 to 0, 6000 to 0, kmh = 60.0).go(6000 to 0, 6000 to -500, kmh = 5.0))
        assertEquals(listOf(Movement.CAR, Movement.WALK), legs.movements().distinct())
        // The piece on which somebody got out may be missing, as between two recordings by hand.
        assertTrue(lines(legs).count { it.kind == RoadKind.PATH } >= 9)
    }

    @Test fun `a block is divided where somebody gets in, at a point both parts have`() {
        val legs = guess.legs(way(6000 to -200, 6000 to 0, kmh = 5.0).go(6000 to 0, 8500 to 0, kmh = 60.0), null)
        assertEquals(listOf(Movement.WALK, Movement.CAR), legs.movements())
        assertEquals(legs[0].points.last(), legs[1].points.first())
        assertTrue(abs(legs[0].points.last().millis!! / 1000 - 144) <= 20, "${legs[0].points.last().millis}")
    }

    @Test fun `a traffic light, a short tail or an outlier divides nothing`() {
        val light = way(0 to 0, 1500 to 0, kmh = 60.0).let { way ->
            way + (1..12).map { way.last().copy(millis = way.last().millis!! + it * 10_000) }
        }.go(1500 to 0, 3000 to 0, kmh = 60.0)
        assertEquals(listOf(Movement.CAR), guess.legs(light, null).movements())
        val tail = way(0 to 0, 350 to 0, kmh = 5.0).go(350 to 0, 700 to 0, kmh = 50.0)
        assertEquals(listOf(Movement.WALK), guess.legs(tail, null).movements())
        val outlier = way(0 to 0, 400 to 0, kmh = 5.0).toMutableList().also { it[12] = it[12].copy(lat = it[12].lat + 0.005) }
        assertEquals(listOf(Movement.WALK), guess.legs(outlier, null).movements())
    }

    @Test fun `a tunnel between two walks is a leg of its own`() {
        val before = way(6000 to -400, 6000 to 0, kmh = 5.0)
        val after = way(11_000 to 0, 11_400 to 0, kmh = 5.0).map { it.copy(millis = before.last().millis!! + 600_000 + it.millis!!) }
        val legs = guess.legs(before + after, null)
        assertEquals(3, legs.size)
        assertEquals(listOf(before.last(), after.first()), legs[1].points)
        assertEquals(Movement.WALK, legs[0].movement)
        assertEquals(Movement.WALK, legs[2].movement)
    }

    @Test fun `without road data car and train cannot be told apart, but walking can`() {
        val blind = MovementGuess(collectors(loaded = false))
        val fast = blind.legs(way(0 to 25, 5000 to 25, kmh = 60.0), null).single()
        assertEquals(Movement.CAR, fast.movement)
        assertTrue(!fast.known)
        assertTrue(blind.legs(way(0 to 0, 400 to 0, kmh = 5.0), null).single().known)
        // After an unknown vehicle slow points may come from a traffic jam, so that is open too.
        assertTrue(!blind.legs(way(0 to 0, 400 to 0, kmh = 5.0), fast).single().known)
        assertEquals(listOf(Movement.TRAIN), guess.late(fast.points, null).movements())
    }

    @Test fun `a few points or none`() {
        assertTrue(guess.legs(emptyList(), null).isEmpty())
        val point = way(0 to 0, 100 to 0, kmh = 5.0).first()
        assertEquals(listOf(Movement.WALK), guess.legs(listOf(point), null).movements())
        assertEquals(listOf(Movement.BIKE), guess.legs(listOf(point), known(Movement.BIKE)).movements())
        // The same time twice must not divide by zero.
        assertEquals(1, guess.legs(listOf(point, point, point.copy(lon = point.lon + 0.001)), null).single().points.size)
    }
}
