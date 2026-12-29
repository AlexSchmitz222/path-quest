// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

/**
 * How often a recording asks for a position. By car and train the points lie about as far apart at any speed: with a fixed time
 * a fast journey cuts the bends, which loses roads and distance. On foot and by bicycle nothing changes, because there more
 * points only count the trembling of the reception as distance.
 */
class Pace(private val accuracy: Accuracy) {
    /** The highest speed of the last minute, or every traffic light would change it. Metres per second. */
    private var speed = 0.0
    private var speedAt = 0L

    /** [speed] as the recorder has it, null if it does not know; [now] as there. */
    fun heard(speed: Double?, now: Long) {
        if (speed == null || (speed < this.speed && now - speedAt < SLOWER_MILLIS)) return
        this.speed = speed
        speedAt = now
    }

    /** Never less often than [accuracy] says. */
    fun seconds(movement: Movement, charging: Boolean): Int {
        val longest = accuracy.seconds(movement)
        if (movement != Movement.CAR && movement != Movement.TRAIN) return longest
        val apart = if (charging) CHARGING_METERS else METERS
        val steps = STEPS.filter { it <= longest }
        return steps.firstOrNull { it * speed <= apart } ?: steps.last()
    }

    // Measured with simulated journeys: closer finds hardly more, and with poor reception it counts too much distance.
    private companion object {
        const val METERS = 75.0
        const val CHARGING_METERS = 40.0
        const val SLOWER_MILLIS = 60_000L

        /** Few steps, because every change is a new request to the receiver. */
        val STEPS = listOf(10, 5, 3, 2)
    }
}
