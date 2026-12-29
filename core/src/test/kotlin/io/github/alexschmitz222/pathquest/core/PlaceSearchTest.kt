// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlaceSearchTest {
    private val outline = listOf(listOf(Ring(doubleArrayOf(0.0, 0.0, 1.0), doubleArrayOf(0.0, 1.0, 1.0))))
    private val districts = Districts(
        listOf(
            District("09162", "München", DistrictType.CITY, outline),
            District("09182", "Miesbach", null, outline),
            District("09184", "München", DistrictType.COUNTY, outline),
            District("09273", "Kelheim", null, outline),
            District("10046", "St. Wendel", null, outline),
        ),
    )

    private fun region(id: String, vararg places: Pair<String, Double>) = id to RoadRegion(
        id, "", 1, "",
        places.withIndex().associate { (i, it) -> "$id%03d".format(i + 1) to Municipality(it.first, AreaSum(streetMeters = it.second)) },
    )

    private val index = RoadIndex(
        mapOf(
            region("09162", "München" to 900.0),
            region("09182", "Miesbach" to 50.0, "Tegernsee" to 20.0, "Neustadt" to 5.0, "Bad Neustadt" to 90.0),
            region("09184", "Garching b.München" to 30.0, "Unterföhring" to 10.0, "Münchhausen" to 1.0),
            region("09273", "Neustadt a.d.Donau" to 40.0, "Saal a. d. Donau" to 8.0, "Neustadt" to 7.0, "Altneustadt" to 95.0),
            region("10046", "Sankt Wendel" to 60.0, "Stuttgart" to 5.0),
        ),
        null,
    )
    private val search = PlaceSearch(districts, index)

    private fun names(query: String, limit: Int = 20) = search.find(query, limit).map { it.name }

    @Test fun `a district comes with its municipality of the same name`() {
        assertEquals(listOf(Place("Miesbach", "09182", null), Place("Miesbach", "09182", "09182001")), search.find("miesbach", 20))
    }

    @Test fun `umlauts, accents and capitals do not matter`() {
        for (query in listOf("münchen", "MUENCHEN", " Mu\u0308nchen ")) {
            // The city is there once, although it is a district and a municipality.
            assertEquals(listOf("09162", "09184", "09184"), search.find(query, 20).map { it.district }, query)
        }
        assertEquals(listOf("Unterföhring"), names("foehr"))
        assertEquals("lodz strasse", PlaceSearch.plain("Łódź-Straße"))
    }

    @Test fun `short and long spellings are the same`() {
        for (query in listOf("St. Wendel", "st wendel", "Sankt Wendel", "St.Wendel")) {
            assertEquals(listOf("St. Wendel", "Sankt Wendel"), names(query), query)
        }
        // Not yet a "Sankt": it may become "Stuttgart".
        assertEquals("Stuttgart", names("st").first())
        assertTrue("St. Wendel" !in names("st"))
        for (query in listOf("saal an der donau", "Saal a.d.Donau", "saal a. d. d")) assertEquals(listOf("Saal a. d. Donau"), names(query), query)
        assertEquals("ruhstorf im wald", PlaceSearch.plain("Ruhstorf i.Wald"))
        assertEquals("berg bei neumarkt in der opf", PlaceSearch.plain("Berg b.Neumarkt i.d.OPf."))
    }

    @Test fun `the whole name comes first, then its beginning, a word in it and the rest`() {
        val found = search.find("neustadt", 20)
        assertEquals(listOf("Neustadt", "Neustadt", "Neustadt a.d.Donau", "Bad Neustadt", "Altneustadt"), found.map { it.name })
        // The same name twice: told apart by the district, the larger one first.
        assertEquals(listOf("09273", "09182"), found.take(2).map { it.district })
        assertEquals(2, names("neustadt", limit = 2).size)
    }

    @Test fun `without an index there are only districts`() {
        assertEquals(listOf(Place("Miesbach", "09182", null)), PlaceSearch(districts, null).find("mies", 20))
    }

    @Test fun `nothing is found for nothing`() {
        for (query in listOf("", "  ", ".-(", "xyz")) assertTrue(search.find(query, 20).isEmpty(), query)
    }
}
