// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import io.github.alexschmitz222.routequest.core.Line

/** What the app celebrates; one instance in [RouteQuestApp]. Call it from what the user does, never from the recording service. */
class Celebrations {
    internal var big by mutableIntStateOf(0)
    internal var bigPlayed by mutableIntStateOf(0)
    internal var small by mutableIntStateOf(0)
    internal var smallPlayed by mutableIntStateOf(0)
    /** Whether the roads are glowing right now, and then whether it is the great glow. */
    internal var glowing by mutableStateOf<Boolean?>(null)

    /** The collected lines for the glow; package 8 delivers them. */
    var roads: suspend () -> Collection<Line> = { emptyList() }

    /** A new sticker, a new rank or a finished district: all the confetti, with the horn. */
    fun big() { big++ }

    /** A recording was kept or a street finished: a little confetti without a sound. */
    fun small() { small++ }

    /** The hidden surprise: the collected roads light up. Does nothing while they already do. */
    fun glow(great: Boolean = false) { if (glowing == null) glowing = great }
}

/** Draws over everything else; the last element of the main screen. */
@Composable
fun CelebrationLayer() {
    val app = LocalContext.current.app
    val settings = app.settings
    val now = app.celebrations
    // Without the game its switches are hidden, so what they stand for has to stay off.
    val confetti = settings.game && settings.confetti
    Confetti(now.big, now.bigPlayed, settings.game && settings.celebrationSound, confetti) { now.bigPlayed = it }
    Confetti(now.small, now.smallPlayed, sound = false, enabled = confetti, small = true) { now.smallPlayed = it }
    GlowLayer()
}

/** A short vibration when something is done, if the user wants it. */
@Composable
fun rememberTick(): () -> Unit {
    val haptic = LocalHapticFeedback.current
    val settings = LocalContext.current.app.settings
    return { if (settings.haptics) haptic.performHapticFeedback(HapticFeedbackType.Confirm) }
}
