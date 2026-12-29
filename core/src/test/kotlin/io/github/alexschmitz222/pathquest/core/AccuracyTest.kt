// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AccuracyTest {
    @Test fun `the default saves battery`() {
        assertEquals(Accuracy.SAVING, Accuracy.DEFAULT)
        assertEquals(listOf(10, 6, 5, 10), Movement.entries.map { Accuracy.SAVING.seconds(it) })
    }

    @Test fun `the more precise, the sooner a movement counts as a journey`() =
        assertEquals(listOf(60, 30, null), Accuracy.entries.map { it.lasting })

    @Test fun `stored ids stay`() {
        assertEquals(listOf("saving", "balanced", "precise"), Accuracy.entries.map { it.id })
        assertEquals(Accuracy.PRECISE, Accuracy.of("precise"))
        assertNull(Accuracy.of("x"))
    }
}
