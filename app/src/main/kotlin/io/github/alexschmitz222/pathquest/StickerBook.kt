// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.content.res.Resources
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import io.github.alexschmitz222.pathquest.core.AreaProgress
import io.github.alexschmitz222.pathquest.core.Measures
import io.github.alexschmitz222.pathquest.core.Overview
import io.github.alexschmitz222.pathquest.core.Progress
import io.github.alexschmitz222.pathquest.core.Sticker
import io.github.alexschmitz222.pathquest.core.StickerFamily
import io.github.alexschmitz222.pathquest.core.Stickers
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** The step of [StickerFamily.MUNICIPALITY] that counts as the whole municipality. */
private const val WHOLE_MUNICIPALITY = 95

/** Teeth of the scalloped edge. */
private const val TEETH = 28

/** A family switched off is shown nowhere; its stickers are still earned. */
fun AppSettings.shows(family: StickerFamily): Boolean = family != StickerFamily.STREAK || streak

/** One entry per municipality, as [Stickers.value] wants it; only those with something collected can count. */
fun Overview.municipalities(): List<AreaProgress> = Progress.areas(done, total?.filterKeys(done::containsKey)) { it }

private fun Resources.kilometres(kilometres: Double): String = Measures.length(kilometres * 1000, configuration.locales[0])

private fun Resources.counted(@PluralsRes id: Int, count: Int): String = getQuantityString(id, count, count)

fun Resources.stickerTitle(sticker: Sticker): String {
    val step = sticker.step
    fun distance(@StringRes id: Int) = getString(id, kilometres(step.toDouble()))
    return when (sticker.family) {
        StickerFamily.RECORDINGS -> counted(R.plurals.sticker_recordings, step)
        StickerFamily.DISTANCE -> distance(R.string.sticker_distance)
        StickerFamily.LONGEST -> distance(R.string.sticker_longest)
        StickerFamily.NETWORK -> distance(R.string.sticker_network)
        StickerFamily.STREETS -> counted(R.plurals.sticker_streets, step)
        StickerFamily.MUNICIPALITY ->
            if (step >= WHOLE_MUNICIPALITY) getString(R.string.sticker_municipality_done) else getString(R.string.sticker_municipality, step)
        StickerFamily.VISITED -> counted(R.plurals.sticker_visited, step)
        StickerFamily.STREAK -> counted(R.plurals.sticker_streak, step)
        StickerFamily.DAYS -> counted(R.plurals.sticker_days, step)
        StickerFamily.NIGHT -> getString(R.string.sticker_night)
        StickerFamily.BORDER -> getString(R.string.sticker_border)
    }
}

/** How far an open sticker is; [value] as [Stickers.value] gives it. */
fun Resources.stickerProgress(sticker: Sticker, value: Double): String {
    val reached = min(value, sticker.step.toDouble())
    return when (sticker.family) {
        StickerFamily.DISTANCE, StickerFamily.LONGEST, StickerFamily.NETWORK ->
            getString(R.string.sticker_of, kilometres(reached), kilometres(sticker.step.toDouble()))
        StickerFamily.MUNICIPALITY ->
            getString(R.string.sticker_of, getString(R.string.percent, reached.toInt()), getString(R.string.percent, sticker.step))
        else -> getString(R.string.progress_format, reached.toInt(), sticker.step)
    }
}

@StringRes
private fun familyName(family: StickerFamily): Int = when (family) {
    StickerFamily.RECORDINGS -> R.string.family_recordings
    StickerFamily.DISTANCE -> R.string.family_distance
    StickerFamily.LONGEST -> R.string.family_longest
    StickerFamily.NETWORK -> R.string.family_network
    StickerFamily.STREETS -> R.string.family_streets
    StickerFamily.MUNICIPALITY -> R.string.family_municipality
    StickerFamily.VISITED -> R.string.family_visited
    StickerFamily.STREAK -> R.string.family_streak
    StickerFamily.DAYS -> R.string.family_days
    StickerFamily.NIGHT -> R.string.family_night
    StickerFamily.BORDER -> R.string.family_border
}

