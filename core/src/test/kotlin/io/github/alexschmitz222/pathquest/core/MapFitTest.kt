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
}
