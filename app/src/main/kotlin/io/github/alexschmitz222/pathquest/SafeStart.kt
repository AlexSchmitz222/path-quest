// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.core.net.toUri

// A device may have no browser or no file picker (or have it disabled); that must be a message, not a crash.

/** Opens [url] in the browser, or says that nothing on the device can. */
fun Context.openLink(url: String) = startOrSay(R.string.no_app_for_link, "could not open a link") {
    startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
}

/** Lets the user pick the app that gets what [intent] carries. */
fun Context.openChooser(intent: Intent) = startOrSay(R.string.no_app_for_action) { startActivity(Intent.createChooser(intent, null)) }

/** [ActivityResultLauncher.launch] for another app's screen, such as the file picker. */
fun <I> ActivityResultLauncher<I>.launchSafely(context: Context, input: I) = context.startOrSay(R.string.no_app_for_action) { launch(input) }

/** A page of the settings of Android, which not every device has. */
fun Context.openSettings(intent: Intent) = startOrSay(R.string.no_app_for_action) { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

private fun Context.startOrSay(message: Int, note: String? = null, start: () -> Unit) {
    try {
        start()
    } catch (e: ActivityNotFoundException) {
        note?.let { CrashLog.note(it, e) }
        Toast.makeText(inAppLanguage(), inAppLanguage().getString(message), Toast.LENGTH_LONG).show()
    }
}
