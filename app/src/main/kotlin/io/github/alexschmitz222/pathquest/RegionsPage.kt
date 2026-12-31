// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.text.format.Formatter
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import io.github.alexschmitz222.pathquest.core.District
import io.github.alexschmitz222.pathquest.core.DistrictType
import io.github.alexschmitz222.pathquest.core.LoadedRoads
import io.github.alexschmitz222.pathquest.core.RoadIndex
import io.github.alexschmitz222.pathquest.core.RoadProblem
import kotlinx.coroutines.launch
import java.text.Collator
import java.time.LocalDate

/** How long waiting points are kept, see DataStore.applyDeadlines. */
private const val WAITING_DAYS = 30L

/** What the page shows of the stored data, read at once. */
private class Regions(
    val districts: List<District>,
    val loaded: Map<String, LoadedRoads>,
    val index: RoadIndex?,
    val outdated: Set<String>,
    val needed: Set<String>,
    /** With collected roads, but without road data. */
    val unloaded: Set<String>,
    /** District -> the day its oldest waiting points were saved. */
    val waiting: Map<String, Long>,
    val unreadable: List<String>,
    val host: String,
)

private fun PathQuestApp.readRegions(): Regions {
    val loaded = library.loaded().associateBy { it.district }
    return Regions(
        districts.all, loaded, library.index,
        loaded.keys.filterTo(HashSet()) { library.current(it) == false },
        book.needed(),
        unloadedRoads(),
        store.waiting().groupBy { it.region }.mapValues { (_, parts) -> parts.minOf { it.epochDay } },
        store.unreadableWaiting().map { it.file },
        library.host,
    )
}

/** The list of the districts, or the one that is open. */
@Composable
fun RegionsPage(onBack: () -> Unit) {
    val app = LocalContext.current.app
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    // Held here, so that going back from a district finds the same place.
    val listState = rememberLazyListState()
    val swipe = rememberBackSwipe(open != null) { open = null }
    val data by produceState<Regions?>(null, app.changes, app.loader.queue, app.settings.kinds, app.settings.deletedRoads) {
        value = app.read(value) { app.readRegions() }
    }
    val names = districtNames(data?.districts.orEmpty())
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    fun search() = app.loader.refreshIndex { newer ->
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(
                if (newer == 0) resources.getString(R.string.regions_none_newer)
                else resources.getQuantityString(R.plurals.regions_newer, newer, newer),
            )
        }
    }

    // The list keeps its place when a card comes in above the first row, which would leave the card out of sight.
    val loading = app.loader.queue.isNotEmpty()
    val problem = app.loader.problem
    val newHost = app.loader.newHost
    LaunchedEffect(loading, problem, newHost, app.loader.searching) {
        if (open == null && (loading || problem != null || newHost != null)) listState.requestScrollToItem(0)
    }

    Box(Modifier.fillMaxSize()) {
        AnimatedContent(open, swipe, transitionSpec = slideTransition(rememberMotion()) { if (it == null) 0 else 1 }, label = "regions") { id ->
            if (id == null) RegionList(data, names, listState, query, { query = it }, ::search, onBack) { open = it }
            else RegionDetail(data, id, names[id] ?: id) { open = null }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(Spacing.small))
    }
}

/** "Load road data automatically", here and in the settings. */
@Composable
internal fun AutoRoadsToggle() {
    val app = LocalContext.current.app
    SettingToggle(
        R.drawable.ic_download, R.string.auto_roads, app.settings.autoRoads,
        { app.settings.autoRoads = it; app.loader.automatic() }, R.string.auto_roads_short, R.string.auto_roads_hint,
    )
}

/** As [districtName], for all at once: the search and the sorting need them outside the rows. */
@Composable
private fun districtNames(districts: List<District>): Map<String, String> {
    val resources = LocalResources.current
    return remember(districts, resources) {
        districts.associate {
            it.id to when (it.type) {
                null -> it.name
                DistrictType.CITY -> resources.getString(R.string.district_city, it.name)
                DistrictType.COUNTY -> resources.getString(R.string.district_county, it.name)
            }
        }
    }
}

