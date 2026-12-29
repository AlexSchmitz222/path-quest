// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource

/**
 * What is needed too rarely for a button of its own on the map. [zoomButtons] is null while TalkBack is on: they are always there
 * then, and there is nothing to choose.
 */
@Composable
fun MapOptions(
    gaps: Boolean,
    onGaps: (Boolean) -> Unit,
    zoomButtons: Boolean?,
    onZoomButtons: (Boolean) -> Unit,
    onRegions: () -> Unit,
    onLegend: () -> Unit,
    onClose: () -> Unit,
) = AppSheet(stringResource(R.string.map_options), onClose) {
    SettingToggle(R.drawable.ic_vector_line, R.string.map_gaps, gaps, onGaps, short = R.string.map_gaps_short)
    if (zoomButtons != null) SettingToggle(R.drawable.ic_plus, R.string.map_zoom_buttons, zoomButtons, onZoomButtons)
    LinkRow(R.drawable.ic_download, R.string.page_regions, onRegions)
    LinkRow(R.drawable.ic_information_outline, R.string.map_legend, onLegend)
}

/** Whether the screen is explored by touch, as with TalkBack: a map cannot be zoomed with two fingers then. */
@Composable
fun rememberTouchExploration(): Boolean {
    val manager = LocalContext.current.getSystemService(AccessibilityManager::class.java)
    var on by remember(manager) { mutableStateOf(manager.isTouchExplorationEnabled) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { on = it }
        manager.addTouchExplorationStateChangeListener(listener)
        // It may have changed before the listener was there.
        on = manager.isTouchExplorationEnabled
        onDispose { manager.removeTouchExplorationStateChangeListener(listener) }
    }
    return on
}
