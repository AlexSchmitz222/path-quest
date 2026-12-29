// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UpdateTimingTest {
    @Test fun `without an answer every opening asks`() {
        assertTrue(UpdateTiming.due(0, null))
        assertTrue(UpdateTiming.due(5_000, null))
    }

    @Test fun `after an answer the app is quiet for an hour`() {
        assertFalse(UpdateTiming.due(1_000, 1_000))
        assertFalse(UpdateTiming.due(1_000 + UpdateTiming.PAUSE_MILLIS - 1, 1_000))
    }

    @Test fun `an app that was never closed asks again the same day`() {
        assertTrue(UpdateTiming.due(1_000 + UpdateTiming.PAUSE_MILLIS, 1_000))
        assertTrue(UpdateTiming.due(1_000 + 3 * UpdateTiming.PAUSE_MILLIS, 1_000))
    }
}