@Composable
private fun RegionList(
    data: Regions?,
    names: Map<String, String>,
    listState: LazyListState,
    query: String,
    onQuery: (String) -> Unit,
    onSearchNew: () -> Unit,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
) {
    val app = LocalContext.current.app
    val loader = app.loader
    val locale = LocalConfiguration.current.locales[0]
    val collator = remember(locale) { Collator.getInstance(locale) }
    val byName = Comparator<String> { a, b -> collator.compare(names[a] ?: a, names[b] ?: b) }
    val found = names.filter { (id, name) -> name.contains(query.trim(), ignoreCase = true) || id.contains(query.trim()) }.keys
    val loaded = found.filter { it in data?.loaded.orEmpty() }.sortedWith(byName)
    val unloaded = found.filter { it in data?.unloaded.orEmpty() }.sortedWith(byName)
    val states = found.filterNot { it in data?.loaded.orEmpty() || it in data?.unloaded.orEmpty() }
        .groupBy { it.take(2) }
        .map { (state, ids) -> stateName(state) to ids.sortedWith(byName) }
        .sortedWith { a, b -> collator.compare(a.first, b.first) }

    ListPage(
        stringResource(R.string.page_regions), onBack, state = listState,
        actions = {
            ToolButton(R.drawable.ic_refresh, stringResource(R.string.regions_search_new), onSearchNew, enabled = !loader.searching)
        },
    ) {
        if (data == null) return@ListPage
        if (data.host != app.agreedHost) item("host") { CardColumn { HostQuestion(data.host) } }
        loader.queue.firstOrNull()?.let { first -> item("loading") { LoadingCard(names[first] ?: first) } }
        loader.problem?.let { item("problem") { ProblemCard(it) } }
        if (data.needed.isNotEmpty()) {
            item("needed") {
                SectionTitle(R.string.regions_needed)
                Text(stringResource(R.string.regions_needed_text), style = MaterialTheme.typography.bodyMedium)
                LoadedAfterRecording()
            }
            districtRows("needed", data.needed.sortedWith(byName), data, names, onOpen)
            item("loadAll") {
                PillButton(
                    stringResource(R.string.regions_load_all), { loader.load(data.needed, keep = !app.settings.autoRoads) },
                    kind = PillKind.Primary,
                )
            }
        }
        if (data.unreadable.isNotEmpty()) item("unreadable") { UnreadableFiles(data.unreadable) }
        item("automatic") {
            AutoRoadsToggle()
        }
        data.index?.date?.let { item("date") { InfoRow(R.drawable.ic_calendar_outline, stringResource(R.string.regions_date, formatDay(it))) } }
        item("search") { SearchField(query, onQuery = onQuery) }
        if (found.isEmpty()) item("none") { EmptyState(R.drawable.ic_magnify, stringResource(R.string.search_none)) }
        if (unloaded.isNotEmpty()) {
            item("unloaded") { UnloadedRoads(data) }
            districtRows("unloaded", unloaded, data, names, onOpen)
        }
        if (loaded.isNotEmpty()) {
            item("loaded") { SectionTitle(R.string.regions_loaded) }
            districtRows("loaded", loaded, data, names, onOpen)
        }
        for ((state, ids) in states) {
            item("state-$state") { SectionTitle(state) }
            districtRows("state", ids, data, names, onOpen)
        }
    }
}

/** Above the districts with collected roads but without road data: how many, how large, and one button for all of them. */
@Composable
private fun UnloadedRoads(data: Regions) {
    val loader = LocalContext.current.app.loader
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        SectionTitle(R.string.regions_unloaded)
        Text(stringResource(R.string.regions_unloaded_text), style = MaterialTheme.typography.bodyMedium)
        Text(roadsToLoad(data.unloaded.size, data.index?.bytesOf(data.unloaded)))
        PillButton(
            // The user asks for them, so they are kept: all of them can be more than what is loaded automatically may take up.
            stringResource(R.string.regions_load_all), { loader.load(data.unloaded, keep = true) },
            kind = if (data.needed.isEmpty()) PillKind.Primary else PillKind.Tonal, enabled = loader.queue.isEmpty(),
        )
    }
}