private fun emoji(family: StickerFamily): String = when (family) {
    StickerFamily.RECORDINGS -> "🧭"
    StickerFamily.DISTANCE -> "🛣️"
    StickerFamily.LONGEST -> "📏"
    StickerFamily.NETWORK -> "🗺️"
    StickerFamily.STREETS -> "🏁"
    StickerFamily.MUNICIPALITY -> "🏘️"
    StickerFamily.VISITED -> "📍"
    StickerFamily.STREAK -> "🔥"
    StickerFamily.DAYS -> "📅"
    StickerFamily.NIGHT -> "🌙"
    StickerFamily.BORDER -> "🛂"
}

/** One to five symbols: the higher the level within its family, the more of them. */
private fun symbolCount(sticker: Sticker): Int {
    val steps = sticker.family.steps
    if (steps.size <= 1) return 1
    val spread = min(4, steps.size - 1)
    return min(5, 1 + (steps.indexOf(sticker.step) * spread.toFloat() / (steps.size - 1)).roundToInt())
}

/** 1 centred; 2 side by side; 3 a triangle (point up); 4 a diamond; 5 a pentagon (point up). */
private fun symbolSpots(count: Int): List<Pair<Float, Float>> = when (count) {
    1 -> listOf(0f to 0f)
    2 -> listOf(-0.5f to 0f, 0.5f to 0f)
    3 -> listOf(0f to -0.5f, -0.52f to 0.38f, 0.52f to 0.38f)
    4 -> listOf(0f to -0.5f, -0.55f to 0f, 0.55f to 0f, 0f to 0.55f)
    else -> List(5) { i ->
        val angle = Math.toRadians(-90.0 + 72.0 * i)
        (0.6 * cos(angle)).toFloat() to (0.6 * sin(angle)).toFloat()
    }
}

private fun Modifier.grayscale(on: Boolean): Modifier = if (!on) this else drawWithContent {
    drawIntoCanvas { canvas ->
        val paint = Paint().apply { colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) }
        canvas.saveLayer(Rect(0f, 0f, size.width, size.height), paint)
        drawContent()
        canvas.restore()
    }
}

/** All stickers by family: the earned ones, on request also the open ones with how far they are. */
@Composable
fun StickerBook(onBack: () -> Unit) {
    val app = LocalContext.current.app
    val resources = LocalResources.current
    var showOpen by rememberSaveable { mutableStateOf(false) }
    // The id of the sticker whose dialog is open.
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }

    SubPage(stringResource(R.string.badges_title), onBack) {
        val overview = app.overview ?: return@SubPage
        val municipalities = remember(overview) { overview.municipalities() }
        val values = remember(overview) { StickerFamily.entries.associateWith { Stickers.value(it, overview.totals, municipalities) } }
        val all = Stickers.all.filter { app.settings.shows(it.family) }
        val earned = all.count { it.id in overview.stickers }

        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.small), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.progress_format, earned, all.size), Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
            )
            FilterChip(showOpen, { showOpen = !showOpen }, { Text(stringResource(R.string.stickers_show_open)) })
        }
        if (earned == 0 && !showOpen) EmptyState(R.drawable.ic_medal_outline, stringResource(R.string.stickers_none))

        val fontScale = LocalDensity.current.fontScale
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // With a large font the cells grow, so that the names are not split within a word.
            val cell = StickerSizes.cell * fontScale.coerceIn(1f, StickerSizes.MAX_CELL_SCALE)
            val columns = maxOf(1, ((maxWidth + Spacing.medium) / (cell + Spacing.medium)).toInt())
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
                for ((family, stickers) in all.groupBy { it.family }) {
                    val list = if (showOpen) stickers else stickers.filter { it.id in overview.stickers }
                    if (list.isEmpty()) continue
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.small), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(familyName(family)), Modifier.weight(1f).semantics { heading() },
                            style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            stringResource(R.string.progress_format, stickers.count { it.id in overview.stickers }, stickers.size),
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    for (row in list.chunked(columns)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.medium)) {
                            for (sticker in row) StickerTile(
                                sticker, sticker.id in overview.stickers, values.getValue(family), Modifier.weight(1f),
                            ) { chosen = sticker.id }
                            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }

        val sticker = chosen?.let(Stickers::of) ?: return@SubPage
        val reached = sticker.id in overview.stickers
        AlertDialog(
            onDismissRequest = { chosen = null },
            icon = {
                Text(
                    emoji(sticker.family).repeat(symbolCount(sticker)), Modifier.clearAndSetSemantics {},
                    style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center,
                )
            },
            title = { Text(resources.stickerTitle(sticker), textAlign = TextAlign.Center) },
            text = {
                Text(
                    if (reached) stringResource(R.string.sticker_earned)
                    else stringResource(R.string.sticker_open, resources.stickerProgress(sticker, values.getValue(sticker.family))),
                    Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                )
            },
            confirmButton = { TextButton({ chosen = null }) { Text(stringResource(R.string.close)) } },
        )
    }
}

