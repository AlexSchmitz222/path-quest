// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProgressTest {
    private val town = "09182132"
    private val neighbour = "09182120"

    /** [count] pieces of 50 m each, with ids from [from]. */
    private fun road(
        count: Int = 20, kind: RoadKind = RoadKind.STREET, name: String? = "Waldstraße", municipality: String = town, from: Int = 0,
    ) = (from until from + count).map { RoadPiece(it, kind, 50.0, municipality, name) }

    private fun first(count: Int) = (0 until count).toSet()

    private fun area(done: AreaSum, total: AreaSum?) = AreaProgress("x", done, total)

    /** One district of two municipalities, rolled up as the app does it. */
    private fun district(total: Double, firstDone: Double, secondDone: Double?): AreaProgress {
        val done = buildMap {
            put(town, AreaSum(streetMeters = firstDone))
            secondDone?.let { put(neighbour, AreaSum(streetMeters = it)) }
        }
        val all = mapOf(town to AreaSum(streetMeters = total), neighbour to AreaSum(streetMeters = total))
        return Progress.areas(done, all) { it.take(5) }.single()
    }

    private val streets = setOf(RoadKind.STREET)

    @Test fun `nothing gives empty results`() {
        assertEquals(emptyMap(), Progress.done(emptyList(), emptySet()))
        assertEquals(emptyMap(), Progress.total(emptyList()))
        assertEquals(emptyList(), Progress.areas(emptyMap(), null) { it })
        assertEquals(emptySet(), Progress.gaps(emptyList(), emptySet()))
    }

    @Test fun `a street is done at 90 percent`() {
        assertEquals(mapOf(town to AreaSum(streetMeters = 900.0, streets = 1)), Progress.done(road(), first(18)))
        assertEquals(emptySet(), Progress.gaps(road(), first(18)))
    }

    @Test fun `below 90 percent the rest are gaps`() {
        assertEquals(mapOf(town to AreaSum(streetMeters = 850.0)), Progress.done(road(), first(17)))
        assertEquals(setOf(17, 18, 19), Progress.gaps(road(), first(17)))
    }

    @Test fun `gaps start at 70 percent`() {
        assertEquals(emptySet(), Progress.gaps(road(), first(13)))
        assertEquals((14 until 20).toSet(), Progress.gaps(road(), first(14)))
    }

    @Test fun `one name in two municipalities is two streets`() {
        val total = Progress.total(road() + road(municipality = neighbour, from = 20))
        assertEquals(2, total.values.sumOf { it.streets })
    }

    @Test fun `only named streets count as streets`() {
        val unnamed = listOf(
            road(name = null), road(name = ""), road(kind = RoadKind.PATH), road(kind = RoadKind.TRACK), road(kind = RoadKind.RAIL),
        )
        for (pieces in unnamed) {
            val sum = Progress.done(pieces, first(17)).getValue(town)
            assertEquals(850.0, sum.meters)
            assertEquals(0, sum.streets)
            assertEquals(emptySet(), Progress.gaps(pieces, first(17)))
        }
    }

    @Test fun `unknown ids are ignored`() {
        assertEquals(emptyMap(), Progress.done(road(), setOf(99)))
        assertEquals(50.0, Progress.done(road(), setOf(0, 99)).getValue(town).meters)
    }

    @Test fun `municipalities roll up to districts and states`() {
        val done = mapOf(
            town to AreaSum(streetMeters = 1.0), neighbour to AreaSum(streetMeters = 2.0), "09162000" to AreaSum(streetMeters = 4.0),
        )
        val districts = Progress.areas(done, null) { it.take(5) }
        assertEquals(listOf("09162", "09182"), districts.map { it.area })
        assertEquals(listOf(4.0, 3.0), districts.map { it.done.meters })
        val state = Progress.areas(done, null) { it.take(2) }.single()
        assertEquals("09", state.area)
        assertEquals(7.0, state.done.meters)
    }

    @Test fun `ids of other countries stay as they are`() {
        val done = mapOf(town to AreaSum(streetMeters = 1.0), "AT-70416" to AreaSum(streetMeters = 2.0))
        assertEquals(listOf(town, "AT-70416"), Progress.areas(done, null) { it }.map { it.area })
    }

    @Test fun `without an index there are no shares`() {
        val area = Progress.areas(mapOf(town to AreaSum(streetMeters = 1.0)), null) { it }.single()
        assertNull(area.total)
        assertTrue(RoadKind.entries.all { area.share(it) == null })
    }

    @Test fun `a municipality only in the index has nothing done`() {
        val area = Progress.areas(emptyMap(), mapOf(town to AreaSum(streetMeters = 100.0))) { it }.single()
        assertEquals(AreaSum(), area.done)
        assertEquals(0.0, area.share(RoadKind.STREET))
    }

    @Test fun `an outdated index gives at most 1`() {
        assertEquals(1.0, area(AreaSum(streetMeters = 200.0), AreaSum(streetMeters = 100.0)).share(RoadKind.STREET))
    }

    @Test fun `a kind the area does not have has no share`() {
        assertNull(area(AreaSum(), AreaSum(streetMeters = 100.0)).share(RoadKind.PATH))
    }

    @Test fun `a state is empty or started`() {
        val total = AreaSum(streetMeters = 1000.0)
        assertEquals(AreaState.EMPTY, Progress.state(area(AreaSum(), total), streets, false))
        assertEquals(AreaState.STARTED, Progress.state(area(AreaSum(streetMeters = 40.0), total), streets, false))
    }

    @Test fun `every chosen kind needs 95 percent`() {
        val area = area(AreaSum(streetMeters = 95.0, trackMeters = 94.0), AreaSum(streetMeters = 100.0, trackMeters = 100.0))
        assertEquals(AreaState.STARTED, Progress.state(area, setOf(RoadKind.STREET, RoadKind.TRACK), false))
        assertEquals(AreaState.COMPLETE, Progress.state(area, streets, false))
    }

    @Test fun `kinds not chosen do not start an area`() {
        val area = area(AreaSum(pathMeters = 100.0), AreaSum(streetMeters = 100.0, pathMeters = 100.0))
        assertEquals(AreaState.EMPTY, Progress.state(area, streets, false))
    }

    @Test fun `a chosen kind the area does not have is skipped`() {
        val area = area(AreaSum(streetMeters = 95.0), AreaSum(streetMeters = 100.0))
        assertEquals(AreaState.COMPLETE, Progress.state(area, setOf(RoadKind.STREET, RoadKind.PATH), false))
    }

    @Test fun `railways count only if chosen`() {
        val area = area(AreaSum(streetMeters = 95.0), AreaSum(streetMeters = 100.0, railMeters = 100.0))
        assertEquals(AreaState.STARTED, Progress.state(area, setOf(RoadKind.STREET, RoadKind.RAIL), false))
        assertEquals(AreaState.COMPLETE, Progress.state(area, streets, false))
    }

    @Test fun `without an index collected areas are started`() {
        assertEquals(AreaState.STARTED, Progress.state(area(AreaSum(streetMeters = 40.0), null), streets, false))
    }

    @Test fun `hardcore wants everything`() {
        val area = district(total = 10_000.0, firstDone = 9_500.0, secondDone = 9_500.0)
        assertEquals(AreaState.COMPLETE, Progress.state(area, streets, false))
        assertEquals(AreaState.STARTED, Progress.state(area, streets, true))
    }

    @Test fun `hardcore allows for the rounding of the index`() {
        val area = district(total = 10_000.0, firstDone = 9_999.0, secondDone = 9_999.0)
        assertEquals(AreaState.COMPLETE, Progress.state(area, streets, true))
        assertEquals(100, area.percent(RoadKind.STREET))
    }

    @Test fun `hardcore looks at every municipality`() {
        val area = district(total = 10_000.0, firstDone = 10_000.0, secondDone = 9_990.0)
        assertEquals(AreaState.STARTED, Progress.state(area, streets, true))
        assertEquals(99, area.percent(RoadKind.STREET))
    }

    @Test fun `hardcore counts municipalities without anything collected`() {
        val area = district(total = 10_000.0, firstDone = 10_000.0, secondDone = null)
        assertEquals(AreaState.STARTED, Progress.state(area, streets, true))
    }

    private fun shortRail(railDone: Double): AreaProgress {
        val total = mapOf(town to AreaSum(streetMeters = 100.0, railMeters = 1.5))
        val done = mapOf(town to AreaSum(streetMeters = 100.0, railMeters = railDone))
        return Progress.areas(done, total) { it }.single()
    }

    @Test fun `a kind shorter than the slack is not complete without a visit`() {
        val area = shortRail(0.0)
        assertEquals(setOf(RoadKind.STREET), area.full)
        assertEquals(0, area.percent(RoadKind.RAIL))
        assertEquals(AreaState.STARTED, Progress.state(area, setOf(RoadKind.STREET, RoadKind.RAIL), true))
    }

    @Test fun `a kind shorter than the slack is complete once collected`() {
        val area = shortRail(1.5)
        assertEquals(setOf(RoadKind.STREET, RoadKind.RAIL), area.full)
        assertEquals(AreaState.COMPLETE, Progress.state(area, setOf(RoadKind.STREET, RoadKind.RAIL), true))
    }

    @Test fun `percent is rounded down`() {
        assertEquals(29, area(AreaSum(streetMeters = 29.0), AreaSum(streetMeters = 100.0)).percent(RoadKind.STREET))
        assertEquals(99, area(AreaSum(streetMeters = 100.0), AreaSum(streetMeters = 100.0)).percent(RoadKind.STREET))
        assertNull(area(AreaSum(streetMeters = 29.0), null).percent(RoadKind.STREET))
    }

    @Test fun `sums are cut to the chosen kinds`() {
        val sum = AreaSum(100.0, 200.0, 300.0, 400.0, 4)
        assertEquals(AreaSum(pathMeters = 300.0), sum.only(setOf(RoadKind.PATH)))
        assertEquals(1000.0, sum.meters)
    }

    @Test fun `a municipality is judged by its streets if it has any`() {
        val all = RoadKind.entries.toSet()
        val village = area(AreaSum(streetMeters = 95.0), AreaSum(streetMeters = 100.0, pathMeters = 100.0))
        assertEquals(streets, Progress.judged(village, all))
        assertEquals(setOf(RoadKind.PATH), Progress.judged(village, setOf(RoadKind.PATH)))
        // A forest that belongs to no village.
        val forest = area(AreaSum(trackMeters = 100.0), AreaSum(trackMeters = 100.0))
        assertEquals(all, Progress.judged(forest, all))
        assertEquals(AreaState.COMPLETE, Progress.state(forest, Progress.judged(forest, all), false))
    }

    @Test fun `the areas within a larger one are the same as picked from all`() {
        val done = mapOf(town to AreaSum(streetMeters = 100.0), "09162000" to AreaSum(streetMeters = 4.0))
        val total = done + (neighbour to AreaSum(streetMeters = 50.0)) + ("08111000" to AreaSum(streetMeters = 9.0))
        val overview = Overview(done, total, emptyMap(), Totals(), emptySet())
        val states = overview.areas(AreaKeys::state)
        assertEquals(listOf("08", "09"), states.map { it.area })
        assertEquals(
            overview.areas(AreaKeys::district).filter { AreaKeys.state(it.area) == "09" },
            overview.areas(AreaKeys::district) { AreaKeys.state(it) == "09" },
        )
        assertEquals(listOf(neighbour, town), overview.areas({ it }) { AreaKeys.district(it) == "09182" }.map { it.area })
        val collected = Overview(done, null, emptyMap(), Totals(), emptySet())
        assertEquals(listOf(town), collected.areas({ it }) { AreaKeys.district(it) == "09182" }.map { it.area })
    }
}
