// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.test.Test
import kotlin.test.assertEquals

class PaceTest {
    private fun seconds(kmh: Int?, movement: Movement, accuracy: Accuracy = Accuracy.SAVING, charging: Boolean = false): Int {
        val pace = Pace(accuracy)
        pace.heard(kmh?.let { it / 3.6 }, 0)
        return pace.seconds(movement, charging)
    }

    @Test fun `the faster a car or train, the more often`() {
        for (movement in listOf(Movement.CAR, Movement.TRAIN)) {
            assertEquals(listOf(10, 10, 5, 3, 2, 2), listOf(null, 20, 50, 80, 130, 300).map { seconds(it, movement) })
        }
    }

    @Test fun `on a charger more often still`() {
        assertEquals(listOf(10, 5, 2, 2), listOf(null, 25, 50, 130).map { seconds(it, Movement.CAR, charging = true) })
    }

    @Test fun `on foot and by bicycle the speed and the charger change nothing`() {
        for (movement in listOf(Movement.WALK, Movement.BIKE)) for (accuracy in Accuracy.entries) for (charging in listOf(false, true)) {
            for (kmh in listOf(null, 5, 45)) assertEquals(accuracy.seconds(movement), seconds(kmh, movement, accuracy, charging))
        }
    }

    @Test fun `never less often than the chosen accuracy`() {
        for (accuracy in Accuracy.entries) for (kmh in listOf(null, 0, 30, 60, 200)) {
            assertEquals(true, seconds(kmh, Movement.CAR, accuracy) <= accuracy.seconds(Movement.CAR))
        }
    }

    @Test fun `a traffic light changes nothing, a minute of slow driving does`() {
        val pace = Pace(Accuracy.SAVING)
        pace.heard(14.0, 0)
        for (now in 10_000L until 60_000 step 10_000) pace.heard(0.0, now)
        pace.heard(null, 90_000)
        assertEquals(5, pace.seconds(Movement.CAR, false))
        pace.heard(0.0, 60_000)
        assertEquals(10, pace.seconds(Movement.CAR, false))
        pace.heard(30.0, 61_000)
        assertEquals(2, pace.seconds(Movement.CAR, false))
    }
}