/**
 * A sticker looks like a plaque: a scalloped disc, a ring, the symbols in the middle. An open one is grey, with its progress as
 * an arc on the ring and in words below.
 */
@Composable
private fun StickerTile(sticker: Sticker, earned: Boolean, value: Double, modifier: Modifier, onClick: () -> Unit) {
    val resources = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    val gold = earned && sticker.step == sticker.family.steps.last()
    val ring = if (gold) StickerColours.goldRing else if (earned) scheme.primary else scheme.outline
    val face = if (gold) StickerColours.goldFace else if (earned) scheme.tertiaryContainer else scheme.surfaceVariant
    val fraction = (value / sticker.step).toFloat().coerceIn(0f, 1f)
    val state = if (earned) stringResource(R.string.sticker_earned) else ""
    Column(
        modifier.clickable(role = Role.Button, onClick = onClick).semantics { if (earned) stateDescription = state },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        Box(Modifier.size(StickerSizes.disc).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val outer = size.minDimension / 2f
                val edge = Path()
                for (i in 0 until TEETH * 2) {
                    val radius = if (i % 2 == 0) outer else outer - StickerSizes.tooth.toPx()
                    val angle = PI * i / TEETH
                    val x = center.x + (radius * cos(angle)).toFloat()
                    val y = center.y + (radius * sin(angle)).toFloat()
                    if (i == 0) edge.moveTo(x, y) else edge.lineTo(x, y)
                }
                edge.close()
                drawPath(edge, ring)
                drawCircle(face, outer - StickerSizes.faceInset.toPx())
                val inner = outer - StickerSizes.ringInset.toPx()
                drawCircle(ring.copy(alpha = 0.35f), inner, style = Stroke(StickerSizes.ringLine.toPx()))
                if (!earned && fraction > 0f) drawArc(
                    ring, -90f, 360f * fraction, false, Offset(center.x - inner, center.y - inner), Size(inner * 2, inner * 2),
                    style = Stroke(StickerSizes.arc.toPx(), cap = StrokeCap.Round),
                )
            }
            val count = symbolCount(sticker)
            // The symbols are a picture inside a fixed disc, so they do not grow with the font size.
            val symbol = with(LocalDensity.current) { StickerSizes.symbol(count).toSp() }
            for ((x, y) in symbolSpots(count)) {
                Text(
                    emoji(sticker.family),
                    Modifier.offset(StickerSizes.spread * x, StickerSizes.spread * y).grayscale(!earned).alpha(if (earned) 1f else 0.75f),
                    maxLines = 1, fontSize = symbol,
                )
            }
        }
        Text(
            resources.stickerTitle(sticker), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
            color = if (earned) scheme.onSurface else scheme.onSurfaceVariant,
        )
        if (!earned) Text(
            resources.stickerProgress(sticker, value), Modifier.padding(bottom = Spacing.tiny),
            style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, color = scheme.onSurfaceVariant,
        )
    }
}
