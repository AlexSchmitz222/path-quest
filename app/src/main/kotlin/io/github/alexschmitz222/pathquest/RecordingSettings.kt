// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.alexschmitz222.pathquest.core.Accuracy
import io.github.alexschmitz222.pathquest.core.SearchUse
import kotlinx.coroutines.launch
import java.time.LocalDate

/** How recordings are made: the means of travel, how often a position is asked for, and what is stored. */
@Composable
internal fun RecordingSettings() {
    val context = LocalContext.current
    val settings = context.app.settings
    NextRecordingHint()
    SectionTitle(R.string.movement_next)
    MovementChoice(settings.movement) { settings.movement = it }
    SectionTitle(R.string.accuracy_title)
    ChoiceGroup(Accuracy.entries.map { Choice(it, stringResource(accuracyName(it))) }, settings.accuracy, {
        settings.accuracy = it
        // Standby says at once what it waits for now.
        if (settings.autoRecord) RecordingService.refresh(context)
    })
    Text(stringResource(accuracyText(settings.accuracy)), style = MaterialTheme.typography.bodyMedium)
    if (settings.autoRecord) Text(stringResource(accuracyAutoText(settings.accuracy)), style = MaterialTheme.typography.bodyMedium)
    AutoRecordToggle()
    SaveTracksToggle()
    if (settings.autoRecord) BackgroundUse()
}

/** What automatic recording costs. Android tells no app its share of the battery, so this counts how long it looked for the position. */
@Composable
private fun BackgroundUse() {
    val context = LocalContext.current
    val today = LocalDate.now().toEpochDay()
    SectionTitle(R.string.background_title)
    for ((label, day) in listOf(R.plurals.background_today to today, R.plurals.background_yesterday to today - 1)) {
        SearchUseRow(label, context.app.settings.searchUse.on(day))
    }
    Text(stringResource(R.string.background_text), style = MaterialTheme.typography.bodyMedium)
    PillButton(stringResource(R.string.background_open), {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }, icon = R.drawable.ic_open_in_new)
}

/** Nothing as long as there was no search. */
@Composable
internal fun SearchUseToday() {
    val day = LocalContext.current.app.settings.searchUse.on(LocalDate.now().toEpochDay())
    if (day.searches > 0) SearchUseRow(R.plurals.background_today, day)
}

@Composable
private fun SearchUseRow(label: Int, day: SearchUse.Day) =
    InfoRow(R.drawable.ic_battery_outline, pluralStringResource(label, day.searches, day.searches, day.minutes))

/** Off asks what is to become of the tracks there are. */
@Composable
private fun SaveTracksToggle() {
    val app = LocalContext.current.app
    val scope = rememberCoroutineScope()
    var asking by rememberSaveable { mutableStateOf<Int?>(null) }
    SettingToggle(
        R.drawable.ic_map_marker_path, R.string.save_tracks, app.settings.saveTracks,
        { wanted ->
            if (wanted) {
                app.saveTracks(true)
            } else {
                scope.launch {
                    val tracks = app.read(null) { app.store.trackIds().size } ?: return@launch
                    if (tracks > 0) asking = tracks else app.saveTracks(false)
                }
            }
        },
        R.string.save_tracks_short, R.string.save_tracks_hint,
    )
    asking?.let { tracks ->
        KeepOrDeleteDialog(
            R.string.save_tracks_off_title, pluralStringResource(R.plurals.save_tracks_off_text, tracks, tracks),
            onKeep = {
                asking = null
                app.saveTracks(false)
            },
            onDelete = {
                asking = null
                app.saveTracks(false)
                app.scope.launch {
                    app.read(Unit) {
                        app.store.deleteAllTracks()
                        // A track that was shared is still there as a copy.
                        app.clearShared()
                    }
                    app.changes++
                }
            },
            onCancel = { asking = null },
        )
    }
}

@StringRes
private fun accuracyName(accuracy: Accuracy): Int = when (accuracy) {
    Accuracy.SAVING -> R.string.accuracy_saving
    Accuracy.BALANCED -> R.string.accuracy_balanced
    Accuracy.PRECISE -> R.string.accuracy_precise
}

@StringRes
private fun accuracyText(accuracy: Accuracy): Int = when (accuracy) {
    Accuracy.SAVING -> R.string.accuracy_saving_text
    Accuracy.BALANCED -> R.string.accuracy_balanced_text
    Accuracy.PRECISE -> R.string.accuracy_precise_text
}

@StringRes
private fun accuracyAutoText(accuracy: Accuracy): Int = when (accuracy) {
    Accuracy.SAVING -> R.string.accuracy_saving_auto
    Accuracy.BALANCED -> R.string.accuracy_balanced_auto
    Accuracy.PRECISE -> R.string.accuracy_precise_auto
}
