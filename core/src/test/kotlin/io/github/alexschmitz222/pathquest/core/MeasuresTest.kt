// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class MeasuresTest {
    private val meters = listOf(0.0, 849.6, 999.6, 12_345.0, 99_960.0, 1_234_567.0)

    @Test fun `lengths in German and English`() {
        assertEquals(
            listOf("0\u00A0m", "850\u00A0m", "1,0\u00A0km", "12,3\u00A0km", "100\u00A0km", "1.235\u00A0km"),
            meters.map { Measures.length(it, Locale.GERMANY) },
        )
        assertEquals(
            listOf("0\u00A0m", "850\u00A0m", "1.0\u00A0km", "12.3\u00A0km", "100\u00A0km", "1,235\u00A0km"),
            meters.map { Measures.length(it, Locale.US) },
        )
    }

    @Test fun `halves round up, nonsense is nothing`() {
        assertEquals("1.3\u00A0km", Measures.length(1250.0, Locale.US))
        assertEquals("0\u00A0m", Measures.length(-5.0, Locale.US))
        assertEquals("0\u00A0m", Measures.length(Double.NaN, Locale.US))
        assertEquals("0\u00A0m", Measures.length(Double.POSITIVE_INFINITY, Locale.US))
    }

    @Test fun `a goal has no decimal place`() {
        assertEquals("10\u00A0km", Measures.goal(10, Locale.GERMANY))
        assertEquals("1.000\u00A0km", Measures.goal(1000, Locale.GERMANY))
        assertEquals("1,000\u00A0km", Measures.goal(1000, Locale.US))
    }

    @Test fun `counts from a thousand on are grouped`() {
        assertEquals("999", Measures.count(999, Locale.US))
        assertEquals("1,000", Measures.count(1000, Locale.US))
        assertEquals("1.000", Measures.count(1000, Locale.GERMANY))
    }

    @Test fun `speed in kilometres per hour`() {
        assertEquals("52\u00A0km/h", Measures.speed(14.5, Locale.GERMANY))
        assertEquals("0\u00A0km/h", Measures.speed(Double.NaN, Locale.GERMANY))
    }

    @Test fun durations() {
        assertEquals("12:05", Measures.duration(725_000))
        assertEquals("1:02:45", Measures.duration(3_765_000))
        assertEquals("0:00", Measures.duration(-1_000))
    }
}
