// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MapFitTest {
    private fun germany(width: Double, height: Double) = MapFit.zoom(47.27, 5.87, 55.06, 15.05, width, height)

    @Test fun `the whole world is one tile at zoom 0 and two at zoom 1`() {
        assertEquals(0.0, MapFit.zoom(-85.0511, -180.0, 85.0511, 180.0, 512.0, 512.0), 0.001)
        assertEquals(1.0, MapFit.zoom(-85.0511, -180.0, 85.0511, 180.0, 1024.0, 1024.0), 0.001)
    }

    @Test fun `the tighter side decides`() {
        assertEquals(germany(360.0, 400.0), germany(2000.0, 400.0))
        assertEquals(germany(300.0, 800.0), germany(300.0, 2000.0))
        assertTrue(germany(360.0, 400.0) < germany(360.0, 460.0))
    }

    @Test fun `Germany on a small phone`() {
        // Seen in the emulator: at 4.7 its north and south were cut off in a map 440 dp high.
        assertTrue(germany(360.0, 440.0) in 4.5..4.7)
    }

    @Test fun `what is in sight at a zoom just fits at that zoom`() {
        val area = MapFit.area(48.14, 11.58, 12.0, 411.0, 600.0)
        fun degrees(value: Int) = value / RoadFile.E5
        val zoom = MapFit.zoom(degrees(area.south), degrees(area.west), degrees(area.north), degrees(area.east), 411.0, 600.0)
        assertEquals(12.0, zoom, 0.01)
        assertEquals(11.58, (degrees(area.west) + degrees(area.east)) / 2, 0.0001)
        assertTrue(area.contains((48.14 * RoadFile.E5).toInt(), (11.58 * RoadFile.E5).toInt()))
    }

    @Test fun `one zoom closer shows half as much`() {
        val far = MapFit.area(48.14, 11.58, 12.0, 411.0, 600.0)
        val near = MapFit.area(48.14, 11.58, 13.0, 411.0, 600.0)
        assertTrue(near in far)
        assertEquals(0.5, (near.east - near.west).toDouble() / (far.east - far.west), 0.001)
        assertEquals(0.5, (near.north - near.south).toDouble() / (far.north - far.south), 0.001)
    }
}
