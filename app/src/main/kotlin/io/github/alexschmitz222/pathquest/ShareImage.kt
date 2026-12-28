// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.graphics.createBitmap
import io.github.alexschmitz222.pathquest.core.AreaKeys
import io.github.alexschmitz222.pathquest.core.Measures
import io.github.alexschmitz222.pathquest.core.Overview
import io.github.alexschmitz222.pathquest.core.RoadKind
import io.github.alexschmitz222.pathquest.core.Stickers
import java.text.Collator
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val WIDTH = 1080
private const val MARGIN = 60f
private const val INNER = WIDTH - 2 * MARGIN

// Heights of the parts of the picture.
private const val HEAD = 560
private const val RANK = 110
private const val COUNTRY = 140
private const val PLAQUE = 70
private const val FOOT = 40

private const val MAX_PLAQUES = 8
private const val PLAQUE_TEETH = 28

/**
 * The progress as a picture to share: numbers, rank, countries and stickers. Never a map and never a place below a country.
 * Takes a moment: not on the main thread.
 */
object ShareImage {
    /** One country with something collected: the share of its streets, or the length as long as that is less than 1 % or there is no total. */
    private class Country(val name: String, val value: String, val share: Float?)

    /** [context] in the app language. */
    fun progress(context: Context, overview: Overview): Bitmap {
        val settings = context.app.settings
        val resources = context.resources
        val locale = resources.configuration.locales[0]
        val countries = countries(context, overview)
        val plaques = if (!settings.game) emptyList() else {
            Stickers.highest(overview.stickers).filter { settings.shows(it.family) }.take(MAX_PLAQUES)
                .map(resources::stickerTitle)
        }
        val height = HEAD + (if (settings.game) RANK else 0) + countries.size * COUNTRY + plaques.size * PLAQUE + FOOT
        val bitmap = createBitmap(WIDTH, height)
        val canvas = Canvas(bitmap)
        val brown = context.getColor(R.color.ic_launcher_background)
        canvas.drawColor(ShareColours.background)

        canvas.line(context.getString(R.string.app_name), MARGIN, 105f, paint(brown, 44f, bold = true))
        canvas.line(Measures.length(overview.meters, locale), MARGIN, 260f, paint(brown, 130f, bold = true))
        canvas.line(context.getString(R.string.progress_collected), MARGIN, 325f, paint(ShareColours.soft, 44f))

        val totals = overview.totals
        val half = INNER / 2
        val tiles = listOf(
            Measures.length(totals.meters, locale) to context.getString(R.string.stat_travelled),
            Measures.count(totals.recordings, locale) to resources.getQuantityString(R.plurals.stat_recordings, totals.recordings),
        )
        for ((index, tile) in tiles.withIndex()) {
            val left = MARGIN + index * half
            canvas.line(tile.first, left, 440f, paint(ShareColours.text, 64f, bold = true), half - MARGIN / 2)
            canvas.line(tile.second, left, 495f, paint(ShareColours.soft, 40f), half - MARGIN / 2)
        }

        var y = HEAD + 40f
        if (settings.game) {
            val rank = context.getString(R.string.rank_current, context.getString(rankName(overview.rank)))
            canvas.line(rank, MARGIN, y, paint(ShareColours.text, 54f, bold = true))
            y += RANK
        }
        for (country in countries) {
            val value = paint(ShareColours.soft, 46f)
            val valueWidth = value.measureText(country.value)
            canvas.line(country.value, WIDTH - MARGIN - valueWidth, y, value)
            canvas.line(country.name, MARGIN, y, paint(ShareColours.text, 46f, bold = true), INNER - valueWidth - MARGIN)
            country.share?.let { canvas.bar(y + 24f, it, brown) }
            y += COUNTRY
        }
        for (title in plaques) {
            canvas.plaque(MARGIN + 24f, y - 16f, 24f, brown)
            canvas.line(title, MARGIN + 70f, y, paint(ShareColours.text, 46f), INNER - 70f)
            y += PLAQUE
        }
        return bitmap
    }

    private fun countries(context: Context, overview: Overview): List<Country> {
        val locale = context.resources.configuration.locales[0]
        return overview.areas(AreaKeys::country).filter { it.area.isNotEmpty() && it.done.meters > 0 }.map { area ->
            val percent = area.percent(RoadKind.STREET)
            Country(
                Locale.Builder().setRegion(area.area).build().getDisplayCountry(locale),
                // A share that is there, but rounds down to nothing, would look like nothing.
                percent?.takeIf { it > 0 }?.let { context.getString(R.string.percent, it) } ?: Measures.length(area.done.meters, locale),
                area.share(RoadKind.STREET)?.toFloat(),
            )
        }.sortedWith(compareBy(Collator.getInstance(locale)) { it.name })
    }

    private fun paint(color: Int, size: Float, bold: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = size
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    /** Texts carry numbers and are never cut: one that is too wide gets smaller. */
    private fun Canvas.line(text: String, x: Float, baseline: Float, paint: Paint, maxWidth: Float = INNER) {
        val width = paint.measureText(text)
        if (width > maxWidth) paint.textSize *= maxWidth / width
        drawText(text, x, baseline, paint)
    }

    private fun Canvas.bar(top: Float, share: Float, color: Int, height: Float = 22f) {
        val radius = height / 2
        val fill = paint(ShareColours.track, 0f)
        drawRoundRect(RectF(MARGIN, top, WIDTH - MARGIN, top + height), radius, radius, fill)
        // A visible stub, so that even a first road shows.
        fill.color = color
        drawRoundRect(RectF(MARGIN, top, MARGIN + INNER * share.coerceIn(0.02f, 1f), top + height), radius, radius, fill)
    }

    /** A scalloped disc, like the plaques in the sticker book. */
    private fun Canvas.plaque(x: Float, y: Float, radius: Float, color: Int) {
        val edge = Path()
        for (i in 0 until PLAQUE_TEETH * 2) {
            val angle = PI * i / PLAQUE_TEETH
            val reach = if (i % 2 == 0) radius else radius * 0.88f
            val px = x + (reach * cos(angle)).toFloat()
            val py = y + (reach * sin(angle)).toFloat()
            if (i == 0) edge.moveTo(px, py) else edge.lineTo(px, py)
        }
        edge.close()
        drawPath(edge, paint(color, 0f))
        val ring = paint(ShareColours.background, 0f).apply { style = Paint.Style.STROKE; strokeWidth = radius * 0.12f }
        drawCircle(x, y, radius * 0.68f, ring)
        drawCircle(x, y, radius * 0.2f, paint(ShareColours.background, 0f))
    }
}
