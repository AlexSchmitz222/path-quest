// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.alexschmitz222.pathquest.core.Gain
import io.github.alexschmitz222.pathquest.core.MapTarget
import io.github.alexschmitz222.pathquest.core.Measures
import io.github.alexschmitz222.pathquest.core.Movement
import io.github.alexschmitz222.pathquest.core.RecordingPhase
import io.github.alexschmitz222.pathquest.core.RecordingResult
import io.github.alexschmitz222.pathquest.core.SearchEnd
import io.github.alexschmitz222.pathquest.core.StandbyPhase
import java.util.Date
import kotlin.math.roundToLong
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** So far the time runs on without a new point, as long as the reception counts as there. */
private const val AHEAD_MILLIS = 30_000L
private const val TICK_MILLIS = 1_000L

/** What [RoadBook.preview][io.github.alexschmitz222.pathquest.core.RoadBook.preview] brings, and what the page shows with it. */
private class Summary(val meters: Double, val gain: Gain, val waiting: Set<String>, val target: MapTarget?)

/** Read from storage: whether a recording waits to be resumed, and the one that waits to be kept. */
private class Stored(val interrupted: Boolean, val summary: Summary?)

private fun PathQuestApp.readSummary(): Summary? {
    val gain = book.preview() ?: return null
    val pending = store.pending() ?: return null
    val waiting = store.waiting().filter { it.recording == pending.recording }.mapTo(HashSet()) { it.region }
    val kinds = settings.kinds
    val lines = pending.lines.values.flatten().filter { it.kind in kinds }
    return Summary(pending.summary.meters, gain, waiting, MapTarget.of(lines))
}

