// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

/** When the app looks for a newer release by itself. Times are milliseconds on the clock that runs since the device started. */
object UpdateTiming {
    const val PAUSE_MILLIS = 60 * 60_000L

    /**
     * Whether to ask when the app is opened. With automatic recording the process lives on for days, so "once per start" would
     * miss a release. [answered] is when GitHub last answered, null: not yet. A question without an answer does not count.
     */
    fun due(now: Long, answered: Long?): Boolean = answered == null || now - answered >= PAUSE_MILLIS
}
