// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import kotlin.test.Test
import kotlin.test.assertEquals

class AreaKeysTest {
    @Test fun `district and state of a municipality, a district and a key from abroad`() {
        val keys = listOf("09182132", "09182", "AT-70416")
        assertEquals(listOf("09182", "09182", "AT-70416"), keys.map(AreaKeys::district))
        assertEquals(listOf("09", "09", "AT-70416"), keys.map(AreaKeys::state))
    }
}