/** Start, watch and end a recording; then keep or discard it. */
@Composable
fun RecordPage(open: (Page) -> Unit) {
    val context = LocalContext.current
    val app = context.app
    val recording = app.recording
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val tick = rememberTick()
    val snackbar = remember { SnackbarHostState() }
    fun say(text: Int) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(resources.getString(text))
        }
    }

    // Null while unknown, also after a recording until it is read anew: nothing may start before it is known that no recording
    // waits to be resumed.
    val stored by produceState<Stored?>(null, app.changes, recording.active) {
        value = if (recording.active) {
            null
        } else {
            Stored(app.read(false) { app.store.openRecording() != null }, app.read(null) { app.readSummary() })
        }
    }

    // What the start was for, kept while a question of Android is open.
    var resume by rememberSaveable { mutableStateOf(false) }
    // Null: no dialog; else whether it is about the receiver being off.
    var dialog by rememberSaveable { mutableStateOf<Boolean?>(null) }

    fun start() = RecordingService.start(context, resume)
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) say(R.string.record_no_notifications)
        start()
    }
    fun checkAndStart() {
        when {
            !context.receiverOn() -> dialog = true
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !app.settings.askedNotifications &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED -> {
                app.settings.askedNotifications = true
                askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            else -> start()
        }
    }
    val askLocation = rememberLocationRequest {
        if (it == LocationAccess.PRECISE) checkAndStart() else dialog = false
    }
    fun begin(resumed: Boolean) {
        resume = resumed
        if (context.locationAccess() == LocationAccess.PRECISE) checkAndStart() else askLocation()
    }

    // The tile or the shortcut: like the button, but only if nothing is running or waits to be resumed.
    val known = stored
    LaunchedEffect(app.request, recording.active, known) {
        if (!app.request || (!recording.active && known == null)) return@LaunchedEffect
        app.request = false
        if (!recording.active && known?.interrupted == false) begin(resumed = false)
    }

    LaunchedEffect(recording.problem) {
        if (recording.problem != null) {
            recording.problem = null
            say(R.string.record_failed)
        }
    }
    LaunchedEffect(recording.result) {
        val result = recording.result ?: return@LaunchedEffect
        recording.result = null
        tick()
        if (result == RecordingResult.TOO_SHORT) say(R.string.record_too_short)
    }
    LifecycleStartEffect(recording) {
        recording.watched = true
        onStopOrDispose { recording.watched = false }
    }

    Box(Modifier.fillMaxSize()) {
        SubPage(
            stringResource(R.string.page_record), null,
            actions = {
                ToolButton(R.drawable.ic_map_marker_path, stringResource(R.string.page_tracks), { open(Page.TRACKS) })
                ToolButton(R.drawable.ic_cog, stringResource(R.string.page_settings), { open(Page.SETTINGS) })
            },
        ) {
            when {
                recording.active -> Running()
                known == null -> {}
                known.interrupted -> Interrupted(
                    onResume = { begin(resumed = true) },
                    onFinish = {
                        app.scope.launch {
                            val result = app.finishInterrupted() ?: return@launch
                            recording.result = result
                            // The recording never ran, so nobody else asks for what it left waiting.
                            app.opened()
                        }
                    },
                )
                else -> {
                    known.summary?.let { SummaryCard(it, open) }
                    SectionTitle(R.string.movement_next)
                    MovementChoice(app.settings.movement) { app.settings.movement = it }
                    if (app.settings.movement == Movement.TRAIN) {
                        InfoRow(R.drawable.ic_information_outline, stringResource(R.string.record_train_tip))
                    }
                    PillButton(
                        stringResource(R.string.record_start), { begin(resumed = false) },
                        kind = if (known.summary == null) PillKind.Primary else PillKind.Tonal,
                        icon = R.drawable.ic_record_circle_outline,
                    )
                    AutoRecordToggle()
                    recording.standby?.let { StandbyNow(it) }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(Spacing.small))
    }
    dialog?.let { off -> LocationDialog(off) { dialog = null } }
}

@Composable
private fun Running() {
    val context = LocalContext.current
    val recording = context.app.recording
    val locale = LocalConfiguration.current.locales[0]
    val movement = recording.movement ?: return

    // The recorder counts up to the newest point; in between the page counts on, so that the time runs.
    fun ahead() = recording.secondsAt?.let { minOf(SystemClock.elapsedRealtime() - it, AHEAD_MILLIS) } ?: 0L
    val ahead = remember(recording.seconds) { mutableLongStateOf(if (recording.phase == RecordingPhase.RUNNING) ahead() else 0L) }
    var receiverOff by remember { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(ahead) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                receiverOff = !context.receiverOn()
                if (recording.phase == RecordingPhase.RUNNING) ahead.longValue = ahead()
                delay(TICK_MILLIS)
            }
        }
    }
    // As the notification says it: in a pause the receiver is not needed.
    val off = receiverOff && recording.phase != RecordingPhase.PAUSED
    val state = when {
        off -> R.string.recording_no_location
        recording.phase == RecordingPhase.RESTING -> R.string.recording_resting
        recording.phase == RecordingPhase.PAUSED -> R.string.recording_paused
        else -> R.string.recording_running
    }

    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.small), verticalAlignment = Alignment.CenterVertically) {
                SymbolIcon(movementIcon(movement), null)
                Text(stringResource(movementName(movement)), style = MaterialTheme.typography.titleMedium)
            }
            if (recording.automatic) InfoRow(R.drawable.ic_information_outline, stringResource(R.string.auto_running))
            Text(
                stringResource(state), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(Measures.length(recording.meters, locale), style = MaterialTheme.typography.displayMedium)
            val time = Measures.duration(recording.seconds * 1000 + ahead.longValue)
            val speed = recording.speed?.let { Measures.speed(it, locale) } ?: "–"
            // With a large font side by side would cut the numbers apart.
            if (LocalDensity.current.fontScale > MAX_THUMB_FONT_SCALE) {
                Value(R.string.record_time, time)
                Value(R.string.record_speed, speed)
            } else {
                Row {
                    Value(R.string.record_time, time, Modifier.weight(1f))
                    Value(R.string.record_speed, speed, Modifier.weight(1f))
                }
            }
            if (!off && recording.phase == RecordingPhase.RUNNING && !recording.reception) {
                InfoRow(R.drawable.ic_information_outline, stringResource(R.string.record_no_reception))
            }
        }
    }
    PillButton(
        stringResource(R.string.recording_stop), { RecordingService.stop(context) },
        kind = PillKind.Danger, icon = R.drawable.ic_stop,
    )
}

/** What automatic recording waits for, so that nobody has to guess why nothing begins. */
@Composable
private fun StandbyNow(standby: StandbyState) {
    val context = LocalContext.current
    val clock = remember(context) { DateFormat.getTimeFormat(context) }
    var now by remember(standby) { mutableLongStateOf(System.currentTimeMillis()) }
    var receiverOff by remember { mutableStateOf(!context.receiverOn()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    // Neither the end of a pause nor the switch of the receiver is told by the service: it sleeps then.
    LaunchedEffect(standby) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = System.currentTimeMillis()
                receiverOff = !context.receiverOn()
                delay(TICK_MILLIS)
            }
        }
    }
    val until = standby.pausedUntil?.takeIf { it > now }
    val state = when {
        receiverOff -> stringResource(R.string.recording_no_location)
        !standby.sensor -> stringResource(R.string.standby_no_sensor)
        standby.phase == StandbyPhase.PROBING -> stringResource(R.string.standby_probing)
        until == null -> stringResource(R.string.standby_waiting)
        standby.phase == StandbyPhase.HELD -> stringResource(R.string.standby_held_until, clock.format(Date(until)))
        // The clock shows whole minutes, and the pause is often shorter: rounded up it is still true.
        else -> stringResource(R.string.standby_resting_until, clock.format(Date(until + DateUtils.MINUTE_IN_MILLIS - 1)))
    }
    val icon = if (receiverOff || !standby.sensor) R.drawable.ic_alert_outline else R.drawable.ic_information_outline
    Column {
        InfoRow(icon, state, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        InfoRow(
            R.drawable.ic_history,
            standby.lastMoved?.let { stringResource(R.string.standby_moved, clock.format(Date(it))) }
                ?: stringResource(R.string.standby_never_moved),
        )
        val search = when (standby.lastSearch) {
            SearchEnd.NO_RECEPTION -> R.string.standby_no_reception
            SearchEnd.NOT_TRAVELLING -> R.string.standby_not_travelling
            null -> null
        }
        if (search != null && standby.phase == StandbyPhase.WAITING) InfoRow(R.drawable.ic_crosshairs_gps, stringResource(search))
        SearchUseToday()
    }
}

