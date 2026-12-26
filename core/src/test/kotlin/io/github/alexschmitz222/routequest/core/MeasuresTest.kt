// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class MeasuresTest {
    private val meters = listOf(0.0, 849.6, 999.6, 12_345.0, 99_960.0, 1_234_567.0)

    @Test fun `lengths in German and English`() {
        assertEquals(
            listOf("0 m", "850 m", "1,0 km", "12,3 km", "100 km", "1.235 km"),
            meters.map { Measures.length(it, Locale.GERMANY) },
        )
        assertEquals(
            listOf("0 m", "850 m", "1.0 km", "12.3 km", "100 km", "1,235 km"),
            meters.map { Measures.length(it, Locale.US) },
        )
    }

    @Test fun `halves round up, nonsense is nothing`() {
        assertEquals("1.3 km", Measures.length(1250.0, Locale.US))
        assertEquals("0 m", Measures.length(-5.0, Locale.US))
        assertEquals("0 m", Measures.length(Double.NaN, Locale.US))
        assertEquals("0 m", Measures.length(Double.POSITIVE_INFINITY, Locale.US))
    }

    @Test fun `speed in kilometres per hour`() {
        assertEquals("52 km/h", Measures.speed(14.5, Locale.GERMANY))
        assertEquals("0 km/h", Measures.speed(Double.NaN, Locale.GERMANY))
    }

    @Test fun durations() {
        assertEquals("12:05", Measures.duration(725_000))
        assertEquals("1:02:45", Measures.duration(3_765_000))
        assertEquals("0:00", Measures.duration(-1_000))
    }
}
