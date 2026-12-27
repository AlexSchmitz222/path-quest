// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class DistrictsTest {
    private val shipped = Districts.parse(File("../app/src/main/assets/districts.json").readText())

    @Test fun `all districts of Germany are there`() {
        assertEquals(401, shipped.all.size)
        assertEquals(401, shipped.all.map { it.id }.toSet().size)
        assertEquals(true, shipped.all.all { it.id.matches(Regex("[0-9]{5}")) })
        assertEquals("© BKG (VG250), dl-de/by-2-0; simplified", shipped.attribution)
    }

    @Test fun `districts of the same name are told apart, all others have no type`() {
        for ((name, same) in shipped.all.groupBy { it.name }) {
            assertEquals(if (same.size == 1) listOf(null) else listOf(DistrictType.CITY, DistrictType.COUNTY), same.sortedBy { it.id }.map { it.type }, name)
        }
        assertEquals(DistrictType.CITY, shipped.of("09162")?.type)
        assertNull(shipped.of("99999"))
    }

    @Test fun `finds the district of a place and its neighbours near the border`() {
        assertEquals(listOf("09162"), shipped.near(48.1372, 11.5756).map { it.id }) // Marienplatz
        assertEquals(listOf("09182"), shipped.near(47.7890, 11.8340).map { it.id }) // Miesbach
        assertEquals(setOf("09162", "09184"), shipped.near(48.1100, 11.7230).map { it.id }.toSet()) // eastern edge of Munich
        assertEquals(emptyList(), shipped.near(48.2082, 16.3738)) // Vienna
    }

    @Test fun `margin and holes`() {
        // A square of 1 degree with a hole in the middle, at the equator.
        fun square(a: Double, b: Double) = Ring(doubleArrayOf(a, a, b, b), doubleArrayOf(a, b, b, a))
        val district = District("00001", "X", null, listOf(listOf(square(0.0, 1.0), square(0.4, 0.6))))
        assertEquals(true, district.near(0.2, 0.2, 0.0))
        assertEquals(false, district.near(0.5, 0.5, 1000.0))
        assertEquals(true, district.near(0.5, 0.405, 1000.0)) // 556 m inside the hole
        assertEquals(true, district.near(-0.008, 0.5, 1000.0)) // 890 m outside
        assertEquals(false, district.near(-0.010, 0.5, 1000.0)) // 1112 m outside
    }

    @Test fun `finds the districts that show up in an area`() {
        assertEquals(listOf("09162"), shipped.within(MapArea.of(48.135, 11.570, 48.140, 11.580)).map { it.id })
        assertEquals(setOf("09162", "09184"), shipped.within(MapArea.of(48.105, 11.718, 48.115, 11.728)).map { it.id }.toSet())
    }

    @Test fun `rejects other versions`() {
        assertFailsWith<JsonException> { Districts.parse("""{"version":2}""") }
        assertFailsWith<JsonException> { Districts.parse("[]") }
    }
}
