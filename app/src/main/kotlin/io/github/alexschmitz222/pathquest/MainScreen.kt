// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.flow.drop

/** So far a label of the bar may shrink; at 200 % font size it is then still larger than normal. */
private const val LABEL_SHRINK = 0.7f

/** The pages. Those with [tab] stand in the bar at the bottom; the others are opened from a page and lead back to it. */
enum class Page(@param:StringRes val title: Int, @param:DrawableRes val icon: Int, val tab: Boolean) {
    MAP(R.string.page_map, R.drawable.ic_map, true),
    RECORD(R.string.page_record, R.drawable.ic_record_circle_outline, true),
    PROGRESS(R.string.page_progress, R.drawable.ic_trophy, true),
    REGIONS(R.string.page_regions, R.drawable.ic_download, false),
    TRACKS(R.string.page_tracks, R.drawable.ic_map_marker_path, false),
    SETTINGS(R.string.page_settings, R.drawable.ic_cog, false),
}

/** [requested]: a page to open from outside, answered with [onRequested]. */
@Composable
fun MainScreen(requested: Page? = null, onRequested: () -> Unit = {}) {
    // The open pages, the visible one last.
    var pages by rememberSaveable { mutableStateOf(listOf(Page.MAP)) }
    val open: (Page) -> Unit = { page -> pages = if (page.tab) listOf(Page.MAP, page).distinct() else pages - page + page }
    val back: () -> Unit = { if (pages.size > 1) pages = pages.dropLast(1) }
    BackHandler(pages.size > 1, back)
    val motion = rememberMotion()
    // The map keeps its place while another page is open; the other pages start anew.
    val mapState = rememberSaveableStateHolder()
    val app = LocalContext.current.app
    val tick = rememberTick()
    LifecycleEventEffect(Lifecycle.Event.ON_START) { app.opened() }
    // The page "Record" takes [PathQuestApp.request]; it must be open for that.
    LaunchedEffect(requested) {
        if (requested != null) {
            open(requested)
            onRequested()
        }
    }
    // What a recording left waiting is matched or loaded once it is over; at the start ON_START does it. Not in the
    // background: road data is only loaded while the app is on the screen.
    LaunchedEffect(app) {
        snapshotFlow { app.recording.active }.drop(1).collect { active -> if (!active && app.visible) app.opened() }
    }
    // The hidden surprise, with the code of Plate Quest: swipe up, up, down, down, left, right, left, right.
    Box(Modifier.swipeCode { tick(); app.celebrations.glow(great = true) }) {
        Scaffold(
            bottomBar = {
                if (pages.last().tab) NavigationBar {
                    for (page in Page.entries.filter { it.tab }) NavigationBarItem(
                        selected = page == pages.last(),
                        onClick = { open(page) },
                        icon = { SymbolIcon(page.icon, null) },
                        // One line always: with a large font the label shrinks a little instead of splitting a word.
                        label = {
                            Text(
                                stringResource(page.title), Modifier.padding(horizontal = Spacing.tiny), maxLines = 1, softWrap = false,
                                autoSize = TextAutoSize.StepBased(
                                    MaterialTheme.typography.labelSmall.fontSize * LABEL_SHRINK, MaterialTheme.typography.labelMedium.fontSize,
                                ),
                            )
                        },
                    )
                }
            },
        ) { insets ->
            AnimatedContent(pages.last(), transitionSpec = slideTransition(motion) { it.ordinal }, label = "page") { page ->
                Box(Modifier.fillMaxSize().padding(bottom = insets.calculateBottomPadding())) {
                    when (page) {
                        Page.MAP -> mapState.SaveableStateProvider(page) { MapPage(open) }
                        Page.SETTINGS -> SettingsPage(back)
                        Page.REGIONS -> RegionsPage(back)
                        Page.TRACKS -> TracksPage(back)
                        Page.RECORD -> RecordPage(open)
                        // Filled by package 12.
                        else -> SubPage(
                            stringResource(page.title), back.takeIf { !page.tab },
                            actions = {
                                ToolButton(R.drawable.ic_map_marker_path, stringResource(R.string.page_tracks), { open(Page.TRACKS) })
                            },
                        ) { EmptyState(page.icon, stringResource(R.string.page_empty)) }
                    }
                }
            }
        }
        CelebrationLayer()
    }
    app.storageFailed?.let { StorageDialog(it) { app.storageFailed = null } }
}
