// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Looper
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.location.LocationRequestCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

enum class LocationAccess { PRECISE, APPROXIMATE, NONE }

fun Context.locationAccess(): LocationAccess {
    fun granted(permission: String) = ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
    return when {
        granted(Manifest.permission.ACCESS_FINE_LOCATION) -> LocationAccess.PRECISE
        granted(Manifest.permission.ACCESS_COARSE_LOCATION) -> LocationAccess.APPROXIMATE
        else -> LocationAccess.NONE
    }
}

/** Whether the satellite receiver is switched on. */
fun Context.receiverOn(): Boolean =
    getSystemService(LocationManager::class.java).isProviderEnabled(LocationManager.GPS_PROVIDER)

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
        text = { Text(stringResource(if (off) R.string.location_off_text else R.string.location_needed_text)) },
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
