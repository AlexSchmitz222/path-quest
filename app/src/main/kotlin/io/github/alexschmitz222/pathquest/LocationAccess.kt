// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.location.LocationRequestCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

enum class LocationAccess { PRECISE, APPROXIMATE, NONE }

fun Context.locationAccess(): LocationAccess = when {
    granted(Manifest.permission.ACCESS_FINE_LOCATION) -> LocationAccess.PRECISE
    granted(Manifest.permission.ACCESS_COARSE_LOCATION) -> LocationAccess.APPROXIMATE
    else -> LocationAccess.NONE
}

private fun Context.granted(permission: String) =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

/** The debug build pretends to have one: the emulator has none. */
fun Context.hasMotionSensor(): Boolean = BuildConfig.DEBUG ||
    getSystemService(SensorManager::class.java).getDefaultSensor(Sensor.TYPE_SIGNIFICANT_MOTION) != null

/** Whether the app may tell that a recording began by itself. */
private fun Context.canTellStart(): Boolean {
    val notifications = NotificationManagerCompat.from(this)
    // Unknown before the service has run once: then only the app as a whole can be blocked.
    val channel = notifications.getNotificationChannelCompat(STARTED_CHANNEL)
    return notifications.areNotificationsEnabled() && channel?.importance != NotificationManagerCompat.IMPORTANCE_NONE
}

/** What automatic recording lacks, in the order it is asked for. */
enum class AutoNeed { SENSOR, LOCATION, NOTIFICATIONS, ALWAYS }

/** The first thing missing for automatic recording; null if nothing is. */
fun Context.autoNeed(): AutoNeed? = when {
    !hasMotionSensor() -> AutoNeed.SENSOR
    locationAccess() != LocationAccess.PRECISE -> AutoNeed.LOCATION
    !canTellStart() -> AutoNeed.NOTIFICATIONS
    !granted(Manifest.permission.ACCESS_BACKGROUND_LOCATION) -> AutoNeed.ALWAYS
    else -> null
}

/**
 * Switched on, and the first introduction is no longer asking what may happen. What is new after an update does not count: whoever
 * leaves the app there would be without automatic recording and not know it.
 */
fun Context.autoWanted(): Boolean = app.settings.autoRecord && app.settings.introduced

/** Wanted, and nothing is missing. */
fun Context.autoAllowed(): Boolean = autoWanted() && autoNeed() == null

/** Whether the satellite receiver is switched on. */
fun Context.receiverOn(): Boolean =
    getSystemService(LocationManager::class.java).isProviderEnabled(LocationManager.GPS_PROVIDER)

/** Whether the receiver also works while the screen is dark: the battery saver of some devices switches it off then. */
fun Context.locationAwake(): Boolean = when (getSystemService(PowerManager::class.java).locationPowerSaveMode) {
    PowerManager.LOCATION_MODE_GPS_DISABLED_WHEN_SCREEN_OFF,
    PowerManager.LOCATION_MODE_ALL_DISABLED_WHEN_SCREEN_OFF,
    PowerManager.LOCATION_MODE_THROTTLE_REQUESTS_WHEN_SCREEN_OFF,
    -> false
    // No limit, or none for an app with a service in the foreground.
    else -> true
}

/** Whether the screen is on; without [locationAwake] the receiver works only then. */
fun Context.screenOn(): Boolean = getSystemService(PowerManager::class.java).isInteractive

/** Asks for both permissions, as Android demands, and hands on what the user chose. */
@Composable
fun rememberLocationRequest(onResult: (LocationAccess) -> Unit): () -> Unit {
    val context = LocalContext.current
    val result by rememberUpdatedState(onResult)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        result(context.locationAccess())
    }
    return { launcher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) }
}

/** Positions of the satellite receiver every [seconds]; ends with the flow. Needs PRECISE. */
@SuppressLint("MissingPermission")
fun Context.positions(seconds: Int): Flow<Location> = callbackFlow {
    val manager = getSystemService(LocationManager::class.java)
    val listener = LocationListenerCompat { trySend(it) }
    val request = LocationRequestCompat.Builder(seconds * 1000L)
        .setQuality(LocationRequestCompat.QUALITY_HIGH_ACCURACY)
        .build()
    LocationManagerCompat.requestLocationUpdates(
        manager, LocationManager.GPS_PROVIDER, request, listener, Looper.getMainLooper(),
    )
    awaitClose { LocationManagerCompat.removeUpdates(manager, listener) }
}

/** Why it does not work, with a button that opens the app's settings of Android, or the location settings if the receiver is off. */
@Composable
fun LocationDialog(off: Boolean, onClose: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(if (off) R.string.location_off_title else R.string.location_needed_title)) },
        text = {
            Text(
                stringResource(if (off) R.string.location_off_text else R.string.location_needed_text),
                Modifier.verticalScroll(rememberScrollState()),
            )
        },
        confirmButton = {
            TextButton({
                onClose()
                val intent = if (off) {
                    Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                } else {
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                }
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }) { Text(stringResource(R.string.open_settings)) }
        },
        dismissButton = { TextButton(onClose) { Text(stringResource(R.string.close)) } },
    )
}
