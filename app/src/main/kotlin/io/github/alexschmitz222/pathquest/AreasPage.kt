// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import io.github.alexschmitz222.pathquest.core.AreaKeys
import io.github.alexschmitz222.pathquest.core.AreaProgress
import io.github.alexschmitz222.pathquest.core.AreaState
import io.github.alexschmitz222.pathquest.core.MapTarget
import io.github.alexschmitz222.pathquest.core.Measures
import io.github.alexschmitz222.pathquest.core.Progress
import io.github.alexschmitz222.pathquest.core.RoadKind
import java.text.Collator
import java.text.NumberFormat
import kotlinx.coroutines.launch

private enum class Level { STATES, DISTRICTS, MUNICIPALITIES }

/** States, their districts and their municipalities, each with how much of it is collected. */
@Composable
fun AreasPage(open: (Page) -> Unit, onBack: () -> Unit) {
    val app = LocalContext.current.app
    // The opened state and district.
    var path by rememberSaveable { mutableStateOf(listOf<String>()) }
    BackHandler(path.isNotEmpty()) { path = path.dropLast(1) }
    val level = Level.entries[path.size]
    val overview = app.overview
    val locale = LocalConfiguration.current.locales[0]

    val areas = remember(overview, path) {
        when (level) {
            Level.STATES -> overview?.areas(AreaKeys::state)
            Level.DISTRICTS -> overview?.areas(AreaKeys::district)?.filter { AreaKeys.state(it.area) == path.last() }
            Level.MUNICIPALITIES -> overview?.areas { it }?.filter { AreaKeys.district(it.area) == path.last() }
        }.orEmpty()
    }

    @Composable
    fun name(area: String, at: Level): String = when (at) {
        Level.STATES -> stateName(area)
        Level.DISTRICTS -> app.districts.of(area)?.let { districtName(it) } ?: area
        // Without an index there are no names.
        Level.MUNICIPALITIES -> overview?.names?.get(area) ?: area
    }

    val collator = Collator.getInstance(locale)
    val (started, rest) = areas.partition { it.done.meters > 0 }
    val named = started.map { it to name(it.area, level) }.sortedWith(compareBy(collator) { it.second })
    val title = if (path.isEmpty()) stringResource(R.string.areas_title) else name(path.last(), Level.entries[path.size - 1])

    // Each level starts at its top.
    key(path) {
        ListPage(title, { if (path.isEmpty()) onBack() else path = path.dropLast(1) }) {
            if (overview == null) return@ListPage
            // No index and nothing collected: there is no area to name.
            if (areas.isEmpty()) item { EmptyState(R.drawable.ic_flag_outline, stringResource(R.string.progress_empty)) }
            if (overview.total == null && started.isNotEmpty()) item {
                InfoRow(R.drawable.ic_information_outline, stringResource(R.string.map_no_numbers))
            }
            items(named.size, key = { named[it].first.area }) {
                val (area, areaName) = named[it]
                AreaRow(area, areaName, level, open) { path = path + area.area }
            }
            if (rest.isNotEmpty()) item {
                if (level == Level.MUNICIPALITIES) {
                    Rest(rest.size) { rest.map { name(it.area, level) }.sortedWith(collator) }
                } else {
                    Text(
                        pluralStringResource(R.plurals.areas_rest, rest.size, rest.size),
                        Modifier.padding(Spacing.medium), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun AreaRow(area: AreaProgress, name: String, level: Level, open: (Page) -> Unit, onOpen: () -> Unit) {
    val app = LocalContext.current.app
    val settings = app.settings
    val locale = LocalConfiguration.current.locales[0]
    val municipality = level == Level.MUNICIPALITIES
    // A municipality is judged by its streets, if the user collects them.
    val judged = if (municipality && RoadKind.STREET in settings.kinds) setOf(RoadKind.STREET) else settings.kinds
    val complete = Progress.state(area, judged, settings.hardcore) == AreaState.COMPLETE

    AppCard(Modifier.fillMaxWidth(), onClick = onOpen.takeUnless { municipality }) {
        Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.small), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(name, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.tiny), verticalAlignment = Alignment.CenterVertically) {
                        if (complete) SymbolIcon(R.drawable.ic_check_circle, null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            stringResource(if (complete) R.string.area_complete else R.string.area_started),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (!municipality) SymbolIcon(R.drawable.ic_chevron_right, null)
            }
            for (kind in RoadKind.entries.filter { it in settings.kinds }) {
                val done = area.done.meters(kind)
                // Only kinds the area has; without an index, those of which something was collected.
                if (done <= 0 && (area.total?.meters(kind) ?: 0.0) <= 0) continue
                KindShare(kind, area.percent(kind), area.share(kind), Measures.length(done, locale))
            }
            val streets = area.total?.streets ?: 0
            if (level != Level.DISTRICTS && RoadKind.STREET in settings.kinds && streets > 0) {
                val number = NumberFormat.getIntegerInstance(locale)
                Text(
                    stringResource(R.string.areas_streets, number.format(area.done.streets), number.format(streets)),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (level == Level.DISTRICTS) ViewOnMap(area.area, open)
        }
    }
}

/** The share of one kind of road, or its length while there is no total to compare with. */
@Composable
private fun KindShare(kind: RoadKind, percent: Int?, share: Double?, length: String) {
    Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Text(stringResource(kindName(kind)), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(
                percent?.let { stringResource(R.string.percent, it) } ?: length,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        share?.let { ProgressBar(it.toFloat()) }
    }
}

@Composable
private fun ViewOnMap(district: String, open: (Page) -> Unit) {
    val app = LocalContext.current.app
    val scope = rememberCoroutineScope()
    PillButton(
        stringResource(R.string.summary_map),
        {
            scope.launch {
                app.mapTarget = app.read(null) { MapTarget.of(app.book.lines(district).all) } ?: return@launch
                open(Page.MAP)
            }
        },
        icon = R.drawable.ic_map,
    )
}

/** The municipalities without anything collected, by name only when asked for. */
@Composable
private fun Rest(count: Int, names: @Composable () -> List<String>) {
    var shown by rememberSaveable { mutableStateOf(false) }
    val state = stringResource(if (shown) R.string.expanded else R.string.collapsed)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        FilledRow(Modifier.clickable(role = Role.Button) { shown = !shown }.semantics { stateDescription = state }) {
            ListItem(
                headlineContent = { Text(pluralStringResource(R.plurals.areas_rest, count, count)) },
                trailingContent = { SymbolIcon(if (shown) R.drawable.ic_chevron_up else R.drawable.ic_chevron_down, null) },
                colors = rowColors(),
            )
        }
        Reveal(shown) {
            Column(Modifier.padding(horizontal = Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
                for (name in names()) Text(name, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
