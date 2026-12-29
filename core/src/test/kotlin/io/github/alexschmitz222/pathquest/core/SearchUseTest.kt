// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SearchUseTest {
    @Test fun `searches of a day add up, and only the day before stays`() {
        val use = SearchUse().plus(100, 60_000).plus(101, 90_000).plus(101, 30_001)
        assertEquals(SearchUse.Day(101, 2, 120_001), use.on(101))
        assertEquals(3, use.on(101).minutes)
        assertEquals(1, use.on(100).searches)
        assertEquals(SearchUse.Day(100, 0, 0), use.plus(102, 1000).on(100))
        assertEquals(0, use.plus(110, 1000).on(101).searches)
    }

    @Test fun `a clock that was set back starts again`() {
        val use = SearchUse().plus(100, 60_000).plus(50, 60_000)
        assertEquals(0, use.on(100).searches)
        assertEquals(1, use.on(50).searches)
        assertEquals(0, SearchUse().plus(5, -10).on(5).millis)
    }

    @Test fun `a day without a search is zero, a short search is one minute`() {
        assertEquals(0, SearchUse().on(7).minutes)
        assertEquals(1, SearchUse().plus(7, 1).on(7).minutes)
    }

    @Test fun `the stored text stays readable`() {
        val use = SearchUse().plus(20451, 2_460_000).plus(20452, 61_000)
        assertEquals("20451:1:2460000,20452:1:61000", use.text())
        assertEquals(use, SearchUse.of("20451:1:2460000,20452:1:61000"))
        assertEquals(SearchUse(), SearchUse.of(SearchUse().text()))
    }

    @Test fun `junk is not read`() {
        for (text in listOf("x", "1:2", "1:2:3:4", "1:-2:3", "1:2:3,", "1:99999999999:3")) assertNull(SearchUse.of(text), text)
    }
}