/** "20 districts · 17 MB"; without an index only the number. */
@Composable
internal fun roadsToLoad(count: Int, bytes: Long?): String {
    val context = LocalContext.current
    return listOfNotNull(
        pluralStringResource(R.plurals.regions_count, count, count), bytes?.let { Formatter.formatShortFileSize(context, it) },
    ).joinToString(" · ")
}

private fun LazyListScope.districtRows(
    section: String, ids: List<String>, data: Regions, names: Map<String, String>, onOpen: (String) -> Unit,
) = items(ids, key = { "$section-$it" }) { id -> DistrictRow(data, id, names[id] ?: id) { onOpen(id) } }

@Composable
private fun DistrictRow(data: Regions, id: String, name: String, onClick: () -> Unit) {
    val context = LocalContext.current
    val roads = data.loaded[id]
    val details = listOfNotNull(
        (roads?.bytes ?: data.index?.regions?.get(id)?.bytes)?.let { Formatter.formatShortFileSize(context, it) },
        if (roads?.kept == false) stringResource(R.string.region_automatic) else null,
        if (id in data.outdated) stringResource(R.string.region_newer) else null,
    ).joinToString(" · ")
    FilledRow(Modifier.clickable(role = Role.Button, onClick = onClick)) {
        ListItem(
            headlineContent = { Text(name) },
            modifier = it,
            supportingContent = if (details.isEmpty()) null else { { Text(details) } },
            trailingContent = roads?.let { { SymbolIcon(R.drawable.ic_check_circle, stringResource(R.string.region_loaded)) } },
            colors = rowColors(),
        )
    }
}

@Composable
private fun CardColumn(content: @Composable () -> Unit) = AppCard(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) { content() }
}

/** Asks whether road data may be loaded from [host], for a card or a page. */
@Composable
internal fun HostQuestion(host: String) {
    val loader = LocalContext.current.app.loader
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        InfoRow(R.drawable.ic_information_outline, stringResource(R.string.regions_host, host))
        PillButton(stringResource(R.string.regions_host_agree), { loader.agree(host) })
    }
}

@Composable
private fun LoadingCard(name: String) {
    val loader = LocalContext.current.app.loader
    CardColumn {
        Text(stringResource(R.string.regions_loading, name), style = MaterialTheme.typography.titleMedium)
        ProgressBar(loader.progress)
        val left = loader.queue.size - 1
        if (left > 0) Text(pluralStringResource(R.plurals.regions_left, left, left))
        PillButton(stringResource(R.string.cancel), loader::cancel)
    }
}

@Composable
private fun ProblemCard(problem: RoadProblem) {
    val loader = LocalContext.current.app.loader
    CardColumn {
        InfoRow(R.drawable.ic_alert_outline, stringResource(problemText(problem)))
        // Trying again would not change these two.
        if (problem != RoadProblem.NO_DATA && problem != RoadProblem.APP_TOO_OLD) {
            PillButton(stringResource(R.string.retry), loader::retry)
        }
        PillButton(stringResource(R.string.close), loader::dismiss)
    }
}

/** Why road data could not be loaded. */
@StringRes
internal fun problemText(problem: RoadProblem): Int = when (problem) {
    RoadProblem.OFFLINE -> R.string.road_offline
    RoadProblem.NO_DATA -> R.string.road_no_data
    RoadProblem.APP_TOO_OLD -> R.string.road_app_too_old
    RoadProblem.DAMAGED -> R.string.road_damaged
    RoadProblem.NO_SPACE -> R.string.road_no_space
}

@Composable
private fun UnreadableFiles(files: List<String>) {
    val app = LocalContext.current.app
    val scope = rememberCoroutineScope()
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        InfoRow(R.drawable.ic_alert_outline, pluralStringResource(R.plurals.waiting_unreadable, files.size, files.size))
        PillButton(
            stringResource(R.string.delete),
            {
                scope.launch {
                    app.read(Unit) { files.forEach(app.store::removeUnreadable) }
                    app.changes++
                }
            },
            kind = PillKind.Danger,
        )
    }
}

