// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import java.util.Locale

/** The languages the app is translated into, and which one it shows. */
object AppLanguages {
    /** One entry per `values*` folder. */
    val SHIPPED = listOf("de", "en")

    /**
     * The locale of everything that is shown (texts, dates, numbers): the language [chosen] in the app,
     * else the first of the [system] languages the app is translated into (with its region), else English. Android picks
     * the string resources the same way, so a French phone gets English texts with English dates.
     */
    fun locale(chosen: String?, system: List<Locale>): Locale =
        chosen?.takeIf { it in SHIPPED }?.let(Locale::forLanguageTag)
            ?: system.firstOrNull { it.language in SHIPPED }
            ?: Locale.ENGLISH
}
