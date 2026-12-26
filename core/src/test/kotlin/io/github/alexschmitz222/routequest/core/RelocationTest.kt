// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RelocationTest {
    private val old = RoadFixture().apply { road(0 to 0, 50 to 0, 100 to 0, 150 to 0) }.file()
    private val lines = listOf(0, 1).map { old.line(it) }

    @Test fun `unchanged data finds the same pieces`() = assertEquals(setOf(0, 1), Relocation.find(old, lines))

    @Test fun `a new crossing and a small correction`() {
        val new = RoadFixture().apply {
            road(0 to 3, 35 to 3, 70 to 3)
            road(70 to 3, 100 to 3, 150 to 3)
            road(70 to 3, 70 to 60)
        }.file()
        assertEquals(setOf(0, 1, 2), Relocation.find(new, lines))
    }

    @Test fun `crossing and neighbouring roads stay uncollected`() {
        val new = RoadFixture().apply {
            road(50 to -4, 50 to 4)
            road(0 to 15, 100 to 15)
        }.file()
        assertTrue(Relocation.find(new, lines).isEmpty())
    }

    @Test fun `accompanying pieces are never returned`() {
        val new = RoadFixture().apply { road(0 to 0, 50 to 0, links = listOf(emptyList())) }.file()
        assertTrue(Relocation.find(new, lines).isEmpty())
    }

    @Test fun `a path close to a collected street stays uncollected`() {
        val new = RoadFixture().apply { road(0 to 4, 100 to 4, kind = RoadKind.PATH) }.file()
        assertTrue(Relocation.find(new, lines).isEmpty())
    }

    @Test fun `a railway stays collected when another of its tracks counts now`() {
        val before = RoadFixture().apply { road(0 to 0, 50 to 0, 100 to 0, kind = RoadKind.RAIL) }.file()
        val after = RoadFixture().apply {
            road(0 to 14, 50 to 14, 100 to 14, kind = RoadKind.RAIL)
            road(0 to 14, 50 to 14, 100 to 14)
            road(0 to 40, 50 to 40, 100 to 40, kind = RoadKind.RAIL)
        }.file()
        assertEquals(setOf(0, 1), Relocation.find(after, listOf(0, 1).map { before.line(it) }))
    }

    @Test fun `an unchanged piece keeps its state`() {
        val before = RoadFixture().apply {
            road(0 to 0, 50 to 0, 100 to 0)
            road(0 to 5, 100 to 5)
        }.file()
        val after = RoadFixture().apply {
            road(0 to 5, 100 to 5)
            road(0 to 2, 50 to 2, 100 to 2)
        }.file()
        assertEquals(setOf(1, 2), Relocation.find(after, listOf(0, 1).map { before.line(it) }, before))
    }

    @Test fun `without the old file a close neighbour of an unchanged piece stays uncollected`() {
        val file = RoadFixture().apply {
            road(0 to 0, 50 to 0, 100 to 0)
            road(0 to 5, 100 to 5)
        }.file()
        assertEquals(setOf(0, 1), Relocation.find(file, listOf(0, 1).map { file.line(it) }))
    }

    @Test fun `nothing collected`() = assertTrue(Relocation.find(old, emptyList()).isEmpty())
}
