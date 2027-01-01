// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

/**
 * Whether automatic recording would really begin one now, or the first reason why not. ENDED: Android ended the app and does not let it
 * start again by itself. INTERRUPTED: a recording by hand waits to be resumed. LOCATION_ASLEEP: the battery saver switches the
 * location off while the screen is dark. HELD: not on the journey that was just stopped. The app stores the names: never change them.
 */
enum class Readiness { ENDED, NOT_ALLOWED, NO_SENSOR, INTERRUPTED, LOCATION_OFF, LOCATION_ASLEEP, HELD, READY }

/** What was looked at. Only a problem has to be told. */
class StandbyFacts(
    private val ended: Boolean = false,
    private val allowed: Boolean = true,
    private val sensorWorks: Boolean = true,
    private val interrupted: Boolean = false,
    private val locationOn: Boolean = true,
    private val locationAwake: Boolean = true,
    private val held: Boolean = false,
) {
    val readiness: Readiness
        get() = when {
            ended -> Readiness.ENDED
            !allowed -> Readiness.NOT_ALLOWED
            !sensorWorks -> Readiness.NO_SENSOR
            interrupted -> Readiness.INTERRUPTED
            !locationOn -> Readiness.LOCATION_OFF
            !locationAwake -> Readiness.LOCATION_ASLEEP
            held -> Readiness.HELD
            else -> Readiness.READY
        }
}
