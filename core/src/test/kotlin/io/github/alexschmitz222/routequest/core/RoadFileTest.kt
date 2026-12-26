// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RoadFileTest {
    private val fixture = RoadFixture().apply {
        road(0 to 0, 50 to 0, 100 to 0, name = "Waldstraße", major = true)
        road(0 to 8, 100 to 8, kind = RoadKind.PATH, modes = 4, links = listOf(listOf(0, 1)))
        road(100 to 0, 100 to -40, kind = RoadKind.TRACK, modes = 6, municipality = 1)
    }

    @Test fun `reads all columns`() {
        val f = fixture.file()
        assertEquals("09182", f.district)
        assertEquals(3, f.edgeCount)
        assertEquals(4, f.pieceCount)
        assertEquals("Waldstraße", f.name(0))
        assertNull(f.name(1))
        assertEquals(listOf(RoadKind.STREET, RoadKind.PATH, RoadKind.TRACK), (0..2).map { f.kind(it) })
        assertEquals("09182120", f.municipality(2))
        assertEquals(0..1, f.pieces(0))
        assertEquals(2, f.edge(3))
        assertEquals(50.0, f.meters(0), 1.0)
        assertEquals(listOf(true, false, false), (0..2).map { f.major(it) })
        assertTrue(f.allows(0, Movement.CAR) && f.allows(0, Movement.WALK))
        assertTrue(f.allows(2, Movement.BIKE) && !f.allows(2, Movement.CAR))
    }

    @Test fun `only trains use railways, and they use nothing else`() {
        val f = RoadFixture().apply {
            road(0 to 0, 100 to 0, kind = RoadKind.RAIL)
            road(0 to 0, 100 to 0)
        }.file()
        assertEquals(RoadKind.RAIL, f.kind(0))
        assertEquals(listOf(Movement.TRAIN), Movement.entries.filter { f.allows(0, it) })
        assertEquals(Movement.entries - Movement.TRAIN, Movement.entries.filter { f.allows(1, it) })
    }

    @Test fun `stored ids and their order stay`() =
        assertEquals(listOf("street", "track", "path", "rail"), RoadKind.entries.map { it.id })

    @Test fun `accompanying pieces stand for the street and are not counted`() {
        val f = fixture.file()
        assertContentEquals(intArrayOf(0, 1), f.counted(2))
        assertContentEquals(intArrayOf(1), f.counted(1))
        assertEquals(listOf(0, 1, 3), f.countedPieces().map { it.id })
    }

    @Test fun `finds the pieces of stored lines`() {
        val f = fixture.file()
        val stored = setOf(f.line(1), f.line(3), Line(RoadKind.PATH, f.line(0).e5), Line(RoadKind.STREET, listOf(1, 2, 3, 4)))
        assertEquals(setOf(1, 3), f.piecesOf(stored))
        assertTrue(f.piecesOf(emptySet()).isEmpty())
        assertTrue(f.piecesOf(setOf(f.line(2))).isEmpty(), "an accompanying piece")
        assertEquals(f.meters(1), f.line(1).meters(), 1e-9)
    }

    @Test fun `an empty district is fine`() = assertEquals(0, RoadFixture().file().pieceCount)

    @Test fun `a newer format says so`() =
        assertTrue(assertFailsWith<RoadFileException> { RoadFile.read(fixture.bytes(format = 2).inputStream()) }.newer)

    @Test fun `damaged files are rejected`() {
        val whole = fixture.bytes()
        for (bad in listOf(ByteArray(0), "hello".toByteArray(), whole.copyOf(whole.size / 2))) {
            assertFailsWith<RoadFileException> { RoadFile.read(bad.inputStream()) }
        }
    }
}
