// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.launch

/** Everything that goes online, each only if the user chooses it. */
@Composable
internal fun OnlineSettings() {
    val settings = LocalContext.current.app.settings
    AutoRoadsToggle()
    SettingToggle(
        R.drawable.ic_map, R.string.online_maps, settings.onlineMap, { settings.onlineMap = it },
        R.string.online_maps_short, R.string.online_maps_hint,
    )
    SettingToggle(
        R.drawable.ic_update, R.string.update_check, settings.updateCheck, { settings.updateCheck = it },
        R.string.update_check_short, R.string.update_check_hint,
    )
    UpdateNow()
}

/** The button that asks GitHub now, and what it said. */
@Composable
private fun UpdateNow() {
    val context = LocalContext.current
    val app = context.app
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var answer by remember { mutableStateOf<Int?>(null) }
    PillButton(
        stringResource(R.string.update_now),
        {
            checking = true
            scope.launch {
                answer = when (app.checkForUpdate()) {
                    null -> R.string.update_failed
                    false -> R.string.update_up_to_date
                    true -> null
                }
                checking = false
            }
        },
        icon = R.drawable.ic_refresh, enabled = !checking,
    )
    val said = if (checking) R.string.update_checking else answer
    said?.let {
        Text(stringResource(it), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyMedium)
    }
    app.availableUpdate?.let { version ->
        InfoRow(R.drawable.ic_information_outline, stringResource(R.string.update_available, version))
        PillButton(stringResource(R.string.update_open), { context.openLink(UpdateCheck.RELEASES_PAGE) }, icon = R.drawable.ic_open_in_new)
    }
}
