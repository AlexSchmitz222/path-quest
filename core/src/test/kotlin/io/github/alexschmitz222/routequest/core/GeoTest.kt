// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import kotlin.test.Test
import kotlin.test.assertEquals

class GeoTest {
    @Test fun `one degree of latitude`() = assertEquals(111_194.93, Geo.distance(0.0, 0.0, 1.0, 0.0), 0.1)

    @Test fun `one degree of longitude at 60 degrees`() = assertEquals(55_596.93, Geo.distance(60.0, 0.0, 60.0, 1.0), 0.1)

    @Test fun `opposite points are not NaN`() = assertEquals(20_015_086.8, Geo.distance(0.0, 0.0, 0.0, 180.0), 0.1)

    @Test fun `the same point`() = assertEquals(0.0, Geo.distance(48.0, 11.0, 48.0, 11.0), 0.1)
}
