// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.app.ActivityCompat
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * The switch of automatic recording with everything Android has to allow for it, asked one after the other, each with a
 * sentence before. A no leaves it off. If something is taken back later, it stays on and says so.
 */
@SuppressLint("InlinedApi") // The permission for notifications is asked for from Android 13 on only.
@Composable
fun AutoRecordToggle() {
    val context = LocalContext.current
    val app = context.app
    val sensor = remember { context.hasMotionSensor() }
    var need by remember { mutableStateOf(context.autoNeed()) }
    // What is being asked for now, with a sentence first.
    var asking by rememberSaveable { mutableStateOf<AutoNeed?>(null) }
    // Android refused without a question of its own: only its settings can help.
    var refused by rememberSaveable { mutableStateOf<AutoNeed?>(null) }

    fun proceed() {
        need = context.autoNeed()
        asking = need
        if (need != null) return
        app.settings.autoRecord = true
        RecordingService.refresh(context)
    }

    /** After a question: goes on if it was granted. */
    fun answered(asked: AutoNeed, permission: String?) {
        need = context.autoNeed()
        if (need != asked) {
            proceed()
        } else if (permission != null) {
            val activity = context.activity()
            // Android no longer asks after a second no.
            if (activity != null && !ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)) {
                refused = asked
            }
        }
    }

    val askLocation = rememberLocationRequest { answered(AutoNeed.LOCATION, Manifest.permission.ACCESS_FINE_LOCATION) }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        answered(AutoNeed.NOTIFICATIONS, Manifest.permission.POST_NOTIFICATIONS)
    }
    val askAlways = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        answered(AutoNeed.ALWAYS, Manifest.permission.ACCESS_BACKGROUND_LOCATION)
    }
    val notificationSettings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        answered(AutoNeed.NOTIFICATIONS, permission = null)
    }

    fun ask(what: AutoNeed) {
        when (what) {
            AutoNeed.SENSOR -> Unit
            AutoNeed.LOCATION -> askLocation()
            AutoNeed.ALWAYS -> askAlways.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            AutoNeed.NOTIFICATIONS -> {
                val permission = Manifest.permission.POST_NOTIFICATIONS
                val canAsk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    context.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED
                if (canAsk) {
                    app.settings.askedNotifications = true
                    askNotifications.launch(permission)
                } else {
                    // Blocked in the settings, the whole app or the channel.
                    notificationSettings.launchSafely(context, notificationSettingsIntent(context))
                }
            }
        }
    }

    // Also after the user changed something in the settings of Android.
    LifecycleResumeEffect(Unit) {
        need = context.autoNeed()
        onPauseOrDispose {}
    }

    val on = app.settings.autoRecord
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        SettingToggle(
            R.drawable.ic_record_circle_outline, R.string.auto_record, on,
            { wanted ->
                if (wanted) {
                    proceed()
                } else {
                    app.settings.autoRecord = false
                    RecordingService.refresh(context)
                }
            },
            short = if (sensor) R.string.auto_record_short else R.string.auto_no_sensor,
            more = R.string.auto_record_hint, enabled = sensor,
        )
        if (on && need != null && need != AutoNeed.SENSOR) {
            InfoRow(R.drawable.ic_alert_outline, stringResource(R.string.auto_blocked))
            PillButton(stringResource(R.string.auto_fix), ::proceed)
        }
    }

    asking?.let { what ->
        Sentence(what, stringResource(R.string.auto_always_open), stringResource(R.string.cancel), { asking = null }) {
            ask(what)
        }
    }
    refused?.let { what ->
        Sentence(what, stringResource(R.string.open_settings), stringResource(R.string.close), { refused = null }) {
            val intent = if (what == AutoNeed.NOTIFICATIONS) {
                notificationSettingsIntent(context)
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
            }
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

/** Why Android is about to be asked for [what], or why only its settings still help. */
@Composable
private fun Sentence(what: AutoNeed, confirm: String, dismiss: String, onClose: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = {
            Text(stringResource(if (what == AutoNeed.ALWAYS) R.string.auto_always_title else R.string.auto_record))
        },
        text = {
            val text = when (what) {
                AutoNeed.LOCATION -> R.string.auto_needs_location
                AutoNeed.NOTIFICATIONS -> R.string.auto_needs_notifications
                AutoNeed.ALWAYS -> R.string.auto_always_text
                AutoNeed.SENSOR -> R.string.auto_no_sensor
            }
            Text(stringResource(text), Modifier.verticalScroll(rememberScrollState()))
        },
        confirmButton = {
            TextButton({
                onClose()
                onConfirm()
            }) { Text(confirm) }
        },
        dismissButton = { TextButton(onClose) { Text(dismiss) } },
    )
}

private fun notificationSettingsIntent(context: Context) =
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}
