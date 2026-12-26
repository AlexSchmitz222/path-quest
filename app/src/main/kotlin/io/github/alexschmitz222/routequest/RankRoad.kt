// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest

import android.media.AudioTrack
import androidx.annotation.StringRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.random.Random

@StringRes
fun rankName(rank: Int): Int =
    intArrayOf(R.string.rank_0, R.string.rank_1, R.string.rank_2, R.string.rank_3, R.string.rank_4, R.string.rank_5, R.string.rank_6)[rank]

/** The colour of the app icon at a rank ("Rank as app icon"). */
private fun rankColour(rank: Int): Int = intArrayOf(
    R.color.ic_launcher_rank0, R.color.ic_launcher_rank1, R.color.ic_launcher_rank2, R.color.ic_launcher_rank3,
    R.color.ic_launcher_rank4, R.color.ic_launcher_rank5, R.color.ic_launcher_rank6,
)[rank]

/**
 * The ranks as a road: the stops reached are filled, the current one shows its vehicle with the road moving under it, the last
 * one is the finish. [from] says where a rank starts ("from 50 km"), [share] how far the way to the next one is done and
 * [missing] what is left. Tapping the vehicle plays its sound.
 */
@Composable
fun RankRoad(current: Int, from: List<String>, share: Float, missing: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val settings = context.app.settings
    val motion = rememberMotion()
    // Now and then the car is a police car and the lorry an ambulance.
    val vehicle = remember(current) { rankVehicle(current, surprise = Random.nextInt(4) == 0) }
    var playing by remember { mutableStateOf<AudioTrack?>(null) }
    fun stop() { playing?.let { runCatching { it.stop(); it.release() } }; playing = null }
    DisposableEffect(Unit) { onDispose { stop() } }
    val still = remember { mutableStateOf(0f) }
    val arrived = current == from.lastIndex
    // Without a moving road there is no animation at all, which would only cost battery.
    val moving = motion && !arrived
    val shift = if (moving) loop(1f, 900) else still
    val blink = if (moving) loop(10f, 10_000) else still
    val done = MaterialTheme.colorScheme.primary
    val open = MaterialTheme.colorScheme.outlineVariant
    val band = MaterialTheme.colorScheme.onSurface.copy(alpha = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) 0.26f else 0.16f)
    Column(modifier) {
        for (rank in from.indices) {
            val here = rank == current
            // The road runs from the dot before to the dot after, in up to three pieces with one stripe pattern and one fade.
            val hereHeight = if (arrived) 116.dp else 176.dp
            val lead = if (current > 0) 46.dp else 0.dp
            val tail = if (arrived) 0.dp else 8.dp
            val total = lead + hereHeight + tail
            // The row grows with large text; the line fills it, the road keeps its measures.
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).heightIn(min = if (here) hereHeight else 72.dp)) {
                Box(Modifier.width(64.dp).fillMaxHeight()) {
                    if (here) {
                        Box(Modifier.width(64.dp).height(hereHeight)) {
                            RoadPiece(0.dp, if (arrived) 43.dp else hereHeight, lead, total, shift, done, band, fadeEnd = !arrived, moving = moving, finish = arrived)
                        }
                        VehicleIcon(
                            vehicle, blink.value,
                            Modifier.align(Alignment.TopCenter).offset(y = 28.dp).size(48.dp, 78.dp)
                                // No ripple: it is a little extra, not a button to look at.
                                .clickable(
                                    remember { MutableInteractionSource() }, indication = null, enabled = settings.vehicleSounds,
                                    role = Role.Button, onClickLabel = stringResource(R.string.vehicle_play),
                                ) { stop(); playing = playVehicleSound(context, vehicle) },
                        )
                    } else {
                        if (rank > 0 && rank - 1 != current) Box(Modifier.align(Alignment.TopCenter).width(4.dp).height(18.dp).background(if (rank <= current) done else open))
                        if (rank < from.lastIndex && rank + 1 != current) {
                            Box(Modifier.align(Alignment.TopCenter).padding(top = 17.dp).width(4.dp).fillMaxHeight().background(if (rank < current) done else open))
                        }
                        if (rank == current - 1) RoadPiece(26.dp, 72.dp, 0.dp, total, shift, done, band, fadeEnd = !arrived, moving = moving)
                        if (rank == current + 1) RoadPiece(0.dp, tail, lead + hereHeight, total, shift, done, band, moving = moving)
                        Box(Modifier.align(Alignment.TopCenter).padding(top = Spacing.small).size(18.dp).background(if (rank < current) done else open, CircleShape))
                    }
                }
                Column(Modifier.weight(1f).padding(start = Spacing.small, bottom = Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                        if (settings.rankIcon) Box(Modifier.size(12.dp).background(colorResource(rankColour(rank)), CircleShape))
                        Text(
                            stringResource(rankName(rank)),
                            style = if (here) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                            color = if (rank <= current) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        if (here) stringResource(R.string.rank_here, from[rank]) else from[rank],
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (here && missing != null) {
                        ProgressBar(share, Modifier.padding(top = Spacing.tiny))
                        Text(missing, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun loop(to: Float, millis: Int): State<Float> =
    rememberInfiniteTransition(label = "road").animateFloat(0f, to, infiniteRepeatable(tween(millis, easing = LinearEasing)), label = "road")

/**
 * One piece of the road of the rank page, from [from] to [to] (dp from the top of its row). [startS] is how far along the whole
 * road ([total] long) the piece starts, so that stripes and fade of the pieces fit together.
 */
@Composable
private fun RoadPiece(
    from: Dp, to: Dp, startS: Dp, total: Dp, shift: State<Float>, stripes: Color, band: Color,
    fadeEnd: Boolean = true, moving: Boolean = true, finish: Boolean = false,
) {
    Canvas(Modifier.fillMaxSize()) {
        val x = size.width / 2f
        val f = from.toPx(); val t = to.toPx(); val whole = total.toPx()
        val origin = f - startS.toPx()
        val edge = 40.dp.toPx() / whole
        fun fading(colour: Color) = Brush.verticalGradient(
            0f to colour.copy(alpha = 0f), edge to colour, 1f - edge to colour, 1f to colour.copy(alpha = if (fadeEnd) 0f else 1f), startY = origin, endY = origin + whole,
        )
        drawLine(fading(band), Offset(x, f), Offset(x, t), 34.dp.toPx())
        val period = 36.dp.toPx()
        drawLine(
            fading(stripes), Offset(x, f), Offset(x, t), 3.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(period * 0.5f, period * 0.5f), (if (moving) shift.value * period else 0f) + startS.toPx()),
        )
        if (finish) {
            // The goal: a chequered square that the vehicle stands on.
            val cell = 8.dp.toPx()
            for (row in 0..5) for (col in 0..7) {
                drawRect(
                    (if ((row + col) % 2 == 0) Color.Black else Color.White).copy(alpha = 0.85f),
                    Offset(x - 4 * cell + col * cell, t + row * cell), Size(cell, cell),
                )
            }
        }
    }
}
