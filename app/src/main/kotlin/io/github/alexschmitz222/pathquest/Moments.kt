// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.content.Context
import android.text.format.DateFormat
import android.text.format.DateUtils
import io.github.alexschmitz222.pathquest.core.Dates
import java.text.SimpleDateFormat
import java.util.Date

// Moments of the last days, in the language of the context and with 12 or 24 hours as Android is set.

/** From then on a weekday could be mistaken for the next one. */
private const val WEEKDAY_MILLIS = 6 * DateUtils.DAY_IN_MILLIS

/** "8:12". */
internal fun Context.clockTime(millis: Long): String = DateFormat.getTimeFormat(this).format(Date(millis))

/** "Tue 8:12", or only the date if it is longer ago. */
internal fun Context.dayAndTime(millis: Long): String {
    val locale = resources.configuration.locales[0]
    if (System.currentTimeMillis() - millis >= WEEKDAY_MILLIS) return Dates.date(millis, locale)
    val parts = if (DateFormat.is24HourFormat(this)) "EEEHHmm" else "EEEhmma"
    return SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, parts), locale).format(Date(millis))
}

/** [clockTime] for today, [dayAndTime] for everything before. */
internal fun Context.moment(millis: Long): String = if (DateUtils.isToday(millis)) clockTime(millis) else dayAndTime(millis)
