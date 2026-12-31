// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.test.Test
import kotlin.test.assertEquals

class ReadinessTest {
    @Test fun `without any problem it is ready`() = assertEquals(Readiness.READY, StandbyFacts().readiness)

    @Test fun `every problem has a state of its own`() {
        assertEquals(Readiness.ENDED, StandbyFacts(ended = true).readiness)
        assertEquals(Readiness.NOT_ALLOWED, StandbyFacts(allowed = false).readiness)
        assertEquals(Readiness.NO_SENSOR, StandbyFacts(sensorWorks = false).readiness)
        assertEquals(Readiness.INTERRUPTED, StandbyFacts(interrupted = true).readiness)
        assertEquals(Readiness.LOCATION_OFF, StandbyFacts(locationOn = false).readiness)
        assertEquals(Readiness.LOCATION_ASLEEP, StandbyFacts(locationAwake = false).readiness)
        assertEquals(Readiness.HELD, StandbyFacts(held = true).readiness)
    }

    @Test fun `of several problems the one counts that has to be solved first`() {
        // Every problem at once, then one less each time, in the order of the states.
        val states = (0..7).map { solved ->
            StandbyFacts(
                ended = solved < 1, allowed = solved >= 2, sensorWorks = solved >= 3, interrupted = solved < 4, locationOn = solved >= 5,
                locationAwake = solved >= 6, held = solved < 7,
            ).readiness
        }
        assertEquals(Readiness.entries, states)
    }
}
