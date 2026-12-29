// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.os.Bundle
import android.view.View
import android.view.View.MeasureSpec
import android.widget.FrameLayout
import android.widget.RemoteViews
import io.github.alexschmitz222.pathquest.core.Measures
import io.github.alexschmitz222.pathquest.core.Overview
import io.github.alexschmitz222.pathquest.core.Ranks
import io.github.alexschmitz222.pathquest.core.StickerFamily
import io.github.alexschmitz222.pathquest.core.Stickers
import kotlin.math.roundToInt

private const val BAR_STEPS = 1000

/** Kept free below the content, as the home screen may draw text a little higher than the measuring here. */
private const val SPARE_DP = 4

/** What the widget shows below rank and length, the most first. Each only if it fits as a whole. */
private enum class Extras(val bar: Boolean, val goal: Boolean) { BAR_AND_GOAL(true, true), BAR(true, false), NONE(false, false) }

/**
 * The stored lines of the widget, in this order. [bar] is the way to the next rank in thousandths, empty without one; [goal]
 * and [goalProgress] are the closest sticker, or without the game recordings and distance.
 */
private class Lines(
    val rank: String, val collected: String, val missing: String, val bar: String = "", val goal: String = "",
    val goalProgress: String = "",
) {
    fun store() = listOf(rank, collected, missing, bar, goal, goalProgress).joinToString("\n")

    companion object {
        fun of(stored: String): Lines {
            val lines = stored.split('\n')
            fun line(index: Int) = lines.getOrNull(index).orEmpty()
            return Lines(line(0), line(1), line(2), line(3), line(4), line(5))
        }
    }
}

/**
 * Widget of the home screen: rank, collected length, what is missing for the next rank and, if there is room, a bar for it
 * and the next goal. Never a place. A tap opens the app. It only shows the lines [write] has stored and never reads the
 * collection.
 */
class RankWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        if (!context.appRuns) return
        ids.forEach { manager.updateAppWidget(it, views(context, manager.getAppWidgetOptions(it))) }
    }

    /** Another size may have room for more or less. */
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        if (!context.appRuns) return
        manager.updateAppWidget(id, views(context, options))
    }

    companion object {
        /** Stores the lines for [overview] in the app language and redraws the widgets. */
        fun write(context: Context, overview: Overview) {
            context.app.settings.widgetLines = lines(context.inAppLanguage(), overview).store()
            redraw(context)
        }

        /** Draws the stored lines again, as after a change of the font size. */
        fun redraw(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            manager.getAppWidgetIds(ComponentName(context, RankWidget::class.java))
                .forEach { manager.updateAppWidget(it, views(context, manager.getAppWidgetOptions(it))) }
        }

        private fun lines(context: Context, overview: Overview): Lines {
            val resources = context.resources
            val locale = resources.configuration.locales[0]
            val settings = context.app.settings
            val totals = overview.totals
            val collected = context.getString(R.string.rank_collected, Measures.length(overview.meters, locale))
            if (!settings.game) {
                if (totals.recordings == 0) return Lines(context.getString(R.string.app_name), collected, "")
                return Lines(
                    context.getString(R.string.app_name), collected, "",
                    goal = resources.getQuantityString(R.plurals.sticker_recordings, totals.recordings, totals.recordings),
                    goalProgress = context.getString(R.string.sticker_distance, Measures.length(totals.meters, locale)),
                )
            }
            val missing = Ranks.missingMeters(overview.meters)
            val without = if (settings.streak) emptySet() else setOf(StickerFamily.STREAK)
            val municipalities = overview.municipalities()
            val next = Stickers.next(totals, municipalities, overview.stickers, without)?.first
            return Lines(
                context.getString(rankName(overview.rank)), collected,
                missing?.let { context.getString(R.string.widget_missing, Measures.length(it, locale)) }
                    ?: context.getString(R.string.widget_top),
                bar = if (missing == null) "" else (Ranks.share(overview.meters) * BAR_STEPS).roundToInt().toString(),
                goal = next?.let { context.getString(R.string.widget_goal, resources.stickerTitle(it)) }.orEmpty(),
                goalProgress = next?.let { resources.stickerProgress(it, Stickers.value(it.family, totals, municipalities)) }
                    .orEmpty(),
            )
        }

        /** One set of views for each orientation, as the widget is wide and low in one and narrow and high in the other. */
        private fun views(context: Context, options: Bundle): RemoteViews {
            fun size(key: String) = options.getInt(key)
            return RemoteViews(
                fitting(context, size(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH), size(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)),
                fitting(context, size(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), size(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)),
            )
        }

        /** The views with as much as fits into [width] x [height] dp; with an unknown size only the three lines. */
        private fun fitting(context: Context, width: Int, height: Int): RemoteViews {
            val lines = Lines.of(context.app.settings.widgetLines)
            if (width > 0 && height > 0) for (extras in listOf(Extras.BAR_AND_GOAL, Extras.BAR)) {
                val views = build(context, lines, extras)
                if (fits(context, views, width, height)) return views
            }
            return build(context, lines, Extras.NONE)
        }

        private fun fits(context: Context, views: RemoteViews, width: Int, height: Int): Boolean {
            val density = Resources.getSystem().displayMetrics.density
            val view: View = views.apply(context, FrameLayout(context))
            view.measure(
                MeasureSpec.makeMeasureSpec((width * density).toInt(), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
            )
            return view.measuredHeight <= (height - SPARE_DP) * density
        }

        private fun build(context: Context, lines: Lines, extras: Extras): RemoteViews {
            val open = Intent(context, AppActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            return RemoteViews(context.packageName, R.layout.widget).apply {
                // Nothing is stored before the app was opened once.
                setTextViewText(R.id.widget_rank, lines.rank.ifEmpty { context.inAppLanguage().getString(R.string.app_name) })
                setTextViewText(R.id.widget_collected, lines.collected)
                setTextViewText(R.id.widget_next, lines.missing)
                setViewVisibility(R.id.widget_next, if (lines.missing.isEmpty()) View.GONE else View.VISIBLE)
                val bar = lines.bar.toIntOrNull()
                setViewVisibility(R.id.widget_bar, if (extras.bar && bar != null) View.VISIBLE else View.GONE)
                setProgressBar(R.id.widget_bar, BAR_STEPS, bar ?: 0, false)
                val goal = if (extras.goal && lines.goal.isNotEmpty()) View.VISIBLE else View.GONE
                setViewVisibility(R.id.widget_goal, goal)
                setViewVisibility(R.id.widget_goal_progress, goal)
                setTextViewText(R.id.widget_goal, lines.goal)
                setTextViewText(R.id.widget_goal_progress, lines.goalProgress)
                setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE))
            }
        }
    }
}
