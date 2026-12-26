// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Places in metres as in [RoadFixture]. The districts are squares side by side: A up to 2000 m east, B up to 8000 m. */
class CollectorTest {
    private fun district(id: String, west: Int, east: Int): District {
        val corners = listOf(west to -3000, east to -3000, east to 3000, west to 3000).map(RoadFixture::e5)
        val ring = Ring(
            DoubleArray(4) { corners[it].first / RoadFile.E5 },
            DoubleArray(4) { corners[it].second / RoadFile.E5 },
        )
        return District(id, id, null, listOf(listOf(ring)))
    }

    private val twoDistricts = Districts("", listOf(district(A, -5000, 2000), district(B, 2000, 8000)))

    private class Loaded(vararg files: Pair<String, RoadFile>, private val unreadable: Set<String> = emptySet()) : RoadSource {
        private val files = files.toMap()
        override fun has(district: String) = district in files
        override fun file(district: String) = files[district].takeIf { district !in unreadable }
    }

    /** A straight road with a piece every 50 m. */
    private fun RoadFixture.straight(from: Int, to: Int, y: Int = 0, kind: RoadKind = RoadKind.STREET) =
        road(*(from..to step 50).map { it to y }.toTypedArray(), kind = kind)

    private val west = RoadFixture().apply { straight(0, 2000) }.file()
    private val east = RoadFixture().apply { straight(2000, 4000) }.file()

    private fun RoadFile.all(): Set<Line> = countedPieces().mapTo(HashSet()) { line(it.id) }

    private fun collector(
        roads: RoadSource, movement: Movement = Movement.WALK, kinds: Set<RoadKind> = RoadKind.entries.toSet(), districts: Districts = twoDistricts,
    ) = Collector(districts, movement, kinds, roads)

    /** As the app does it: store what waits, load the district, collect again. */
    private fun later(found: Found, district: String, roads: RoadSource, movement: Movement = Movement.WALK): Found {
        val segments = found.waiting.getValue(district).map { it.toWaiting(movement, 0) }
        return collector(roads, movement).collectWaiting(Waiting("w", 1, district, movement, 0, segments))
    }

    @Test fun `a track across two loaded districts`() {
        val found = collector(Loaded(A to west, B to east)).collect(RoadFixture.walk(0 to 0, 4000 to 0))
        assertEquals(mapOf(A to west.all(), B to east.all()), found.lines)
        assertTrue(found.waiting.isEmpty())
        assertTrue(found.inside)
        assertTrue(!found.outside)
    }

    @Test fun `what lies in a missing district waits, and nothing is lost at the border`() {
        val found = collector(Loaded(A to west)).collect(RoadFixture.walk(0 to 0, 4000 to 0))
        assertEquals(setOf(A), found.lines.keys)
        assertEquals(setOf(B), found.waiting.keys)
        val waiting = found.waiting.getValue(B).single()
        // A little into the loaded district, but not the whole way back.
        assertTrue(waiting.first().lon < 11 + 2000 / 74_400.0 && waiting.size in 200..210, "${waiting.size} points")

        val after = later(found, B, Loaded(A to west, B to east))
        assertTrue(after.waiting.isEmpty())
        assertEquals(west.all() + east.all(), (found + after).lines.values.flatten().toSet())
    }

    @Test fun `a loaded road close to the border asks for nothing`() {
        val file = RoadFixture().apply { road(1800 to -500, 1800 to -450, 1800 to -400, 1800 to 0, 1800 to 500) }.file()
        val found = collector(Loaded(A to file)).collect(RoadFixture.walk(1800 to -500, 1800 to 500))
        assertEquals(file.all(), found.lines[A])
        assertTrue(found.waiting.isEmpty())
    }

    @Test fun `a single stray point asks for nothing`() {
        val track = RoadFixture.walk(1000 to 0, 2000 to 0).toMutableList()
        track[80] = track[80].copy(lat = track[80].lat + 0.001)
        val found = collector(Loaded(A to west)).collect(track)
        assertTrue(found.waiting.isEmpty())
        assertEquals(20, found.lines.getValue(A).size)
    }

    @Test fun `without any road data everything waits for the district it lies in`() {
        val found = collector(Loaded()).collect(RoadFixture.walk(0 to 0, 4000 to 0))
        assertTrue(found.lines.isEmpty())
        assertEquals(setOf(A, B), found.waiting.keys)
        assertTrue(found.waiting.getValue(A).single().size in 200..210)
    }

    @Test fun `a missing district is never crossed on other roads`() {
        // The way through B is missing; the loaded detour in the north would be short enough to be taken for it.
        val file = RoadFixture().apply {
            straight(1000, 2000)
            road(2000 to 0, 2000 to 200, 2600 to 200, 2600 to 0)
            straight(2600, 3500)
        }.file()
        val track = RoadFixture.walk(1000 to 0, 3500 to 0).filterIndexed { i, _ -> i % 5 == 0 }
        val found = collector(Loaded(A to file)).collect(track)
        assertEquals(setOf(B), found.waiting.keys)
        assertTrue(found.lines.getValue(A).none { line -> line.e5.filterIndexed { i, _ -> i % 2 == 0 }.any { it > 4_800_100 } })
    }

