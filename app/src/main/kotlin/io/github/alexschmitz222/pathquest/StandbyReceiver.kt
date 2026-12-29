// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Brings the standby of automatic recording back after a restart of the device and after an update of the app. */
class StandbyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!context.appRuns) return
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            RecordingService.standByInBackground(context)
        }
    }
}
