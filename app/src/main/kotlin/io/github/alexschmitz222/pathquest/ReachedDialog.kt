// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.delay

/** The confetti comes first. */
private const val AFTER_MILLIS = 1_800L

/**
 * What was reached since the dialog was last closed. It waits while a recording runs, and while the page of the rank shows the
 * arrival of a new one.
 */
@Composable
fun ReachedDialog() {
    val app = LocalContext.current.app
    val resources = LocalResources.current
    val news = app.news ?: return
    // The news can be there before the numbers are read again.
    val rank = maxOf(app.overview?.rank ?: 0, news.rank ?: 0)
    val arriving = app.rankPageOpen && rank > app.settings.shownRank
    val waits = app.recording.active || arriving
    // Anew with every further piece of news, but not after turning the device.
    var due by rememberSaveable(news) { mutableStateOf(false) }
    LaunchedEffect(news, waits) {
        if (waits) {
            due = false
        } else if (!due) {
            delay(AFTER_MILLIS)
            due = true
        }
    }
    if (!due || waits) return

    val stickers = news.stickers.distinct()
    val districts = news.districts.distinct().mapNotNull(app.districts::of)
    val onlyStickers = news.rank == null && districts.isEmpty()
    AlertDialog(
        onDismissRequest = { app.news = null },
        title = {
            Text(
                if (onlyStickers) pluralStringResource(R.plurals.reached_title, stickers.size)
                else stringResource(R.string.reached_title_other),
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
                news.rank?.let {
                    InfoRow(R.drawable.ic_check_circle, stringResource(R.string.rank_reached, stringResource(rankName(it))))
                }
                for (district in districts) {
                    InfoRow(R.drawable.ic_check_circle, stringResource(R.string.summary_district, districtName(district)))
                }
                for (sticker in stickers) InfoRow(R.drawable.ic_check_circle, resources.stickerTitle(sticker))
            }
        },
        confirmButton = { TextButton({ app.news = null }) { Text(stringResource(R.string.reached_ok)) } },
    )
}