    @Test fun `outside of all districts points are dropped but noticed`() {
        val found = collector(Loaded(B to RoadFixture().apply { straight(7000, 8000) }.file())).collect(RoadFixture.walk(7000 to 0, 9500 to 0))
        assertEquals(20, found.lines.getValue(B).size)
        assertTrue(found.inside && found.outside && found.waiting.isEmpty())
        val abroad = collector(Loaded()).collect(RoadFixture.walk(9000 to 0, 9500 to 0))
        assertEquals(Found(outside = true), abroad)
        assertEquals(Found(), collector(Loaded()).collect(emptyList()))
    }

    @Test fun `only chosen kinds are returned, but all are matched`() {
        val file = RoadFixture().apply {
            straight(0, 1000)
            straight(0, 1000, y = 20, kind = RoadKind.PATH)
        }.file()
        val onPath = RoadFixture.walk(0 to 20, 1000 to 20)
        assertTrue(collector(Loaded(A to file), kinds = setOf(RoadKind.STREET)).collect(onPath).lines.isEmpty())
        assertEquals(20, collector(Loaded(A to file)).collect(onPath).lines.getValue(A).size)
    }

    /** A line that dives into a tunnel in A, passes below B and comes out in A again (the border bends around it). */
    @Test fun `both ends of a tunnel wait for the district in between`() {
        val bent = Districts("", listOf(district(A, -5000, 2000), district(B, 2000, 6000), district(C, 6000, 9000)))
        val before = RoadFixture().apply { straight(0, 1000, kind = RoadKind.RAIL) }.file()
        val below = RoadFixture().apply { road(1000 to 0, 3000 to 100, 5000 to 100, 7000 to 0, kind = RoadKind.RAIL) }.file()
        val after = RoadFixture().apply { straight(7000, 8000, kind = RoadKind.RAIL) }.file()
        val first = RoadFixture.walk(0 to 0, 1000 to 0, step = 100.0, seconds = 5)
        val last = RoadFixture.walk(7000 to 0, 8000 to 0, step = 100.0, seconds = 5).map { it.copy(millis = it.millis!! + 700_000) }

        val found = collector(Loaded(A to before, C to after), Movement.TRAIN, districts = bent).collect(first + last)
        assertEquals(setOf(A, C), found.lines.keys)
        assertEquals(setOf(B), found.waiting.keys)
        assertEquals(8, found.waiting.getValue(B).single().size)
        val all = Loaded(A to before, B to below, C to after)
        val segments = found.waiting.getValue(B).map { it.toWaiting(Movement.TRAIN, 0) }
        val filled = collector(all, Movement.TRAIN, districts = bent).collectWaiting(Waiting("w", 1, B, Movement.TRAIN, 0, segments))
        assertEquals(below.all(), filled.lines[B])
        assertTrue(filled.waiting.isEmpty())

        // The loaded railway explains the way on its own: nothing to ask for.
        val whole = RoadFixture().apply { road(0 to 0, 1000 to 0, 1900 to 0, 7000 to 0, 8000 to 0, kind = RoadKind.RAIL) }.file()
        assertTrue(collector(Loaded(A to whole, C to after), Movement.TRAIN, districts = bent).collect(first + last).waiting.isEmpty())
    }

    @Test fun `a file that cannot be read counts as missing`() {
        val found = collector(Loaded(A to west, B to east, unreadable = setOf(B))).collect(RoadFixture.walk(0 to 0, 4000 to 0))
        assertEquals(setOf(A), found.lines.keys)
        assertEquals(setOf(B), found.waiting.keys)
    }

    @Test fun `a long journey through many districts loses nothing where it is cut`() {
        val ids = (0 until 8).map { "0900$it" }
        val row = Districts("", ids.mapIndexed { i, id -> district(id, i * 1500, (i + 1) * 1500) })
        val files = ids.mapIndexed { i, id -> id to RoadFixture().apply { straight(i * 1500, (i + 1) * 1500) }.file() }
        val found = collector(Loaded(*files.toTypedArray()), districts = row).collect(RoadFixture.walk(0 to 0, 12_000 to 0))
        assertEquals(files.associate { (id, file) -> id to file.all() }, found.lines)
    }

    @Test fun `waiting points know no time of day`() {
        val track = RoadFixture.walk(0 to 0, 100 to 0).map { it.copy(millis = it.millis!! + 1_800_000_000_000) }
        val stored = track.toWaiting(Movement.WALK, 1_800_000_000_000 - 60_000)
        assertEquals(listOf(60, 67, 74), stored.take(3).map { it.seconds })
        val back = Waiting("w", 1, A, Movement.WALK, 0, listOf(stored)).track().single()
        assertEquals(track.map { Math.round(it.lat * 1e5) to Math.round(it.lon * 1e5) }, back.map { Math.round(it.lat * 1e5) to Math.round(it.lon * 1e5) })

        // Imported without times: the invented ones must not look faster than the movement allows.
        val untimed = track.map { it.copy(millis = null) }.toWaiting(Movement.WALK, 0)
        assertEquals(0, untimed.first().seconds)
        assertTrue(untimed.last().seconds >= 100 / Movement.WALK.maxSpeed)
    }

    private companion object {
        const val A = "09001"
        const val B = "09002"
        const val C = "09003"
    }
}
