// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import io.github.alexschmitz222.pathquest.core.Dates
import io.github.alexschmitz222.pathquest.core.Gpx
import io.github.alexschmitz222.pathquest.core.MapJson
import io.github.alexschmitz222.pathquest.core.Measures
import io.github.alexschmitz222.pathquest.core.RoadFile
import io.github.alexschmitz222.pathquest.core.StorageException
import io.github.alexschmitz222.pathquest.core.Track
import io.github.alexschmitz222.pathquest.core.Tracks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.maplibre.compose.camera.CameraFit
import org.maplibre.compose.util.DpPadding
import org.maplibre.spatialk.geojson.BoundingBox
import org.maplibre.spatialk.geojson.Position
import java.io.IOException
import kotlin.math.roundToInt

/** Metres a drawn track may differ from the stored one. */
private const val TOLERANCE = 3.0

/** What the page shows of a track, computed once. */
private class TrackView(val track: Track) {
    val meters = Tracks.length(track.segments)
    val speed = track.duration?.let { Tracks.averageSpeed(track.segments) }

    /** The segments stay separate lines. */
    val json = MapJson.lines(
        track.segments.map { segment ->
            Tracks.simplify(segment, TOLERANCE).flatMap { listOf((it.lat * RoadFile.E5).roundToInt(), (it.lon * RoadFile.E5).roundToInt()) }
        },
    )

    /** Null for a track without points. */
    val bounds: BoundingBox? = track.segments.flatten().takeIf { it.isNotEmpty() }?.let { points ->
        BoundingBox(
            Position(points.minOf { it.lon }, points.minOf { it.lat }),
            Position(points.maxOf { it.lon }, points.maxOf { it.lat }),
        )
    }
}

/** One stored track. [onDelete] also leaves the page; [say] shows a short message. */
@Composable
internal fun TrackPage(id: String, onBack: () -> Unit, onDelete: (Track) -> Unit, say: (Int) -> Unit) {
    val app = LocalContext.current.app
    val view by produceState<TrackView?>(null, id, app.changes) {
        // Kept while the page slides out after deleting.
        value = app.read(value) { app.store.track(id)?.let(::TrackView) } ?: value
    }
    var renaming by rememberSaveable { mutableStateOf(false) }
    var sharing by rememberSaveable { mutableStateOf(false) }
    val shown = view
    if (shown == null) {
        SubPage(stringResource(R.string.page_tracks), onBack) {}
        return
    }
    val track = shown.track
    val locale = LocalConfiguration.current.locales[0]
    val start = track.start
    SubPage(
        track.name ?: start?.let { formatDate(it) } ?: stringResource(movementName(track.movement)),
        onBack,
        actions = {
            ToolButton(R.drawable.ic_pencil_outline, stringResource(R.string.track_rename), { renaming = true })
            ToolButton(R.drawable.ic_share_variant_outline, stringResource(R.string.track_share), { sharing = true })
        },
    ) {
        shown.bounds?.let { key(id) { TrackMap(shown.json, it, Measures.length(shown.meters, locale)) } }
        Column {
            InfoRow(movementIcon(track.movement), stringResource(movementName(track.movement)))
            start?.let { InfoRow(R.drawable.ic_calendar_outline, Dates.dateTime(it, locale)) }
            InfoRow(R.drawable.ic_vector_line, stringResource(R.string.track_length, Measures.length(shown.meters, locale)))
            track.duration?.let { InfoRow(R.drawable.ic_history, stringResource(R.string.track_duration, Measures.duration(it))) }
            shown.speed?.let { InfoRow(R.drawable.ic_speedometer, stringResource(R.string.track_speed, Measures.speed(it, locale))) }
        }
        PillButton(stringResource(R.string.delete), { onDelete(track) }, kind = PillKind.Danger, icon = R.drawable.ic_delete_outline)
    }
    if (renaming) RenameDialog(track) { renaming = false }
    if (sharing) ShareDialog(track, say) { sharing = false }
}

@Composable
private fun TrackMap(json: String, bounds: BoundingBox, length: String) {
    val online = LocalContext.current.app.settings.onlineMap
    val state = rememberRoadMapState(RoadMapContent(track = json), online) {}
    val padding = Spacing.large
    LaunchedEffect(state, bounds) {
        state.awaitViewport()
        state.fitCameraToBounds(bounds, CameraFit(fitPadding = DpPadding(padding, padding, padding, padding)))
    }
    val description = stringResource(R.string.track_map, length)
    Box(Modifier.fillMaxWidth().height(MapSizes.trackMap).clip(MaterialTheme.shapes.large)) {
        RoadMap(state, Modifier.fillMaxSize().semantics { contentDescription = description })
        if (online) MapAttribution(true, Modifier.align(Alignment.BottomStart).padding(Spacing.small))
    }
}

@Composable
private fun RenameDialog(track: Track, onClose: () -> Unit) {
    val app = LocalContext.current.app
    // Typing goes on behind the name, not in front of it.
    var name by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(track.name.orEmpty().let { TextFieldValue(it, TextRange(it.length)) })
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.track_rename)) },
        text = {
            val focus = remember { FocusRequester() }
            LaunchedEffect(Unit) { focus.requestFocus() }
            OutlinedTextField(
                name, { name = it.copy(text = it.text.take(MAX_NAME)) }, Modifier.fillMaxWidth().focusRequester(focus), singleLine = true,
                label = { Text(stringResource(R.string.track_name)) },
            )
        },
        confirmButton = {
            TextButton({
                onClose()
                app.scope.launch {
                    app.read(Unit) { app.store.saveTrack(track.copy(name = name.text.trim().ifEmpty { null })) }
                    app.changes++
                }
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClose) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun ShareDialog(track: Track, say: (Int) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    // Outlives the dialog, which closes before the file is written.
    val scope = context.app.scope
    var trim by rememberSaveable { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.track_share)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                SettingToggle(null, R.string.track_trim, trim, { trim = it }, R.string.track_trim_short)
            }
        },
        confirmButton = {
            TextButton({
                scope.launch {
                    try {
                        val intent = withContext(Dispatchers.IO) {
                            val segments = if (trim) Tracks.trimEnds(track.segments) else track.segments
                            // Neither place nor date in the name of the file.
                            if (segments.isEmpty()) null
                            else context.shareIntent("path-quest-track.gpx", "application/gpx+xml", Gpx.write(track.copy(segments = segments)))
                        }
                        if (intent == null) say(R.string.track_too_short) else context.openChooser(intent)
                    } catch (e: IOException) {
                        context.app.report(StorageException("tracks", newer = false, e, failedWrite = true))
                    }
                }
                onClose()
            }) { Text(stringResource(R.string.share)) }
        },
        dismissButton = { TextButton(onClose) { Text(stringResource(R.string.cancel)) } },
    )
}
