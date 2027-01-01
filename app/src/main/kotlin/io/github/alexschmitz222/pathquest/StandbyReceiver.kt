// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Process
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val ACTION_VERIFY = "verify"
private const val CHECK_MILLIS = 30 * 60_000L

/** Much longer than a slow device takes to answer. */
private const val ANSWER_MILLIS = 20_000L

/**
 * Brings the standby of automatic recording back after a restart of the device and after an update of the app, and looks about every
 * half hour whether it still works. The receiver for the location stays off for that.
 */
class StandbyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!context.appRuns || !context.autoWanted()) return
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                planNext(context)
                // Android took the message away, so a problem that is still there has to be told again.
                context.app.settings.toldProblem = null
                RecordingService.standByInBackground(context)
            }
            ACTION_VERIFY -> {
                planNext(context)
                if (!context.app.recording.active) check(context.app)
            }
        }
    }

    /**
     * That there is a service says little: only an answer of the standby itself counts. The device stays awake until then, because the
     * broadcast is not finished before.
     */
    private fun check(app: PathQuestApp) {
        val before = app.recording.checked.value
        if (!RecordingService.standByInBackground(app)) return
        val pending = goAsync()
        app.scope.launch {
            // Also null is an answer: it was switched off meanwhile.
            val answered = withTimeoutOrNull(ANSWER_MILLIS) { app.recording.checked.first { it !== before }; true } == true
            // While a file cannot be read there is none, and a new process would not help.
            val unreadable = app.storageFailed != null || app.damaged != null
            if (!answered && !unreadable && !app.recording.active && !app.visible) {
                // Android refuses the app to start the service again from the background, but does it itself once the process is gone.
                Log.w("PathQuest", "standby did not answer")
                Process.killProcess(Process.myPid())
            }
            pending.finish()
        }
    }

    companion object {
        private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

        private fun command(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context, 0, Intent(context, StandbyReceiver::class.java).setAction(ACTION_VERIFY), FLAGS,
        )

        /** The next check. It need not be on time. */
        fun planNext(context: Context) = context.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + CHECK_MILLIS, command(context),
        )

        fun cancel(context: Context) = context.getSystemService(AlarmManager::class.java).cancel(command(context))
    }
}
