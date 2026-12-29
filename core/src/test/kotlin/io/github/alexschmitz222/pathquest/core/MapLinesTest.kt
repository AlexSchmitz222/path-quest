// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.measureTime

class MapLinesTest {
    private val everywhere = MapArea(-9_000_000, -18_000_000, 9_000_000, 18_000_000)
    private val all = RoadKind.entries.toSet()

    private fun places(vararg p: Pair<Int, Int>) = p.flatMap { RoadFixture.e5(it).toList() }
    private fun line(vararg p: Pair<Int, Int>) = Line(RoadKind.STREET, places(*p))

    /** [count] pieces of 50 m eastwards, from [x], [y]. */
    private fun straight(count: Int, x: Int = 0, y: Int = 0) = (0 until count).map { line(x + 50 * it to y, x + 50 * it + 50 to y) }

    private fun cross() = straight(10, x = -250) + (0 until 10).map { line(0 to -250 + 50 * it, 0 to -200 + 50 * it) }

    @Test fun `size of a dp`() {
        assertEquals(12.79, MapLines.metersPerDp(12.0, 48.0), 0.02)
        assertEquals(MapLines.metersPerDp(13.0, 48.0), MapLines.tolerance(12.9, 48.0))
        assertEquals(1.2, MapLines.tolerance(18.0, 48.0))
    }

    @Test fun `a wider area keeps its middle`() {
        val area = MapArea(0, 0, 100, 200)
        assertEquals(MapArea(-25, -50, 125, 250), area.wider(0.25))
        assertTrue(area in area.wider(0.25))
        assertTrue(area.wider(0.25) !in area)
    }

    @Test fun `the area around lines`() {
        assertEquals(null, MapArea.around(emptyList()))
        assertEquals(
            MapArea(10, -5, 40, 30),
            MapArea.around(listOf(Line(RoadKind.STREET, listOf(10, 30, 20, 0)), Line(RoadKind.PATH, listOf(40, -5)))),
        )
    }

    @Test fun `the map goes to a road, not into the empty middle`() {
        assertEquals(null, MapTarget.of(emptyList()))
        val ring = listOf(Line(RoadKind.STREET, listOf(0, 0, 0, 100, 0, 200)), Line(RoadKind.PATH, listOf(100, 200, 70, 90, 100, 0)))
        assertEquals(MapTarget(MapArea(0, 0, 100, 200), 70, 90), MapTarget.of(ring))
        // In the north a degree of longitude is shorter: 60 of them are less than 40 of latitude.
        val north = 6_000_000
        val lines = listOf(Line(RoadKind.STREET, listOf(north + 40, 0, north - 40, 0)), Line(RoadKind.STREET, listOf(north, 60, north, -60)))
        assertEquals(60, MapTarget.of(lines)!!.lon)
    }

    @Test fun `a municipality is where its roads are`() {
        val fixture = RoadFixture()
        fixture.road(0 to 0, 40 to 0, municipality = 0)
        fixture.road(500 to 500, 540 to 500, municipality = 1)
        val file = fixture.file()
        val second = MapTarget.of(file, file.municipalities[1])!!
        assertEquals(MapArea.around(listOf(file.line(file.pieceCount - 1))), second.area)
        // Where nothing is collected the map would stay empty further away.
        assertEquals(MapDetail.MAJOR_STREETS, second.detail)
        assertEquals(null, MapTarget.of(file, "09182999"))
    }

    @Test fun `a straight road is one line`() {
        assertEquals(1, MapLines.collected(straight(20), everywhere, 5.0).size)
    }

    @Test fun `junctions split lines and a ring stays one closed line`() {
        assertEquals(4, MapLines.collected(cross(), everywhere, 5.0).size)
        val ring = listOf(
            line(0 to 0, 100 to 0), line(100 to 0, 100 to 100), line(100 to 100, 0 to 100), line(0 to 100, 0 to 0),
        )
        val joined = MapLines.collected(ring, everywhere, 5.0).single()
        assertEquals(10, joined.size)
        assertEquals(joined.take(2), joined.takeLast(2))
    }

    @Test fun `order and repetition do not matter`() {
        val expected = MapLines.collected(cross(), everywhere, 5.0)
        assertEquals(expected, MapLines.collected(cross().reversed(), everywhere, 5.0))
        val twice = cross() + cross().map { Line(it.kind, it.e5.chunked(2).reversed().flatten()) }
        assertEquals(expected, MapLines.collected(twice, everywhere, 5.0))
    }

