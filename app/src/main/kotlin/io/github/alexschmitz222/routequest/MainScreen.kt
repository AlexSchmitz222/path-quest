// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/** The pages. Those with [tab] stand in the bar at the bottom; the others are opened from a page and lead back to it. */
enum class Page(@param:StringRes val title: Int, @param:DrawableRes val icon: Int, val tab: Boolean) {
    MAP(R.string.page_map, R.drawable.ic_map, true),
    RECORD(R.string.page_record, R.drawable.ic_record_circle_outline, true),
    PROGRESS(R.string.page_progress, R.drawable.ic_trophy, true),
    REGIONS(R.string.page_regions, R.drawable.ic_download, false),
    TRACKS(R.string.page_tracks, R.drawable.ic_map_marker_path, false),
    SETTINGS(R.string.page_settings, R.drawable.ic_cog, false),
}

@Composable
fun MainScreen() {
    // The open pages, the visible one last.
    var pages by rememberSaveable { mutableStateOf(listOf(Page.MAP)) }
    val open: (Page) -> Unit = { page -> pages = if (page.tab) listOf(Page.MAP, page).distinct() else pages - page + page }
    val back: () -> Unit = { if (pages.size > 1) pages = pages.dropLast(1) }
    BackHandler(pages.size > 1, back)
    val motion = rememberMotion()
    val app = LocalContext.current.app
    val tick = rememberTick()
    LifecycleEventEffect(Lifecycle.Event.ON_START) { app.opened() }
    // The hidden surprise, with the code of Plate Quest: swipe up, up, down, down, left, right, left, right.
    Box(Modifier.swipeCode { tick(); app.celebrations.glow(great = true) }) {
        Scaffold(
            bottomBar = {
                if (pages.last().tab) NavigationBar {
                    for (page in Page.entries.filter { it.tab }) NavigationBarItem(
                        selected = page == pages.last(),
                        onClick = { open(page) },
                        icon = { SymbolIcon(page.icon, null) },
                        label = { Text(stringResource(page.title)) },
                    )
                }
            },
        ) { insets ->
            AnimatedContent(pages.last(), transitionSpec = slideTransition(motion) { it.ordinal }, label = "page") { page ->
                Box(Modifier.fillMaxSize().padding(bottom = insets.calculateBottomPadding())) {
                    when (page) {
                        Page.MAP -> MapPage(open)
                        Page.SETTINGS -> SettingsPage(back)
                        Page.REGIONS -> RegionsPage(back)
                        // Filled by the packages 9 to 13.
                        else -> SubPage(stringResource(page.title), back.takeIf { !page.tab }) {
                            EmptyState(page.icon, stringResource(R.string.page_empty))
                        }
                    }
                }
            }
        }
        CelebrationLayer()
    }
}
