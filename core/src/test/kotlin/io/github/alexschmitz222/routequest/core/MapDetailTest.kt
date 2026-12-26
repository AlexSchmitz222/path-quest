// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import kotlin.test.Test
import kotlin.test.assertEquals

class MapDetailTest {
    @Test fun `below zoom 10 there are only districts`() {
        assertEquals(MapDetail.DISTRICTS, MapDetail.at(-1.0))
        assertEquals(MapDetail.DISTRICTS, MapDetail.at(0.0))
        assertEquals(MapDetail.DISTRICTS, MapDetail.at(9.999))
        assertEquals(MapDetail.COLLECTED, MapDetail.at(10.0))
        assertEquals(10, MapDetail.ROADS_FROM)
    }

    @Test fun `more roads the closer one looks`() {
        assertEquals(MapDetail.COLLECTED, MapDetail.at(11.9))
        assertEquals(MapDetail.MAJOR_STREETS, MapDetail.at(12.0))
        assertEquals(MapDetail.STREETS, MapDetail.at(13.0))
        assertEquals(MapDetail.ALL, MapDetail.at(14.0))
        assertEquals(MapDetail.ALL, MapDetail.at(22.0))
    }
}
