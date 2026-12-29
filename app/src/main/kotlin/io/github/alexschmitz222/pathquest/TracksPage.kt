// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import io.github.alexschmitz222.pathquest.core.Measures
import io.github.alexschmitz222.pathquest.core.Track
import io.github.alexschmitz222.pathquest.core.TrackInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Reading that takes less time shows no progress, it would only flash. */
private const val PROGRESS_AFTER_MILLIS = 300L

private class TrackList(val tracks: List<TrackInfo>, val damaged: List<String>, val newer: Int)

/** Newest first, those without a time last. Reads one track after the other and tells [onProgress] how far it is, 0 to 1. */
private fun PathQuestApp.readTracks(onProgress: (Float) -> Unit): TrackList {
    val ids = store.trackIds()
    val tracks = ids
        .mapIndexedNotNull { index, id -> store.trackInfo(id).also { onProgress((index + 1f) / ids.size) } }
        .sortedByDescending { it.start ?: Long.MIN_VALUE }
    val (newer, damaged) = store.unreadableTracks().partition { it.newer }
    return TrackList(tracks, damaged.map { it.file }, newer.size)
}

/** The list of the stored tracks, or the one that is open. */
@Composable
fun TracksPage(onBack: () -> Unit) {
    val app = LocalContext.current.app
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    // Held here, so that going back from a track finds the same place.
    val listState = rememberLazyListState()
    val snackbar = remember { SnackbarHostState() }
    val swipe = rememberBackSwipe(open != null) { open = null }
    var progress by remember { mutableFloatStateOf(0f) }
    val data by produceState<TrackList?>(null, app.changes) { value = app.read(value) { app.readTracks { progress = it } } }
    val slow by produceState(false) {
        delay(PROGRESS_AFTER_MILLIS)
        value = true
    }

    // The card of the import stands at the top of the list, also when another app sent the files.
    val importing = app.gpxImport.step != null || app.gpxImport.waiting.isNotEmpty()
    LaunchedEffect(importing) {
        if (!importing) return@LaunchedEffect
        open = null
        listState.scrollToItem(0)
    }

    fun say(text: Int) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(resources.getString(text))
        }
    }

    fun delete(track: Track) {
        open = null
        scope.launch {
            val deleted = app.read(false) {
                app.store.deleteTrack(track.id)
                true
            }
            app.changes++
            if (!deleted) return@launch
            snackbar.currentSnackbarData?.dismiss()
            val answer = snackbar.showSnackbar(
                resources.getString(R.string.track_deleted), resources.getString(R.string.undo),
                duration = SnackbarDuration.Long,
            )
            if (answer == SnackbarResult.ActionPerformed) {
                app.read(Unit) { app.store.saveTrack(track) }
                app.changes++
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        AnimatedContent(open, swipe, transitionSpec = slideTransition(rememberMotion()) { if (it == null) 0 else 1 }, label = "tracks") { id ->
            if (id == null) TrackRows(data, { progress }, slow, listState, onBack) { open = it }
            else TrackPage(id, { open = null }, ::delete, ::say)
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(Spacing.small))
    }
}

@Composable
private fun TrackRows(
    data: TrackList?, progress: () -> Float, slow: Boolean, listState: LazyListState, onBack: () -> Unit, onOpen: (String) -> Unit,
) {
    val app = LocalContext.current.app
    ListPage(stringResource(R.string.page_tracks), onBack, state = listState) {
        item("import") { GpxImportCard() }
        if (data == null) {
            if (slow) item("reading") { TitledCard(stringResource(R.string.tracks_reading)) { ProgressBar(progress()) } }
            return@ListPage
        }
        if (data.damaged.isNotEmpty()) item("damaged") { Damaged(data.damaged) }
        if (data.newer > 0) item("newer") {
            InfoRow(R.drawable.ic_information_outline, pluralStringResource(R.plurals.tracks_newer, data.newer, data.newer))
        }
        if (data.tracks.isEmpty()) item("empty") {
            EmptyState(
                R.drawable.ic_map_marker_path,
                stringResource(if (app.settings.saveTracks) R.string.tracks_empty else R.string.tracks_off),
            )
        }
        items(data.tracks, key = { "track-${it.id}" }) { track -> TrackRow(track) { onOpen(track.id) } }
    }
}

@Composable
private fun TrackRow(track: TrackInfo, onClick: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val date = track.start?.let { formatDate(it) }
    val movement = stringResource(movementName(track.movement))
    val details = listOfNotNull(
        date.takeIf { track.name != null },
        Measures.length(track.meters, locale),
        track.duration?.let(Measures::duration),
    ).joinToString(" · ")
    FilledRow(Modifier.clickable(role = Role.Button, onClick = onClick)) {
        ListItem(
            headlineContent = { Text(track.name ?: date ?: movement) },
            modifier = it,
            supportingContent = { Text(details) },
            leadingContent = { SymbolIcon(movementIcon(track.movement), movement) },
            colors = rowColors(),
        )
    }
}

@Composable
private fun Damaged(files: List<String>) {
    val app = LocalContext.current.app
    val scope = rememberCoroutineScope()
    var asking by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        InfoRow(R.drawable.ic_alert_outline, pluralStringResource(R.plurals.tracks_unreadable, files.size, files.size))
        PillButton(stringResource(R.string.delete), { asking = true }, kind = PillKind.Danger, icon = R.drawable.ic_delete_outline)
    }
    if (asking) AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text(stringResource(R.string.tracks_unreadable_delete)) },
        confirmButton = {
            TextButton({
                asking = false
                scope.launch {
                    app.read(Unit) { files.forEach(app.store::removeUnreadable) }
                    app.changes++
                }
            }) { Text(stringResource(R.string.delete)) }
        },
        dismissButton = { TextButton({ asking = false }) { Text(stringResource(R.string.cancel)) } },
    )
}
