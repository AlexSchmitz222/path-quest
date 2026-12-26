// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.alexschmitz222.routequest.core.Glow
import io.github.alexschmitz222.routequest.core.GlowNet
import io.github.alexschmitz222.routequest.core.Line
import io.github.alexschmitz222.routequest.core.Sounds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs

/** Swipes up, up, down, down, left, right, left, right anywhere on the screen. */
fun Modifier.swipeCode(onCode: () -> Unit): Modifier = this.pointerInput(Unit) {
    val code = "UUDDLRLR"
    var seen = ""
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var last = down.position
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            event.changes.firstOrNull()?.let { last = it.position }
        } while (event.changes.any { it.pressed })
        val d = last - down.position
        val minimum = SwipeMinimum.toPx()
        val letter = when {
            abs(d.x) < minimum && abs(d.y) < minimum -> null
            abs(d.y) >= abs(d.x) -> if (d.y < 0) 'U' else 'D'
            else -> if (d.x < 0) 'L' else 'R'
        }
        if (letter != null) {
            seen = (seen + letter).takeLast(code.length)
            if (seen == code) { seen = ""; onCode() }
        }
    }
}

/** How far apart the roads of the little map are sampled and how wide its densest area is, in its units. */
private const val SAMPLE_STEP = 7f
private const val MAP_NEAR = 526f

/** The whole little map is seen at the end of the great glow; this way it fills two thirds of the width. */
private const val MAP_MARGIN = 1.5f

/** When the still picture is taken without animations, and how long it stays. */
private const val STILL_SECONDS = 1.8f
private const val GREAT_STILL_SECONDS = 5f
private const val STILL_MILLIS = 2000L

/** A net ready to draw: one path per ring. */
private class GlowPicture(val net: GlowNet, val rings: List<Path>, val own: Boolean)

private fun paths(net: GlowNet): List<Path> = net.rings.map { ring ->
    Path().apply {
        for (i in ring.indices step 4) {
            moveTo(ring[i], ring[i + 1])
            lineTo(ring[i + 2], ring[i + 3])
        }
    }
}

/** The roads of the little map as lines, for those who have not collected anything yet. */
private suspend fun mapLines(context: Context): List<FloatArray> {
    val roads = mapArt(context).shapes.filter { it.isRoad }
    return withContext(Dispatchers.Default) {
        val measure = PathMeasure()
        roads.map { road ->
            measure.setPath(road.path, false)
            val length = measure.length
            val points = generateSequence(0f) { it + SAMPLE_STEP }.takeWhile { it < length }.toList() + length
            val positions = points.map(measure::getPosition)
            FloatArray(positions.size * 2) { i -> positions[i / 2].let { if (i % 2 == 0) it.x else it.y } }
        }
    }
}

private suspend fun picture(context: Context, lines: Collection<Line>): GlowPicture {
    val own = withContext(Dispatchers.Default) { Glow.net(Glow.metres(lines), Glow.NEAR_METRES) }
    val net = own ?: mapLines(context).let { withContext(Dispatchers.Default) { Glow.net(it, MAP_NEAR, MAP_MARGIN)!! } }
    return withContext(Dispatchers.Default) { GlowPicture(net, paths(net), own != null) }
}

/** The surprise over everything, while [Celebrations.glow] asked for it. A tap ends it. */
@Composable
internal fun GlowLayer() {
    val context = LocalContext.current
    val celebrations = context.app.celebrations
    val great = celebrations.glowing ?: return
    val settings = context.app.settings
    val motion = rememberMotion()
    var picture by remember { mutableStateOf<GlowPicture?>(null) }
    var seconds by remember { mutableFloatStateOf(0f) }
    var sound by remember { mutableStateOf<SoundClock?>(null) }
    val end = {
        sound?.stop()
        celebrations.glowing = null
    }
    LaunchedEffect(Unit) {
        // Kept only while it glows.
        val prepared = picture(context, celebrations.roads())
        val samples = if (settings.game && settings.surpriseSounds) {
            if (great) soundOf("great glow", Sounds::greatGlow) else soundOf("glow", Sounds::glow)
        } else null
        // Ended while it was prepared: then nothing must be heard any more.
        if (celebrations.glowing == null) return@LaunchedEffect
        val clock = SoundClock(context, samples).also { sound = it }
        if (motion) {
            picture = prepared
            val length = if (great) Glow.GREAT_SECONDS else Glow.SECONDS
            while (seconds < length) withFrameNanos { seconds = clock.seconds(it) }
        } else {
            seconds = if (great) GREAT_STILL_SECONDS else STILL_SECONDS
            picture = prepared
            delay(STILL_MILLIS)
        }
        celebrations.glowing = null
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { end() }
    BackHandler { end() }
    val colours = GlowColours.of(isDark(settings.theme))
    val description = picture?.let { stringResource(if (it.own) R.string.glow_running else R.string.glow_running_empty) }
    Canvas(
        Modifier
            .fillMaxSize()
            // Takes every touch, so that nothing below can be used by accident.
            .pointerInput(Unit) { detectTapGestures { end() } }
            .semantics {
                liveRegion = LiveRegionMode.Polite
                if (description != null) contentDescription = description
                onClick { end(); true }
            },
    ) {
        picture?.let { drawGlow(it, great, seconds, colours) }
    }
}

private fun DrawScope.drawGlow(picture: GlowPicture, great: Boolean, seconds: Float, colours: GlowColours) {
    val net = picture.net
    val frame = Glow.frame(net, great, seconds, size.height / size.width) ?: return
    drawRect(colours.ground, alpha = colours.groundAlpha * frame.dark)
    val scale = size.width / frame.width
    fun stroke(width: Dp) = Stroke(width.toPx() / scale, cap = StrokeCap.Round, join = StrokeJoin.Round)
    withTransform({
        translate(size.width / 2, size.height / 2)
        scale(scale, scale, Offset.Zero)
        translate(-frame.x, -frame.y)
    }) {
        val plain = stroke(GlowColours.netWidth)
        for (ring in picture.rings) drawPath(ring, colours.net, alpha = frame.dark * colours.netAlpha, style = plain)
        for ((index, ring) in picture.rings.withIndex()) {
            val light = Glow.light(frame, Glow.distance(index, net.near))
            if (light <= 0f || ring.isEmpty) continue
            for ((width, alpha) in colours.halos) drawPath(ring, colours.halo, alpha = frame.dark * alpha * light, style = stroke(width))
            // Opaque on light ground, or the round ends of two rings would show as dark dots where they overlap.
            val after = colours.after
            if (after != null) drawPath(ring, lerp(after, colours.core, light), alpha = frame.dark, style = stroke(colours.coreWidth))
            else drawPath(ring, colours.core, alpha = frame.dark * light, style = stroke(colours.coreWidth))
        }
    }
}
