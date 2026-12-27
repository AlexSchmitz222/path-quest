// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BatchingTest {
    private val batching = Batching()

    @Test fun `silence after asking for batches ends them`() {
        batching.requested(batched = true, now = 1_000)
        assertEquals(91_000, batching.nextCheck())
        batching.check(90_000)
        assertTrue(batching.allowed)
        batching.check(91_000)
        assertTrue(!batching.allowed)
        batching.requested(batched = false, now = 91_000)
        assertEquals(Long.MAX_VALUE, batching.nextCheck())
    }

    @Test fun `after a real batch a short silence is missing reception`() {
        batching.requested(batched = true, now = 0)
        for (second in listOf(10L, 20, 30)) batching.heard(second * 1000, now = 30_500)
        assertEquals(330_500, batching.nextCheck())
        batching.check(330_499)
        assertTrue(batching.allowed)
        // The next batch in time: everything is fine.
        batching.heard(320_000, now = 330_499)
        batching.check(330_500)
        assertTrue(batching.allowed)
        assertEquals(630_499, batching.nextCheck())
        // Also after the page was open in between.
        batching.requested(batched = false, now = 3_600_000)
        assertEquals(Long.MAX_VALUE, batching.nextCheck())
        batching.requested(batched = true, now = 3_700_000)
        assertEquals(4_000_000, batching.nextCheck())
    }

    /** The emulator with Android 17: six positions in one batch, then nothing for the rest of the way. */
    @Test fun `if nothing comes after the first batch the positions come one by one again`() {
        batching.requested(batched = true, now = 0)
        for (second in 5L..30 step 5) batching.heard(second * 1000, now = 30_500)
        batching.check(330_500)
        assertTrue(!batching.allowed)
    }

    @Test fun `positions in time prove nothing, another app may ask for them`() {
        batching.requested(batched = true, now = 0)
        for (second in 10L..60 step 10) batching.heard(second * 1000, now = second * 1000 + 300)
        assertEquals(150_300, batching.nextCheck())
        batching.check(150_300)
        assertTrue(!batching.allowed)
    }

    @Test fun `without batches there is nothing to check`() {
        assertEquals(Long.MAX_VALUE, batching.nextCheck())
        batching.requested(batched = false, now = 0)
        batching.heard(0, now = 60_000)
        batching.check(3_600_000)
        assertTrue(batching.allowed)
        // The late position from before proves nothing either.
        batching.requested(batched = true, now = 3_600_000)
        assertEquals(3_690_000, batching.nextCheck())
    }
}
