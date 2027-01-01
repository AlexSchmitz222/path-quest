// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import io.github.alexschmitz222.pathquest.core.Readiness

// What automatic recording says outside of the app: a quiet notification that can be hidden, and one message for every problem.

internal const val STANDBY_CHANNEL = "standby"
private const val PROBLEM_CHANNEL = "standby_problem"
private const val NOTIFICATION_PROBLEM = 5

private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

/**
 * What the quiet notification says. Only another one may be shown again: somebody may have wiped this one away. [hidden]: see
 * [standbyHidden]; once the user wants to see it again, it has to come.
 */
internal data class StandbyNotice(val title: String, val text: String?, val hidden: Boolean)

internal fun Context.createStandbyChannels() {
    val localized = inAppLanguage()
    getSystemService(NotificationManager::class.java).createNotificationChannels(
        listOf(
            // Android shows it a little higher anyway: a service needs a notification one can see.
            NotificationChannel(STANDBY_CHANNEL, localized.getString(R.string.standby_channel), NotificationManager.IMPORTANCE_MIN)
                .apply { setShowBadge(false) },
            NotificationChannel(PROBLEM_CHANNEL, localized.getString(R.string.problem_channel), NotificationManager.IMPORTANCE_DEFAULT)
                .apply {
                    setSound(null, null)
                    enableVibration(false)
                },
        ),
    )
}

/** The user switched the channel of the quiet notification off; everything goes on without it. */
internal fun Context.standbyHidden(): Boolean =
    NotificationManagerCompat.from(this).getNotificationChannelCompat(STANDBY_CHANNEL)?.importance == NotificationManagerCompat.IMPORTANCE_NONE

/** Where Android lets the user hide the quiet notification or show it again. */
internal fun Context.standbyChannelSettings(): Intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName).putExtra(Settings.EXTRA_CHANNEL_ID, STANDBY_CHANNEL)

/** Opens [page] of the app from a notification; [request] tells these intents apart. */
internal fun Context.openPage(page: Page, request: Int): PendingIntent {
    val intent = Intent(this, AppActivity::class.java).putExtra(AppActivity.EXTRA_PAGE, page.name)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    return PendingIntent.getActivity(this, request, intent, FLAGS)
}

internal fun Context.openSettingsFromNotification(intent: Intent, request: Int): PendingIntent =
    PendingIntent.getActivity(this, request, intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), FLAGS)

/** As the last check found it. On the main thread. */
internal fun PathQuestApp.standbyNotice(): StandbyNotice {
    val localized = inAppLanguage()
    val readiness = recording.checked.value?.readiness
    val until = recording.standby?.pausedUntil
    fun notice(title: String, text: String? = null) = StandbyNotice(title, text, standbyHidden())
    return when {
        readiness == Readiness.INTERRUPTED ->
            notice(localized.getString(R.string.record_interrupted), localized.getString(R.string.standby_interrupted))
        readiness == Readiness.HELD && until != null -> notice(localized.getString(R.string.standby_held, localized.clockTime(until)))
        // The message says why.
        settings.toldProblem != null -> notice(localized.getString(R.string.standby_paused))
        else -> notice(
            localized.getString(R.string.standby_title),
            // Always with its day: nobody renews the notification at midnight.
            recording.log.lastStart?.let { localized.getString(R.string.standby_last, localized.dayAndTime(it)) },
        )
    }
}

/**
 * Hands on what a check of automatic recording found: to the pages, to the log and, if nothing can begin, once to the user. Null: it is
 * switched off. [due]: somebody may be leaving right now, or no service is left that could notice it. On the main thread.
 */
internal fun PathQuestApp.standbyChecked(readiness: Readiness?, due: Boolean) {
    val now = System.currentTimeMillis()
    val told = settings.toldProblem
    // The process that noticed it may be gone, and its log with it.
    val log = if (told == Readiness.ENDED) recording.log.checked(now, told) else recording.log
    recording.log = log.checked(now, readiness)
    recording.checked.value = readiness?.let { Checked(it, now) }

    val text = readiness?.let(::problemText)
    val notifications = getSystemService(NotificationManager::class.java)
    if (told != null && (text == null || told != readiness)) {
        settings.toldProblem = null
        notifications.cancel(NOTIFICATION_PROBLEM)
    }
    // Whoever has the app open sees it there.
    if (text == null || told == readiness || visible || !worthTelling(readiness, due)) return
    settings.toldProblem = readiness
    createStandbyChannels()
    notifications.notify(NOTIFICATION_PROBLEM, problemNotification(readiness, text))
}

/** Who switches the location off for the night hears nothing of it as long as nobody leaves. */
private fun Context.worthTelling(problem: Readiness, due: Boolean): Boolean = when (problem) {
    Readiness.LOCATION_OFF -> due
    // With the screen on a search works.
    Readiness.LOCATION_ASLEEP -> due && !getSystemService(PowerManager::class.java).isInteractive
    else -> true
}

@StringRes
private fun problemText(readiness: Readiness): Int? = when (readiness) {
    Readiness.ENDED -> R.string.problem_ended
    Readiness.NOT_ALLOWED -> R.string.problem_permission
    Readiness.NO_SENSOR -> R.string.problem_sensor
    Readiness.LOCATION_OFF -> R.string.problem_location_off
    Readiness.LOCATION_ASLEEP -> R.string.problem_saver
    Readiness.INTERRUPTED, Readiness.HELD, Readiness.READY -> null
}

private fun PathQuestApp.problemNotification(problem: Readiness, @StringRes text: Int) = inAppLanguage().let { localized ->
    val message = localized.getString(text)
    val page = openPage(Page.AUTOMATIC, 5)
    // Without a service the location alone brings nothing back: the app has to be opened.
    val settings = locationSettings(problem).takeIf { recording.runningSince != null }
    NotificationCompat.Builder(localized, PROBLEM_CHANNEL)
        .setSmallIcon(R.drawable.ic_map_marker_path)
        // No title: Android puts the name of the app above it.
        .setContentText(message)
        .setStyle(NotificationCompat.BigTextStyle().bigText(message))
        .setContentIntent(page)
        .addAction(R.drawable.ic_cog, localized.getString(R.string.auto_fix), settings?.let { openSettingsFromNotification(it, 6) } ?: page)
        .setOnlyAlertOnce(true)
        .build()
}

/** Where Android lets the user end [problem] if the location is missing; null for everything else. */
internal fun locationSettings(problem: Readiness): Intent? = when (problem) {
    Readiness.LOCATION_OFF -> Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
    Readiness.LOCATION_ASLEEP -> Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
    else -> null
}
