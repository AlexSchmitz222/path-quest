// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

/** How often a position is taken while recording. [id] is stored. */
enum class Accuracy(val id: String, private val car: Int, private val bike: Int, private val walk: Int) {
    SAVING("saving", 10, 6, 5),
    BALANCED("balanced", 5, 3, 3),
    PRECISE("precise", 2, 1, 1),
    ;

    fun seconds(movement: Movement): Int = when (movement) {
        Movement.CAR, Movement.TRAIN -> car
        Movement.BIKE -> bike
        Movement.WALK -> walk
    }

    companion object {
        /** All levels find nearly the same roads, so the one that is easiest on the battery comes first. */
        val DEFAULT = SAVING
        fun of(id: String): Accuracy? = entries.firstOrNull { it.id == id }
    }
}