    @Test fun `much collected stays below the limit`() {
        val lines = ArrayList<Line>()
        for (a in 0 until 150) for (b in 0 until 149) {
            lines += line(60 * b to 60 * a, 60 * b + 60 to 60 * a)
            lines += line(60 * a to 60 * b, 60 * a to 60 * b + 60)
        }
        var result = emptyList<List<Int>>()
        val time = measureTime { result = MapLines.collected(lines, everywhere, 10.0) }
        assertTrue(result.size in 1..MapLines.MAX_LINES, "${result.size} lines")
        assertTrue(time.inWholeMilliseconds < 2000, "$time")
    }

    @Test fun `lines that start outside the area are left out`() {
        val (south, west) = RoadFixture.e5(0 to 0)
        val area = MapArea(south - 10, west - 10, south + 10, west + 10)
        assertEquals(1, MapLines.collected(listOf(line(0 to 0, 500 to 0), line(500 to 500, 600 to 500)), area, 5.0).size)
    }

    private fun town() = RoadFixture().apply {
        road(0 to 0, 100 to 0, name = "Main", major = true)
        road(0 to 100, 100 to 100, name = "Side")
        road(0 to 200, 100 to 200, kind = RoadKind.TRACK)
        road(0 to 300, 100 to 300, kind = RoadKind.RAIL) // tram
        road(0 to 400, 100 to 400, kind = RoadKind.RAIL, major = true)
        road(0 to 5, 100 to 5, kind = RoadKind.PATH, links = listOf(listOf(0)))
    }.file()

    @Test fun `what is missing depends on the zoom`() {
        val file = town()
        fun count(detail: MapDetail, kinds: Set<RoadKind> = all) = MapLines.missing(file, kinds, detail, everywhere, 5.0).size
        assertEquals(2, count(MapDetail.MAJOR_STREETS))
        assertEquals(3, count(MapDetail.STREETS))
        assertEquals(5, count(MapDetail.ALL))
        assertEquals(2, count(MapDetail.ALL, setOf(RoadKind.RAIL)))
        assertEquals(0, count(MapDetail.COLLECTED))
        assertEquals(0, count(MapDetail.DISTRICTS))
        assertEquals(places(0 to 0, 100 to 0), MapLines.missing(file, all, MapDetail.MAJOR_STREETS, everywhere, 5.0).first())
        assertEquals(emptyList(), MapLines.missing(file, all, MapDetail.ALL, MapArea(0, 0, 1, 1), 5.0))
    }

    @Test fun `gaps of a street that is nearly finished`() {
        val file = RoadFixture().apply {
            road(*Array(21) { 50 * it to 0 }, name = "Long")
        }.file()
        val collected = (0 until 20).toSet() - setOf(2, 3, 7, 12, 13)
        assertEquals(
            listOf(places(100 to 0, 150 to 0, 200 to 0), places(350 to 0, 400 to 0), places(600 to 0, 650 to 0, 700 to 0)),
            MapLines.gaps(file, collected, everywhere),
        )
        assertEquals(emptyList(), MapLines.gaps(file, collected, MapArea(0, 0, 1, 1)))
    }

    @Test fun `the nearest counted road`() {
        val file = RoadFixture().apply {
            road(0 to 0, 100 to 0, name = "Main")
            road(0 to 8, 100 to 8, kind = RoadKind.PATH, links = listOf(listOf(0)))
        }.file()
        fun near(y: Int, within: Double): Int? {
            val (lat, lon) = RoadFixture.e5(50 to y)
            return MapLines.nearest(file, all, MapDetail.ALL, lat / RoadFile.E5, lon / RoadFile.E5, within)
        }
        assertEquals(0, near(-10, 20.0))
        assertNull(near(-10, 5.0))
        assertEquals(0, near(7, 20.0))
    }

    @Test fun `a section ends where collected and missing meet`() {
        val file = RoadFixture().apply { road(*Array(11) { 50 * it to 0 }) }.file()
        val collected = setOf(2, 3, 4, 5, 7)
        assertEquals(setOf(2, 3, 4, 5), MapLines.section(file, 3, collected))
        assertEquals(setOf(7), MapLines.section(file, 7, collected))
        assertEquals(setOf(6), MapLines.section(file, 6, collected))
        assertEquals(setOf(0, 1), MapLines.section(file, 1, collected))
        assertEquals(setOf(8, 9), MapLines.section(file, 9, collected))
    }

    @Test fun `a section of a missing road ends at the junction`() {
        val file = RoadFixture().apply {
            road(*Array(5) { 50 * it to 0 })
            road(*Array(5) { 200 + 50 * it to 0 })
        }.file()
        assertEquals(file.pieces(0).toSet(), MapLines.section(file, 1, emptySet()))
        assertEquals(file.pieces(1).toSet(), MapLines.section(file, file.pieces(1).last, emptySet()))
    }
}
