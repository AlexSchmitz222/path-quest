// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

/** The only place that takes the key of an area apart. Germany: municipality 8 digits, district the first 5, state the first 2. */
object AreaKeys {
    fun district(municipality: String): String = prefix(municipality, 5)

    /** Of a municipality or a district. */
    fun state(area: String): String = prefix(area, 2)

    // Keys of other countries start with their letters (AT-70416) and are not taken apart yet.
    private fun prefix(key: String, length: Int) = if (key.firstOrNull()?.isDigit() == true) key.take(length) else key
}
