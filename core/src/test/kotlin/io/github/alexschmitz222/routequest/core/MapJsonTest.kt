// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class MapJsonTest {
    private fun features(json: String) = ((Json.parse(json) as Map<*, *>)["features"] as List<*>).map { it as Map<*, *> }

    @Test fun `lines are longitude first`() {
        val before = Locale.getDefault()
        Locale.setDefault(Locale.GERMANY)
        try {
            val feature = features(MapJson.lines(listOf(listOf(4_778_100, 1_183_400, -4_778_200, 1_183_450)))).single()
            assertEquals(listOf(listOf(11.834, 47.781), listOf(11.8345, -47.782)), (feature["geometry"] as Map<*, *>)["coordinates"])
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test fun `nothing to draw is a valid document`() {
        assertEquals(MapJson.EMPTY, MapJson.lines(emptyList()))
        assertEquals(emptyList(), features(MapJson.EMPTY))
    }

    @Test fun `districts carry id and state and closed rings`() {
        val ring = Ring(doubleArrayOf(0.0, 0.0, 1.0), doubleArrayOf(0.0, 2.0, 2.0))
        val feature = features(MapJson.districts(listOf(District("09182", "X", null, listOf(listOf(ring))))) { "started" }).single()
        assertEquals(mapOf("id" to "09182", "state" to "started"), feature["properties"])
        val coordinates = ((feature["geometry"] as Map<*, *>)["coordinates"] as List<*>)
        assertEquals(listOf(listOf(listOf(listOf(0.0, 0.0), listOf(2.0, 0.0), listOf(2.0, 1.0), listOf(0.0, 0.0)))), coordinates)
    }

    @Test fun `a point is longitude first`() {
        val feature = features(MapJson.point(47.781, 11.834)).single()
        assertEquals(listOf(11.834, 47.781), (feature["geometry"] as Map<*, *>)["coordinates"])
    }
}