@Composable
internal fun SearchField(query: String, modifier: Modifier = Modifier, onQuery: (String) -> Unit) {
    OutlinedTextField(
        query, onQuery, modifier.fillMaxWidth(), singleLine = true,
        label = { Text(stringResource(R.string.search)) },
        leadingIcon = { SymbolIcon(R.drawable.ic_magnify, null) },
        trailingIcon = if (query.isEmpty()) null else {
            { IconButton({ onQuery("") }) { SymbolIcon(R.drawable.ic_close, stringResource(R.string.search_clear)) } }
        },
    )
}

@Composable
private fun RegionDetail(data: Regions?, id: String, name: String, onBack: () -> Unit) {
    val app = LocalContext.current.app
    val loader = app.loader
    SubPage(name, onBack) {
        if (data == null) return@SubPage
        val context = LocalContext.current
        val roads = data.loaded[id]
        val bytes = roads?.bytes ?: data.index?.regions?.get(id)?.bytes
        val size = bytes?.let { Formatter.formatShortFileSize(context, it) } ?: stringResource(R.string.region_size_unknown)
        val state = stringResource(
            when (roads?.kept) {
                true -> R.string.region_loaded
                false -> R.string.region_automatic
                null -> R.string.region_not_loaded
            },
        )
        val date = data.index?.date
        val newer = if (id in data.outdated && date == null) stringResource(R.string.region_newer) else null
        InfoRow(
            if (roads == null) R.drawable.ic_download else R.drawable.ic_check_circle,
            listOfNotNull(state, size, newer).joinToString(" · "),
        )
        if (date != null) {
            // From which day an older file is nobody stored, only from when the newer one is.
            val text = if (id in data.outdated) R.string.region_newer_date else R.string.regions_date
            InfoRow(R.drawable.ic_calendar_outline, stringResource(text, formatDay(date)))
        }
        data.waiting[id]?.let { WaitingPoints(id, it) }
        if (id in loader.failed) {
            loader.problem?.let { ProblemCard(it) }
            loader.newHost?.let { CardColumn { HostQuestion(it) } }
        }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            if (id in loader.queue) {
                ProgressBar(if (loader.queue.first() == id) loader.progress else 0f)
                PillButton(stringResource(R.string.cancel), loader::cancel)
            } else {
                if (roads == null) PillButton(
                    stringResource(R.string.region_load), { loader.load(listOf(id), keep = true) },
                    kind = PillKind.Primary, icon = R.drawable.ic_download,
                )
                if (id in data.outdated) PillButton(
                    stringResource(R.string.region_update), { loader.load(listOf(id), keep = roads?.kept == true) },
                    kind = PillKind.Primary, icon = R.drawable.ic_refresh,
                )
                if (roads?.kept == false) PillButton(
                    stringResource(R.string.region_keep), { loader.keep(id) }, icon = R.drawable.ic_pin_outline,
                )
                if (roads != null) ConfirmedDelete(
                    R.string.delete, R.string.region_delete_title, R.string.region_delete_text,
                ) { loader.delete(id) }
            }
        }
        InfoLink(name, stringResource(R.string.region_privacy))
    }
}

@Composable
private fun WaitingPoints(id: String, savedDay: Long) {
    val app = LocalContext.current.app
    val scope = rememberCoroutineScope()
    val deleted = LocalDate.ofEpochDay(savedDay + WAITING_DAYS)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        InfoRow(R.drawable.ic_history, stringResource(R.string.region_waiting, formatDay(deleted)))
        ConfirmedDelete(R.string.region_waiting_delete, R.string.region_waiting_title, R.string.region_waiting_text) {
            scope.launch {
                app.read(Unit) {
                    app.store.waiting().filter { it.region == id }.forEach { app.store.removeWaiting(it.id) }
                }
                app.changes++
            }
        }
    }
}

/** A button that destroys something and asks first. */
@Composable
private fun ConfirmedDelete(@StringRes button: Int, @StringRes title: Int, @StringRes text: Int, onDelete: () -> Unit) {
    var asking by rememberSaveable { mutableStateOf(false) }
    PillButton(stringResource(button), { asking = true }, kind = PillKind.Danger, icon = R.drawable.ic_delete_outline)
    if (asking) AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text(stringResource(title)) },
        text = { Text(stringResource(text)) },
        confirmButton = { TextButton({ asking = false; onDelete() }) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton({ asking = false }) { Text(stringResource(R.string.cancel)) } },
    )
}
