// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RanksTest {
    @Test fun `ranks start at their threshold`() {
        assertEquals(listOf(0, 0, 1, 6), listOf(0.0, 9_999.0, 10_000.0, 10_000_000.0).map(Ranks::of))
    }

    @Test fun `missing metres to the next rank`() {
        assertEquals(1.0, Ranks.missingMeters(9_999.0))
        assertNull(Ranks.missingMeters(10_000_000.0))
    }

    @Test fun `share of the way to the next rank`() {
        assertEquals(listOf(0f, 0.5f, 0f, 1f), listOf(0.0, 5_000.0, 10_000.0, 20_000_000.0).map(Ranks::share))
    }
}
