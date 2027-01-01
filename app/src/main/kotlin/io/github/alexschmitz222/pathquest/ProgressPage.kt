// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import io.github.alexschmitz222.pathquest.core.Measures
import io.github.alexschmitz222.pathquest.core.Overview
import io.github.alexschmitz222.pathquest.core.Ranks
import io.github.alexschmitz222.pathquest.core.StickerFamily
import io.github.alexschmitz222.pathquest.core.Stickers
import io.github.alexschmitz222.pathquest.core.StorageException
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The pages opened from the progress page. */
private enum class ProgressView { AREAS, STICKERS, RANK }

/** From this many days in a row the streak gets its own card. */
private const val STREAK_FROM = 2

/** All numbers in one place; areas, sticker book and rank open from here. */
@Composable
fun ProgressPage(open: (Page) -> Unit) {
    var view by rememberSaveable { mutableStateOf<ProgressView?>(null) }
    val back = { view = null }
    AnimatedContent(view, rememberBackSwipe(view != null, back), transitionSpec = slideTransition(rememberMotion()) { it?.ordinal?.plus(1) ?: 0 }, label = "progress") { shown ->
        when (shown) {
            null -> Numbers(open) { view = it }
            ProgressView.AREAS -> AreasPage(open, back)
            ProgressView.STICKERS -> StickerBook(back)
            ProgressView.RANK -> RankPage(back)
        }
    }
}

