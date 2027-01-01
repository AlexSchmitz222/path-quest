// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.DateUtils
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.alexschmitz222.pathquest.core.LeavingSign
import io.github.alexschmitz222.pathquest.core.Readiness
import io.github.alexschmitz222.pathquest.core.SearchEnd
import io.github.alexschmitz222.pathquest.core.StandbyLog
import io.github.alexschmitz222.pathquest.core.StandbyPhase
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.delay

private const val TICK_MILLIS = 1_000L

/** So many entries of today stand on the page at once, the older ones behind a row. */
private const val NEWEST = 5

/** Whether automatic recording really works, what it did today and what it costs. */
@Composable
fun AutomaticPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.app
    // Looked at anew, also after a visit to the settings of Android: nobody should read what was true half an hour ago.
    var seen by remember { mutableStateOf(0) }
    LifecycleResumeEffect(app.settings.autoRecord) {
        if (app.settings.autoRecord) RecordingService.refresh(context)
        seen++
        onPauseOrDispose {}
    }
    val checked by app.recording.checked.collectAsState()
    SubPage(stringResource(R.string.page_automatic), onBack) {
        if (!app.settings.autoRecord) {
            AutoRecordToggle()
            return@SubPage
        }
        checked?.let { State(it) }
        Today(app.recording.log)
        QuietNotification(remember(seen) { context.standbyHidden() })
        BackgroundUse(ended = today(app.recording.log).any { it is StandbyLog.NotReady && it.why == Readiness.ENDED })
    }
}

@Composable
private fun State(checked: Checked) {
    val context = LocalContext.current
    val recording = context.app.recording
    val standby = recording.standby
    val title: String
    val text: String?
    when {
        recording.active -> {
            title = stringResource(R.string.recording_running)
            text = null
        }
        checked.readiness == Readiness.READY -> {
            title = stringResource(R.string.automatic_ready)
            text = standby?.let { standbyText(it, checked.readiness) }
        }
        checked.readiness == Readiness.HELD && standby != null -> {
            title = standbyText(standby, checked.readiness)
            text = stringResource(R.string.standby_held_text)
        }
        checked.readiness == Readiness.INTERRUPTED -> {
            title = stringResource(R.string.record_interrupted)
            text = stringResource(R.string.automatic_interrupted)
        }
        else -> {
            title = stringResource(R.string.automatic_not_ready)
            text = null
        }
    }
    val icon = when {
        recording.active || checked.readiness == Readiness.READY -> R.drawable.ic_check_circle
        checked.readiness == Readiness.HELD -> R.drawable.ic_information_outline
        else -> R.drawable.ic_alert_outline
    }
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Row(
                Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                horizontalArrangement = Arrangement.spacedBy(Spacing.small), verticalAlignment = Alignment.CenterVertically,
            ) {
                SymbolIcon(icon, null)
                Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
            }
            if (text != null) Text(text, style = MaterialTheme.typography.bodyLarge)
            if (!recording.active) Text(
                stringResource(R.string.automatic_checked, context.clockTime(checked.at)), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Needs(checked, standby)
        }
    }
}

/** The four things automatic recording needs. [checked]: with every check they are looked at again. */
@Composable
private fun Needs(checked: Checked, standby: StandbyState?) {
    val context = LocalContext.current
    val recording = context.app.recording
    val request = rememberAutoRequest { RecordingService.refresh(context) }
    val location = remember(checked) {
        if (!context.receiverOn()) Readiness.LOCATION_OFF else Readiness.LOCATION_ASLEEP.takeIf { !context.locationAwake() }
    }
    val allowed = remember(checked) { context.autoNeed() == null }
    val sensorWorks = checked.readiness != Readiness.NO_SENSOR
    val since = recording.runningSince

    Need(
        R.string.automatic_location,
        stringResource(
            when (location) {
                null -> R.string.automatic_location_on
                Readiness.LOCATION_ASLEEP -> R.string.automatic_location_asleep
                else -> R.string.automatic_location_off
            },
        ),
        location == null, location?.let(::locationSettings)?.let { { context.openSettings(it) } },
    )
    Need(
        R.string.automatic_permissions, stringResource(if (allowed) R.string.automatic_allowed else R.string.automatic_not_allowed),
        allowed, request,
    )
    Need(
        R.string.automatic_sensor,
        when {
            !sensorWorks -> stringResource(R.string.standby_no_sensor_text)
            standby?.lastMoved == null -> stringResource(R.string.standby_never_moved)
            else -> stringResource(R.string.standby_moved, context.moment(standby.lastMoved))
        },
        sensorWorks, fix = null,
    )
    Need(
        R.string.automatic_service,
        if (since != null) stringResource(R.string.automatic_running, context.moment(since)) else stringResource(R.string.automatic_not_running),
        // Without the permissions it could not run.
        since != null, if (allowed) ({ RecordingService.refresh(context) }) else null,
    )
}

/** [fix]: what the button does while it is missing. */
@Composable
private fun Need(@StringRes title: Int, state: String, there: Boolean, fix: (() -> Unit)?) {
    Fact(if (there) R.drawable.ic_check else R.drawable.ic_alert_outline, stringResource(title), state)
    if (!there && fix != null) PillButton(stringResource(R.string.auto_fix), fix)
}