/** A number with what it is, read as one by TalkBack. */
@Composable
private fun Value(label: Int, value: String, modifier: Modifier = Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
private fun Interrupted(onResume: () -> Unit, onFinish: () -> Unit) {
    val finishing = LocalContext.current.app.finishing
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Text(stringResource(R.string.record_interrupted), style = MaterialTheme.typography.titleMedium)
            PillButton(
                stringResource(R.string.record_resume), onResume,
                kind = PillKind.Primary, icon = R.drawable.ic_record_circle_outline, enabled = !finishing,
            )
            PillButton(stringResource(R.string.record_finish), onFinish, icon = R.drawable.ic_stop, enabled = !finishing)
        }
    }
}

@Composable
private fun SummaryCard(summary: Summary, open: (Page) -> Unit) {
    val app = LocalContext.current.app
    val locale = LocalConfiguration.current.locales[0]
    val resources = LocalResources.current
    // One decision only: a second tap must not come before the first is done.
    var busy by remember(summary) { mutableStateOf(false) }
    var discarding by rememberSaveable { mutableStateOf(false) }
    val gain = summary.gain
    val game = app.settings.game

    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Text(
                stringResource(R.string.summary_title), Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            if (summary.meters.roundToLong() > 0) InfoRow(
                R.drawable.ic_map_marker_path,
                stringResource(R.string.summary_travelled, Measures.length(summary.meters, locale)),
            )
            val new = gain.meters.roundToLong() > 0
            if (new) InfoRow(
                R.drawable.ic_road_variant, stringResource(R.string.summary_new, Measures.length(gain.meters, locale)),
            )
            if (gain.streets > 0) InfoRow(
                R.drawable.ic_check, pluralStringResource(R.plurals.summary_streets, gain.streets, gain.streets),
            )
            for (id in gain.districts) {
                val district = app.districts.of(id) ?: continue
                InfoRow(R.drawable.ic_flag_outline, stringResource(R.string.summary_district, districtName(district)))
            }
            val stickers = if (game) gain.stickers.filter { app.settings.shows(it.family) } else emptyList()
            for (sticker in stickers) InfoRow(R.drawable.ic_medal_outline, resources.stickerTitle(sticker))
            val rank = gain.rank.takeIf { game }
            if (rank != null) InfoRow(
                R.drawable.ic_trophy, stringResource(R.string.rank_reached, stringResource(rankName(rank))),
            )
            // While road data is missing, there may still be something new.
            val nothing = !new && gain.streets == 0 && gain.districts.isEmpty() && stickers.isEmpty() && rank == null
            if (nothing && summary.waiting.isEmpty()) {
                InfoRow(R.drawable.ic_information_outline, stringResource(R.string.summary_nothing_new))
            }
            MissingRoads(summary.waiting)

            PillButton(
                stringResource(R.string.summary_keep),
                {
                    busy = true
                    app.scope.launch {
                        app.read(null) { app.book.keep() }?.let { app.celebrate(it, kept = true) }
                        busy = false
                    }
                },
                kind = PillKind.Primary, icon = R.drawable.ic_check, enabled = !busy,
            )
            if (summary.target != null) PillButton(
                stringResource(R.string.summary_map),
                {
                    app.mapTarget = summary.target
                    open(Page.MAP)
                },
                icon = R.drawable.ic_map,
            )
            PillButton(
                stringResource(R.string.summary_discard), { discarding = true },
                kind = PillKind.Danger, icon = R.drawable.ic_delete_outline, enabled = !busy,
            )
            Text(
                stringResource(R.string.summary_auto_keep), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (discarding) AlertDialog(
        onDismissRequest = { discarding = false },
        title = { Text(stringResource(R.string.summary_discard_title)) },
        text = { Text(stringResource(R.string.summary_discard_text)) },
        confirmButton = {
            TextButton({
                discarding = false
                busy = true
                app.scope.launch {
                    app.read(Unit) { app.book.discard() }
                    busy = false
                }
            }) { Text(stringResource(R.string.summary_discard)) }
        },
        dismissButton = { TextButton({ discarding = false }) { Text(stringResource(R.string.cancel)) } },
    )
}