@Composable
private fun Numbers(open: (Page) -> Unit, show: (ProgressView) -> Unit) {
    val app = LocalContext.current.app
    val settings = app.settings
    SubPage(
        stringResource(R.string.page_progress), null,
        actions = {
            ToolButton(R.drawable.ic_map_marker_path, stringResource(R.string.page_tracks), { open(Page.TRACKS) })
            ShareButton()
            // The last one, as on every tab.
            ToolButton(R.drawable.ic_cog, stringResource(R.string.page_settings), { open(Page.SETTINGS) })
        },
    ) {
        val overview = app.overview
        if (overview == null) {
            // Nothing rather than zeros while nothing is read.
            if (app.overviewFailed) Unreadable()
            return@SubPage
        }
        val started = overview.started
        TotalCard(overview, started) { show(ProgressView.RANK) }
        if (started) {
            StatsRow(overview)
            if (settings.game) NextGoalCard(overview) { show(ProgressView.STICKERS) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            ValueRow(
                R.drawable.ic_flag_outline, stringResource(R.string.areas_title),
                pluralStringResource(R.plurals.areas_started, overview.done.size, overview.done.size),
            ) { show(ProgressView.AREAS) }
            if (settings.game) {
                val stickers = Stickers.all.filter { settings.shows(it.family) }
                ValueRow(
                    R.drawable.ic_medal_outline, stringResource(R.string.badges_title),
                    stringResource(R.string.progress_format, stickers.count { it.id in overview.stickers }, stickers.size),
                ) { show(ProgressView.STICKERS) }
                ValueRow(R.drawable.ic_trophy, stringResource(R.string.ranks_title), stringResource(rankName(overview.rank))) {
                    show(ProgressView.RANK)
                }
            }
        }
    }
}

/** Instead of the numbers, when a stored file is in the way: trying again also brings back the dialog that says what helps. */
@Composable
private fun Unreadable() {
    val app = LocalContext.current.app
    EmptyState(R.drawable.ic_alert_outline, stringResource(R.string.storage_title))
    PillButton(stringResource(R.string.retry), { app.changes++ }, kind = PillKind.Primary, icon = R.drawable.ic_refresh)
}

/** Whether there is anything to show: roads, or recordings while road data is missing. */
private val Overview.started: Boolean get() = totals.recordings > 0 || meters > 0

/** Shares the progress as a picture. */
@Composable
private fun ShareButton() {
    // The activity, in the app language.
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sharing by remember { mutableStateOf(false) }
    val overview = context.app.overview
    ToolButton(
        R.drawable.ic_share_variant_outline, stringResource(R.string.share_progress),
        {
            val numbers = overview ?: return@ToolButton
            sharing = true
            scope.launch {
                try {
                    val picture = withContext(Dispatchers.Default) { ShareImage.progress(context, numbers) }
                    val intent = withContext(Dispatchers.IO) { context.shareIntent("path-quest-progress.png", picture) }
                    context.openChooser(intent)
                } catch (e: IOException) {
                    context.app.report(StorageException("share", newer = false, e, failedWrite = true))
                } finally {
                    sharing = false
                }
            }
        },
        enabled = overview?.started == true && !sharing,
    )
}

/** The collected kilometres and, with the game, the rank and the way to the next one. The guide [HowTo] shows it too. */
@Composable
internal fun TotalCard(overview: Overview, started: Boolean, onRank: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val scheme = MaterialTheme.colorScheme
    Card(
        Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = scheme.primaryContainer, contentColor = scheme.onPrimaryContainer),
    ) {
        Column(Modifier.padding(Spacing.large), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                Text(Measures.length(overview.meters, locale), style = MaterialTheme.typography.displayMedium)
                Text(
                    stringResource(if (started) R.string.progress_collected else R.string.progress_empty),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            if (LocalContext.current.app.settings.game) Column(
                Modifier.fillMaxWidth().clickable(onClickLabel = stringResource(R.string.ranks_title), role = Role.Button, onClick = onRank),
                verticalArrangement = Arrangement.spacedBy(Spacing.small),
            ) {
                Text(
                    stringResource(R.string.rank_current, stringResource(rankName(overview.rank))),
                    Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium,
                )
                if (Ranks.missingMeters(overview.meters) != null) ProgressBar(Ranks.share(overview.meters), silent = true)
                Text(wayToGo(overview.meters), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** "noch 12,0 km bis …", or that there is nothing above. */
@Composable
private fun wayToGo(meters: Double): String {
    val missing = Ranks.missingMeters(meters) ?: return stringResource(R.string.rank_top_short)
    val locale = LocalConfiguration.current.locales[0]
    return stringResource(R.string.rank_left, Measures.length(missing, locale), stringResource(rankName(Ranks.of(meters) + 1)))
}

/** Three numbers in one card; the streak, once it is running, is a narrow card beside it. */
@Composable
private fun StatsRow(overview: Overview) {
    val settings = LocalContext.current.app.settings
    val locale = LocalConfiguration.current.locales[0]
    val totals = overview.totals
    val streak = if (settings.game && settings.streak) totals.currentStreak(LocalDate.now().toEpochDay()) else 0
    // With a large font columns side by side would split words and numbers: then one under the other.
    val largeFont = LocalDensity.current.fontScale > MAX_THUMB_FONT_SCALE
    val tiles = listOf(
        Measures.count(totals.recordings, locale) to pluralStringResource(R.plurals.stat_recordings, totals.recordings),
        Measures.length(totals.meters, locale) to stringResource(R.string.stat_travelled),
        Measures.count(totals.activeDays, locale) to pluralStringResource(R.plurals.stat_days, totals.activeDays),
    )
    val numbers: @Composable (Modifier) -> Unit = { modifier ->
        AppCard(modifier) {
            Column(
                Modifier.fillMaxWidth().padding(vertical = Spacing.medium),
                verticalArrangement = Arrangement.spacedBy(Spacing.medium),
            ) {
                for (row in tiles.chunked(if (largeFont) 1 else tiles.size)) {
                    Row(Modifier.fillMaxWidth()) { for ((value, label) in row) StatTile(value, label, Modifier.weight(1f)) }
                }
            }
        }
    }
    val streakCard: @Composable (Modifier) -> Unit = { modifier ->
        AppCard(modifier) {
            val spoken = pluralStringResource(R.plurals.sticker_streak, streak, streak)
            Box(Modifier.fillMaxWidth().padding(vertical = Spacing.medium), contentAlignment = Alignment.Center) {
                StatTile(
                    "🔥 $streak", stringResource(R.string.stat_streak),
                    Modifier.clearAndSetSemantics { contentDescription = spoken },
                )
            }
        }
    }
    when {
        streak < STREAK_FROM -> numbers(Modifier.fillMaxWidth())
        largeFont -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            numbers(Modifier.fillMaxWidth())
            streakCard(Modifier.fillMaxWidth())
        }
        else -> Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            numbers(Modifier.weight(3f).fillMaxHeight())
            streakCard(Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** The open sticker that is closest; a tap opens the sticker book. */
@Composable
private fun NextGoalCard(overview: Overview, onOpen: () -> Unit) {
    val settings = LocalContext.current.app.settings
    val resources = LocalResources.current
    val without = if (settings.streak) emptySet() else setOf(StickerFamily.STREAK)
    val municipalities = remember(overview) { overview.municipalities() }
    val (sticker, share) = remember(overview, without) {
        Stickers.next(overview.totals, municipalities, overview.stickers, without)
    } ?: return
    val value = Stickers.value(sticker.family, overview.totals, municipalities)
    AppCard(Modifier.fillMaxWidth().softSize(), onClick = onOpen, onClickLabel = stringResource(R.string.badges_all)) {
        Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Text(stringResource(R.string.next_goal), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            Text(resources.stickerTitle(sticker), style = MaterialTheme.typography.bodyLarge)
            ProgressBar(share.toFloat(), silent = true)
            Text(
                resources.stickerProgress(sticker, value), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A row that opens a page and says where that stands. */
@Composable
private fun ValueRow(@DrawableRes icon: Int, title: String, value: String, onClick: () -> Unit) =
    FilledRow(Modifier.clickable(role = Role.Button, onClick = onClick)) {
        ListItem(
            headlineContent = { Text(title) },
            modifier = it,
            supportingContent = { Text(value) },
            leadingContent = { SymbolIcon(icon, null) },
            trailingContent = { SymbolIcon(R.drawable.ic_chevron_right, null) },
            colors = rowColors(),
        )
    }

@Composable
private fun RankPage(onBack: () -> Unit) {
    val app = LocalContext.current.app
    val locale = LocalConfiguration.current.locales[0]
    // [ReachedDialog] does not cover an arrival.
    DisposableEffect(app) {
        app.rankPageOpen = true
        onDispose { app.rankPageOpen = false }
    }
    SubPage(stringResource(R.string.ranks_title), onBack) {
        val overview = app.overview ?: return@SubPage
        val meters = overview.meters
        RankView(
            overview.rank, Ranks.share(meters),
            stringResource(R.string.rank_collected, Measures.length(meters, locale)), wayToGo(meters),
            app.settings.shownRank, { app.settings.shownRank = it },
        )
    }
}
