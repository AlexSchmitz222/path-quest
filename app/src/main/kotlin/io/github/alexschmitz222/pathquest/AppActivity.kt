// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.app.ActivityManager
import android.content.ClipData
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import io.github.alexschmitz222.pathquest.core.CrashReport
import java.util.Locale

/** The app's only screen. After a change of the language call `recreate()`. */
class AppActivity : ComponentActivity() {
    /** The page a notification asked for, until it is open. */
    private var requested by mutableStateOf<Page?>(null)

    /** The report of the last crash, shown instead of the app until the user goes on. */
    private var crash by mutableStateOf<CrashReport?>(null)

    override fun attachBaseContext(base: Context) {
        val localized = base.inAppLanguage()
        Locale.setDefault(localized.resources.configuration.locales[0])
        super.attachBaseContext(localized)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null && sendsFiles(intent) && moveToOwnTask(filesOf(intent))) return
        // Before the window is shown, or Android leaves a black strip beside the camera while the phone is held sideways.
        enableEdgeToEdge()
        if (savedInstanceState == null) receive(intent)
        // A running recording needs its page; the report waits for the next start.
        if (!app.recording.active) crash = CrashLog.files.unseen()
        setContent {
            val settings = app.settings
            // The clock and the other symbols of the system follow the theme of the app, not the one of the system.
            val dark = isDark(settings.theme)
            LaunchedEffect(dark) {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(style, style)
            }
            PathQuestTheme(settings.theme, settings.dynamicColors) {
                val report = crash
                // Instead of the app, which reads nothing then: that gets out of a crash right at the start too.
                val intro = app.intro
                // A recording and what the app was opened for come before the guide. It then waits until the app is opened anew, so
                // that it does not cover what the recording brought.
                val busy = app.recording.active || requested != null || app.request
                var howToLater by rememberSaveable { mutableStateOf(false) }
                SideEffect { if (busy && intro == null) howToLater = true }
                if (report != null) CrashScreen(report) {
                    CrashLog.files.markSeen()
                    crash = null
                    app.decideIntro()
                }
                else if (intro != null) Onboarding(intro)
                else if (app.howToOpen && !busy && !howToLater) HowTo(R.string.welcome_start, closesOnBack = true, app::endHowTo)
                // A start asked for by the tile or the shortcut may have waited for the introduction, and a change of the
                // language there made the activity forget the page.
                else MainScreen(requested ?: Page.RECORD.takeIf { app.request }) { requested = null }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receive(intent)
    }

    override fun onStart() {
        super.onStart()
        app.visible = true
        // After the report, if there is one: it reads nothing, see above.
        if (crash == null) app.decideIntro()
    }

    override fun onStop() {
        app.visible = false
        if (left()) app.showRankIcon()
        super.onStop()
    }

    /** The user went away from the app: it was not only turned, the screen is on, and no file picker or the like covers it. */
    private fun left(): Boolean = !isChangingConfigurations && getSystemService(PowerManager::class.java).isInteractive &&
        getSystemService(ActivityManager::class.java).appTasks.all { task ->
            // The task can be gone by now.
            val top = try { task.taskInfo?.topActivity } catch (e: IllegalArgumentException) { null }
            top == null || top.packageName == packageName
        }

    /** Whether another app sends files now; the list of recent apps sends the old intent again. */
    private fun sendsFiles(intent: Intent) =
        intent.component?.className == OPEN_ENTRY && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0

    /**
     * The files of [intent]. Only what a provider serves: a path could lead into the storage of this app. Nothing else that the
     * other app sends is looked at; Android itself puts shared files into the clip.
     */
    private fun filesOf(intent: Intent): List<Uri> {
        val clip = intent.clipData
        val shared = if (clip == null) emptyList() else List(clip.itemCount) { clip.getItemAt(it).uri }
        return (listOf(intent.data) + shared).filterNotNull().filter { it.scheme == ContentResolver.SCHEME_CONTENT }.distinct()
    }

    /**
     * Android opens files inside the task of the other app or in a task of their own. There this would be a second app beside
     * the one that may be open already, so it hands them over. False: this is the only one, and it stays.
     */
    private fun moveToOwnTask(files: List<Uri>): Boolean {
        val tasks = getSystemService(ActivityManager::class.java).appTasks.mapNotNull { task ->
            // The task can be gone by now.
            try { task.taskInfo?.taskId } catch (e: IllegalArgumentException) { null }
        }
        if (tasks == listOf(taskId)) return false
        val move = Intent(this, AppActivity::class.java).putExtra(EXTRA_PAGE, Page.TRACKS.name)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // The right to read them ends with this activity, so the other one gets it too.
        for (file in files) {
            val item = ClipData.Item(file)
            move.clipData?.addItem(item) ?: run { move.clipData = ClipData("", emptyArray(), item) }
        }
        app.gpxImport.offer(files)
        // First, or Android takes this one for the one that is open.
        finish()
        try {
            startActivity(move)
        } catch (e: SecurityException) {
            // The other app gave no right to read them. The import says so.
            startActivity(move.apply { clipData = null })
        }
        return true
    }

    private fun receive(intent: Intent) {
        requested = pageOf(intent)
        if (sendsFiles(intent)) app.gpxImport.offer(filesOf(intent))
        // The list of recent apps sends the old intent again: that must not start a recording.
        if (asksToRecord(intent) && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) {
            app.request = true
        }
    }

    /** Only the app itself and its shortcut get through [RECORD_ENTRY]; Android names there the entry that was really used. */
    private fun asksToRecord(intent: Intent) = intent.component?.className == RECORD_ENTRY

    // The activity is exported: other apps can open a page, and anything else they send is ignored.
    private fun pageOf(intent: Intent): Page? = when {
        sendsFiles(intent) -> Page.TRACKS
        asksToRecord(intent) || intent.action == ACTION_SHOW_RECORDING -> Page.RECORD
        else -> intent.getStringExtra(EXTRA_PAGE)?.let { name -> Page.entries.firstOrNull { it.name == name } }
    }

    companion object {
        const val EXTRA_PAGE = "page"

        /** The entry of the manifest that opens the page "Record" and starts a recording; res/xml/shortcuts.xml names it too. */
        const val RECORD_ENTRY = "io.github.alexschmitz222.pathquest.StartRecording"

        /** The entry of the manifest for GPX files of other apps. */
        const val OPEN_ENTRY = "io.github.alexschmitz222.pathquest.OpenGpx"

        /** Only opens the page. */
        const val ACTION_SHOW_RECORDING = "io.github.alexschmitz222.pathquest.action.SHOW_RECORDING"
    }
}
