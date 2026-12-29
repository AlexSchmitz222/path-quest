// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

/**
 * How much automatic recording looked for the position without recording: what it costs in the background. Only the sums of the
 * last day with a search and the day before it, never when or where. Days count from 1970, like the active days.
 */
data class SearchUse(private val days: List<Day> = emptyList()) {
    data class Day(val epochDay: Long, val searches: Int, val millis: Long) {
        /** Rounded up, so that a search is never told as 0 minutes. */
        val minutes: Int get() = ((millis + MINUTE - 1) / MINUTE).toInt()
    }

    fun on(epochDay: Long): Day = days.find { it.epochDay == epochDay } ?: Day(epochDay, 0, 0)

    /** One more search. Days that the clock has not reached yet are dropped too: it was set back. */
    fun plus(epochDay: Long, millis: Long): SearchUse {
        val day = on(epochDay)
        val sum = Day(epochDay, day.searches + 1, day.millis + millis.coerceAtLeast(0))
        return SearchUse(listOfNotNull(days.find { it.epochDay == epochDay - 1 }, sum))
    }

    /** As it is stored: never change it. */
    fun text(): String = days.joinToString(",") { "${it.epochDay}:${it.searches}:${it.millis}" }

    companion object {
        private const val MINUTE = 60_000L

        /** Null if it cannot be read. */
        fun of(text: String): SearchUse? {
            if (text.isEmpty()) return SearchUse()
            val days = text.split(',').map { day ->
                val parts = day.split(':').map { it.toLongOrNull()?.takeIf { number -> number >= 0 } ?: return null }
                if (parts.size != 3 || parts[1] > Int.MAX_VALUE) return null
                Day(parts[0], parts[1].toInt(), parts[2])
            }
            return SearchUse(days)
        }
    }
}