/** Two lines with a symbol, read as one by TalkBack. */
@Composable
private fun Fact(@DrawableRes icon: Int, label: String, text: String) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) {},
    horizontalArrangement = Arrangement.spacedBy(Spacing.medium), verticalAlignment = Alignment.CenterVertically,
) {
    SymbolIcon(icon, null, size = 20.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    Column(Modifier.weight(1f)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun Today(log: StandbyLog) {
    val entries = today(log)
    SectionTitle(R.string.automatic_today)
    if (entries.isEmpty()) {
        EmptyState(R.drawable.ic_history, stringResource(R.string.automatic_today_empty))
        return
    }
    var all by rememberSaveable { mutableStateOf(false) }
    Column {
        for (entry in entries.take(NEWEST)) Entry(entry)
        if (entries.size > NEWEST) {
            FoldRow(stringResource(R.string.automatic_earlier), all, { all = it })
            Reveal(all) { Column { for (entry in entries.drop(NEWEST)) Entry(entry) } }
        }
    }
}

private fun today(log: StandbyLog): List<StandbyLog.Event> =
    log.since(LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli())

@Composable
private fun Entry(entry: StandbyLog.Event) = when (entry) {
    is StandbyLog.Started -> Fact(R.drawable.ic_record_circle_outline, time(entry), stringResource(startedText(entry.sign)))
    is StandbyLog.Searched -> {
        val text = if (entry.end == SearchEnd.NO_RECEPTION) R.plurals.log_no_reception else R.plurals.log_not_travelling
        Fact(R.drawable.ic_crosshairs_gps, time(entry), pluralStringResource(text, entry.count, entry.count))
    }
    is StandbyLog.NotReady -> Fact(R.drawable.ic_alert_outline, time(entry), stringResource(notReadyText(entry.why)))
}

@Composable
private fun time(entry: StandbyLog.Event): String {
    val context = LocalContext.current
    val from = context.moment(entry.from)
    val until = entry.until ?: return stringResource(R.string.log_since, from)
    val end = context.moment(until)
    return if (from == end) from else stringResource(R.string.log_range, from, end)
}

@StringRes
private fun startedText(sign: LeavingSign?): Int = when (sign) {
    null -> R.string.log_started
    LeavingSign.WIFI_LOST -> R.string.log_started_wifi
    LeavingSign.AUDIO -> R.string.log_started_audio
    LeavingSign.CHARGER -> R.string.log_started_charger
}

/** Why nothing begins, in one line. */
@StringRes
private fun notReadyText(why: Readiness): Int = when (why) {
    Readiness.LOCATION_OFF -> R.string.log_location_off
    Readiness.LOCATION_ASLEEP -> R.string.log_location_asleep
    Readiness.NOT_ALLOWED -> R.string.log_not_allowed
    Readiness.NO_SENSOR -> R.string.log_no_sensor
    Readiness.INTERRUPTED -> R.string.log_interrupted
    Readiness.ENDED -> R.string.log_ended
    Readiness.HELD, Readiness.READY -> R.string.automatic_not_ready
}

/** What automatic recording waits for, or why it does not, so that nobody has to guess why nothing begins. */
@Composable
internal fun standbyText(standby: StandbyState, readiness: Readiness): String {
    val context = LocalContext.current
    val now = rememberNow(standby)
    val until = standby.pausedUntil?.takeIf { it > now }
    return when {
        readiness != Readiness.READY && readiness != Readiness.HELD -> stringResource(notReadyText(readiness))
        standby.phase == StandbyPhase.PROBING -> stringResource(R.string.standby_probing)
        until == null -> stringResource(R.string.standby_waiting)
        standby.phase == StandbyPhase.HELD -> stringResource(R.string.standby_held, context.clockTime(until))
        // The clock shows whole minutes, and the pause is often shorter: rounded up it is still true.
        else -> stringResource(R.string.standby_resting_until, context.clockTime(until + DateUtils.MINUTE_IN_MILLIS - 1))
    }
}

/** The time goes on by itself: the service does not tell when a pause ends, it sleeps then. */
@Composable
private fun rememberNow(key: Any): Long {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val now by produceState(System.currentTimeMillis(), key) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = System.currentTimeMillis()
                delay(TICK_MILLIS)
            }
        }
    }
    return now
}

/** [hidden]: the user switched it off in the settings of Android, the only place where that is possible. */
@Composable
private fun QuietNotification(hidden: Boolean) {
    val context = LocalContext.current
    val title = stringResource(R.string.automatic_notification)
    SectionTitle(title)
    InfoRow(
        R.drawable.ic_bell_outline, stringResource(if (hidden) R.string.automatic_notification_hidden else R.string.automatic_notification_shown),
        trailing = { InfoButton(title, stringResource(R.string.automatic_notification_text)) },
    )
    PillButton(
        stringResource(if (hidden) R.string.standby_show else R.string.standby_hide), { context.openSettings(context.standbyChannelSettings()) },
        icon = R.drawable.ic_open_in_new,
    )
}

/**
 * What automatic recording costs. Android tells no app its share of the battery, so this counts how long it looked for the position.
 * [ended]: Android ended the app today.
 */
@Composable
private fun BackgroundUse(ended: Boolean) {
    val context = LocalContext.current
    val use = context.app.settings.searchUse
    val today = LocalDate.now().toEpochDay()
    SectionTitle(R.string.background_title)
    for ((label, day) in listOf(R.plurals.background_today to use.on(today), R.plurals.background_yesterday to use.on(today - 1))) {
        InfoRow(R.drawable.ic_battery_outline, pluralStringResource(label, day.searches, day.searches, day.minutes))
    }
    Text(stringResource(R.string.background_text), style = MaterialTheme.typography.bodyMedium)
    PillButton(stringResource(R.string.background_open), { context.openSettings(context.appSettings()) }, icon = R.drawable.ic_open_in_new)
    if (ended) {
        Text(stringResource(R.string.automatic_ended_text), style = MaterialTheme.typography.bodyMedium)
        PillButton(
            stringResource(R.string.automatic_battery),
            { context.openSettings(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }, icon = R.drawable.ic_open_in_new,
        )
    }
}

private fun Context.appSettings() =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
