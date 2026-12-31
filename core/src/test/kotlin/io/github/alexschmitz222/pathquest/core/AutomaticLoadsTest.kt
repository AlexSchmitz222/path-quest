// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.test.Test
import kotlin.test.assertEquals

class AutomaticLoadsTest {
    private val loads = AutomaticLoads()

    @Test fun `what failed is tried again on the next occasion, not before`() {
        assertEquals(setOf("09162", "09182"), loads.next(setOf("09162", "09182")))
        assertEquals(emptySet<String>(), loads.next(setOf("09162", "09182")))
        loads.begin()
        assertEquals(setOf("09162", "09182"), loads.next(setOf("09162", "09182")))
    }

    @Test fun `a district that turns out to be needed only after another one was loaded follows at once`() {
        loads.next(setOf("09162"))
        assertEquals(setOf("09184"), loads.next(setOf("09184")))
        assertEquals(emptySet<String>(), loads.next(emptySet()))
    }
}
