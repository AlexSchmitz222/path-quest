// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop

/** So far a label of the tabs may shrink; at 200 % font size it is then still larger than normal. */
private const val LABEL_SHRINK = 0.7f

/** The pages. Those with [tab] stand in the bar at the bottom, or at the side of a wide window; the others are opened from a page and lead back to it. */
enum class Page(@param:StringRes val title: Int, @param:DrawableRes val icon: Int, val tab: Boolean) {
    MAP(R.string.page_map, R.drawable.ic_map, true),
    RECORD(R.string.page_record, R.drawable.ic_record_circle_outline, true),
    PROGRESS(R.string.page_progress, R.drawable.ic_trophy, true),
    REGIONS(R.string.page_regions, R.drawable.ic_download, false),
    TRACKS(R.string.page_tracks, R.drawable.ic_map_marker_path, false),
    SETTINGS(R.string.page_settings, R.drawable.ic_cog, false),
    SEARCH(R.string.page_search, R.drawable.ic_magnify, false),
    AUTOMATIC(R.string.page_automatic, R.drawable.ic_history, false),
}

/** [requested]: a page to open from outside, answered with [onRequested]. */
@Composable
fun MainScreen(requested: Page? = null, onRequested: () -> Unit = {}) {
    // The open pages, the visible one last.
    var pages by rememberSaveable { mutableStateOf(listOf(Page.MAP)) }
    val open: (Page) -> Unit = { page -> pages = if (page.tab) listOf(Page.MAP, page).distinct() else pages - page + page }
    val back: () -> Unit = { if (pages.size > 1) pages = pages.dropLast(1) }
    val swipe = rememberBackSwipe(pages.size > 1, back)
    val motion = rememberMotion()
    // The map keeps its place while another page is open; the other pages start anew.
    val mapState = rememberSaveableStateHolder()
    val app = LocalContext.current.app
    val tick = rememberTick()
    LifecycleEventEffect(Lifecycle.Event.ON_START) { app.opened() }
    val shown = pages.last()
    LaunchedEffect(shown) { CrashLog.mark("page ${shown.name}") }
    val home = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    // Tapped while it is open, the tab of the map leads back to the whole of it: one swipe can move Germany off the screen.
    val openTab: (Page) -> Unit = { page -> if (page == Page.MAP && page == shown) home.tryEmit(Unit) else open(page) }
    // The page "Record" takes [PathQuestApp.request]; it must be open for that.
    LaunchedEffect(requested) {
        if (requested != null) {
            open(requested)
            onRequested()
        }
    }
    // Files of another app are read on the page that asks about them, after a recording, and not over what it brought.
    LaunchedEffect(app) {
        val import = app.gpxImport
        snapshotFlow {
            listOf(import.waiting, import.afterRecording, import.step == null, app.recording.active, pages.last(), app.changes)
        }.collectLatest {
            if (import.waiting.isEmpty() || import.step != null || app.recording.active) return@collectLatest
            val summary = pages.last() == Page.RECORD && import.afterRecording
            if (summary && app.read(false) { app.store.pending() != null }) return@collectLatest
            open(Page.TRACKS)
            import.takeWaiting()
        }
    }
    // What a recording left waiting is matched or loaded once it is over; at the start ON_START does it. Not in the
    // background: road data is only loaded while the app is on the screen.
    LaunchedEffect(app) {
        snapshotFlow { app.recording.active }.drop(1).collect { active -> if (!active && app.visible) app.opened() }
    }
    // The hidden surprise, with the code of Plate Quest: swipe up, up, down, down, left, right, left, right.
    Box(Modifier.swipeCode { tick(); app.celebrations.glow(great = true) }) {
        val wide = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() } >= WideWidth
        Scaffold(bottomBar = { if (shown.tab && !wide) TabBar(shown, openTab) }) { insets ->
            Row {
                val rail = shown.tab && wide
                if (rail) TabRail(shown, openTab)
                val taken = if (rail) WindowInsets.safeDrawing.only(WindowInsetsSides.Start) else WindowInsets()
                AnimatedContent(
                    shown, Modifier.weight(1f).consumeWindowInsets(taken).then(swipe),
                    transitionSpec = slideTransition(motion) { it.ordinal }, label = "page",
                ) { page ->
                    // Below the map nothing stays empty: without the bar it reaches the edge, and only its buttons keep away.
                    val bottom = PaddingValues(bottom = if (page == Page.MAP && wide) 0.dp else insets.calculateBottomPadding())
                    Box(Modifier.fillMaxSize().padding(bottom).consumeWindowInsets(bottom)) {
                        if (page == Page.MAP) mapState.SaveableStateProvider(page) { MapPage(open, home) }
                        else Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).pageWidth()) {
                            when (page) {
                                Page.MAP -> Unit
                                Page.SETTINGS -> SettingsPage(back)
                                Page.REGIONS -> RegionsPage(back)
                                Page.TRACKS -> TracksPage(back)
                                Page.SEARCH -> SearchPage(back)
                                Page.AUTOMATIC -> AutomaticPage(back)
                                Page.RECORD -> RecordPage(open)
                                Page.PROGRESS -> ProgressPage(open)
                            }
                        }
                    }
                }
            }
        }
        CelebrationLayer()
    }
    ReachedDialog()
    val failed = app.storageFailed
    val damaged = app.damaged
    // One dialog at a time.
    if (failed != null) StorageDialog(failed) { app.storageFailed = null }
    else if (damaged != null) DamagedDialog(damaged, app::setDamagedAside) { app.damaged = null }
}

private val tabs = Page.entries.filter { it.tab }

/** The guide [HowTo] shows the same bar, without room for the one of the system. [mark] is added to each of its buttons. */
@Composable
internal fun TabBar(
    shown: Page,
    open: (Page) -> Unit,
    windowInsets: WindowInsets = NavigationBarDefaults.windowInsets,
    mark: (Page) -> Modifier = { Modifier },
) = NavigationBar(windowInsets = windowInsets) {
    for (page in tabs) {
        NavigationBarItem(page == shown, { open(page) }, { SymbolIcon(page.icon, null) }, mark(page), label = { TabLabel(page) })
    }
}

@Composable
private fun TabRail(shown: Page, open: (Page) -> Unit) = NavigationRail {
    for (page in tabs) NavigationRailItem(page == shown, { open(page) }, { SymbolIcon(page.icon, null) }, label = { TabLabel(page) })
}

/** One line always: with a large font the label shrinks a little instead of splitting a word. */
@Composable
private fun TabLabel(page: Page) {
    val style = MaterialTheme.typography
    Text(
        stringResource(page.title), Modifier.padding(horizontal = Spacing.tiny), maxLines = 1, softWrap = false,
        autoSize = TextAutoSize.StepBased(style.labelSmall.fontSize * LABEL_SHRINK, style.labelMedium.fontSize),
    )
}
