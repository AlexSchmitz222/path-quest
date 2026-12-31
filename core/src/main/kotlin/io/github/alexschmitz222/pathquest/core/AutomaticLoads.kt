// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

/**
 * Which districts the app asks for by itself: each one once per occasion, such as opening the app. So a failure is not repeated over
 * and over, but a single one, as without a connection, does not stop the automatic loading for good either.
 */
class AutomaticLoads {
    private val asked = HashSet<String>()

    /** A new occasion: whatever is still missing may be asked for again. */
    fun begin() = asked.clear()

    /** Those of [missing] to ask for now; they count as asked for from here on. */
    fun next(missing: Set<String>): Set<String> = (missing - asked).also { asked += it }
}
