// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

/**
 * How often a position is taken while recording. [id] is stored. [lasting]: after a search in vain, a movement has to go on for so
 * many seconds until [AutoStart] searches again; null: any movement does. Longer saves battery at home, but a recording begins later.
 */
enum class Accuracy(val id: String, private val car: Int, private val bike: Int, private val walk: Int, val lasting: Int?) {
    SAVING("saving", 10, 6, 5, lasting = 60),
    BALANCED("balanced", 5, 3, 3, lasting = 30),
    PRECISE("precise", 2, 1, 1, lasting = null),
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
