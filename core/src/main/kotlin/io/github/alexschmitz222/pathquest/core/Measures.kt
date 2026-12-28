// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

/** Lengths, counts, speeds and durations as the whole app writes them. The units are the same in all shipped languages. */
object Measures {
    /** Never broken: a unit alone on the next line reads badly. */
    private const val SPACE = '\u00A0'

    fun length(meters: Double, locale: Locale): String {
        val whole = Math.round(positive(meters))
        if (whole < 1000) return "${number(whole, 0, locale)}${SPACE}m"
        val kilometers = BigDecimal.valueOf(whole, 3)
        // Decided after rounding: 99 960 m is "100 km", not "100,0 km".
        val digits = if (kilometers.setScale(1, RoundingMode.HALF_UP) < BigDecimal(100)) 1 else 0
        return "${number(kilometers, digits, locale)}${SPACE}km"
    }

    /** A goal in whole kilometres: "10 km", where [length] writes the measured "10,0 km". */
    fun goal(kilometers: Int, locale: Locale): String = "${number(kilometers, 0, locale)}${SPACE}km"

    fun count(count: Int, locale: Locale): String = number(count, 0, locale)

    fun speed(metersPerSecond: Double, locale: Locale): String = "${number(positive(metersPerSecond) * 3.6, 0, locale)}${SPACE}km/h"

    fun duration(millis: Long): String {
        val total = maxOf(0, millis) / 1000
        val hours = total / 3600
        val minutes = total / 60 % 60
        val seconds = total % 60
        return if (hours > 0) {
            "%d:%02d:%02d".format(Locale.ROOT, hours, minutes, seconds)
        } else {
            "%d:%02d".format(Locale.ROOT, minutes, seconds)
        }
    }

    private fun positive(value: Double) = if (value.isFinite() && value > 0) value else 0.0

    private fun number(value: Any, digits: Int, locale: Locale): String = NumberFormat.getInstance(locale).apply {
        roundingMode = RoundingMode.HALF_UP
        minimumFractionDigits = digits
        maximumFractionDigits = digits
    }.format(value)
}
