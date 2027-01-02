// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import io.github.alexschmitz222.pathquest.core.DataStore
import io.github.alexschmitz222.pathquest.core.Districts
import io.github.alexschmitz222.pathquest.core.Gain
import io.github.alexschmitz222.pathquest.core.Intro
import io.github.alexschmitz222.pathquest.core.Introduction
import io.github.alexschmitz222.pathquest.core.MapTarget
import io.github.alexschmitz222.pathquest.core.Overview
import io.github.alexschmitz222.pathquest.core.RecordingResult
import io.github.alexschmitz222.pathquest.core.RecordingSession
import io.github.alexschmitz222.pathquest.core.RoadBook
import io.github.alexschmitz222.pathquest.core.RoadLibrary
import io.github.alexschmitz222.pathquest.core.StorageException
import io.github.alexschmitz222.pathquest.core.UpdateTiming
import io.github.alexschmitz222.pathquest.core.Versions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.io.files.Path
import org.maplibre.compose.logging.MapLogging
import org.maplibre.compose.map.DefaultMapRuntime
import org.maplibre.compose.util.ExperimentalMaplibreComposeApi
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URI
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

private const val INTERRUPTED_MILLIS = 24 * 60 * 60_000L
private const val WRITE_TEST_BYTES = 4096

/** Holds what the pages and the recording service share. */
class PathQuestApp : Application() {
    val settings by lazy { AppSettings(getSharedPreferences("settings", MODE_PRIVATE), ::saveSettings) }

    /** Takes a moment to read: first use it off the main thread. */
    val districts by lazy { Districts.parse(assets.open("districts.json").bufferedReader().use { it.readText() }) }

    val celebrations = Celebrations()

    val recording = RecordingState()

    /** Whether the app is on the screen; [AppActivity] says so. */
    var visible = false

    /** For work that goes on when the page changes. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // [store], [library] and [book] read files: never use them on the main thread.
    val store by lazy { DataStore(File(filesDir, "data")) }
    val library by lazy { RoadLibrary(File(filesDir, "roads"), File(cacheDir, "roads"), BuildConfig.ROADS_URL, RoadServerHttp) }
    val book by lazy {
        RoadBook(store, districts, library, { settings.kinds }, { settings.hardcore }) { scope.launch { changed() } }
    }
    val loader by lazy { RoadLoader(this) }
    val gpxImport by lazy { GpxImport(this) }
    val backupImport by lazy { BackupImport(this) }

    /** Grows with every change of the collected roads or the road files; a key for what pages compute. */
    var changes by mutableIntStateOf(0)
        internal set

    /** The numbers of what was collected, read anew after every change; null as long as nothing is read. */
    var overview: Overview? by mutableStateOf(null)
        private set
    private var following: Job? = null

    /** Reading [overview] failed the last time. */
    var overviewFailed by mutableStateOf(false)
        private set

    /** Stickers, rank and complete districts that [ReachedDialog] has not told yet. Lost with the process. */
    var news: Gain? by mutableStateOf(null)

    /** The page of the rank is on the screen. */
    var rankPageOpen by mutableStateOf(false)

    /** The last stored file that is damaged or newer; [DamagedDialog] says so until the user closes it. */
    var damaged: StorageException? by mutableStateOf(null)

    /** The version of a newer release. */
    var availableUpdate: String? by mutableStateOf(null)
        private set

    /** The version whose card on the map the user hid; it stays hidden until the app starts again or a newer one appears. */
    private var hiddenUpdate: String? by mutableStateOf(null)

    /** What the card on the map announces. */
    val announcedUpdate: String? get() = availableUpdate.takeIf { it != hiddenUpdate }

    /** When GitHub last answered, on the clock that runs since the device started; null: not yet. */
    private var updateAnswered: Long? = null
    private var updateLookup: Job? = null

    /** What could not be stored or opened last; [StorageDialog] says why until the user closes it. */
    var storageFailed: StorageException? by mutableStateOf(null)

    /** The introduction while it is on the screen, instead of the app; nothing goes online by itself then. */
    var intro: Intro? by mutableStateOf(null)
        private set
    private var introDecided = false

    /** The guide "How to use the app" is to be on the screen, instead of the app: once, after the first introduction. */
    var howToOpen by mutableStateOf(false)
        private set

    /** What the last recording brought was told just now; the page "Record" shows it in full once. */
    var justRecorded by mutableStateOf(false)

    /** The tile or the shortcut asked to start a recording; the page "Record" takes it. */
    var request by mutableStateOf(false)

    /** Where the map is to move once. */
    var mapTarget: MapTarget? by mutableStateOf(null)

    /** The district the map is to show once, with its card. */
    var mapDistrict: String? by mutableStateOf(null)

    /** What the recordings before the last one brought, if nobody has seen it yet. Lost with the process: only the confetti. */
    private var unseen = Gain()

    fun keptUnseen(gain: Gain) {
        unseen += gain
    }

    /** An interrupted recording is being finished; until then it cannot be resumed. */
    var finishing by mutableStateOf(false)
        private set

    /** Where the road data may be loaded from without asking again. */
    val agreedHost: String get() = settings.roadsHost ?: URI(BuildConfig.ROADS_URL).host

    /**
     * Exists on every device the app was opened on; it is never copied to another one. Without it, stored settings came from another
     * device.
     */
    private val here by lazy { File(noBackupFilesDir, "here") }

    /** Android has just brought the collection from another device, until [opened] has dealt with it. */
    private var moved = false

    /** Districts with collected roads whose road data is missing, except where the user deleted it. Reads files. */
    fun unloadedRoads(): Set<String> = book.unloaded() - settings.deletedRoads

    /** For the hint on the map: [unloadedRoads] and, so that one tap loads everything, what waiting points need. Reads files. */
    fun roadsToHint(): Set<String> = unloadedRoads().let { if (it.isEmpty()) it else it + book.needed() }

    /** Runs [block], which reads or changes stored data, off the main thread; [default] if the storage fails. */
    suspend fun <T> read(default: T, block: () -> T): T = try {
        withContext(Dispatchers.IO) { block() }
    } catch (e: StorageException) {
        report(e)
        default
    }

    fun report(e: StorageException) {
        // Neither has a path or a content.
        Log.w("PathQuest", "${e.javaClass.simpleName}: ${e.systemMessage}")
        if (e.problem != null) storageFailed = e else damaged = e
    }

    /** Says it if a setting could not be stored, such as that no tracks are to be saved. */
    private fun saveSettings() {
        scope.launch {
            read(Unit) { if (!settings.save()) throw StorageException("settings", newer = false, writeError(), failedWrite = true) }
        }
    }

    /** Android does not tell why settings could not be stored. A small file beside them meets the same error. */
    private fun writeError(): IOException {
        val file = File(filesDir, "write-test")
        return try {
            FileOutputStream(file).use {
                it.write(ByteArray(WRITE_TEST_BYTES))
                it.fd.sync()
            }
            IOException("unknown")
        } catch (e: IOException) {
            e
        } finally {
            file.delete()
        }
    }

    /** The damaged file is renamed, nothing is deleted, and the app goes on without it. */
    fun setDamagedAside() {
        val file = damaged?.file ?: return
        damaged = null
        scope.launch {
            read(Unit) { store.setAside(file) }
            changes++
            opened()
        }
    }

    /** Asks GitHub: whether there is a newer release, null if it could not be asked. */
    suspend fun checkForUpdate(): Boolean? {
        val tag = withContext(Dispatchers.IO) { UpdateCheck.latestTag() } ?: return null
        updateAnswered = SystemClock.elapsedRealtime()
        val newer = Versions.isNewer(tag, BuildConfig.VERSION_NAME)
        if (newer) availableUpdate = tag.removePrefix("v")
        return newer
    }

    /** Asks by itself: when the app is opened or the setting is turned on, never while it is off or the introduction is open. */
    fun lookForUpdate() {
        if (!settings.updateCheck || intro != null || updateLookup?.isActive == true) return
        if (UpdateTiming.due(SystemClock.elapsedRealtime(), updateAnswered)) updateLookup = scope.launch { checkForUpdate() }
    }

    fun hideUpdate() {
        hiddenUpdate = availableUpdate
    }

    /**
     * Whether the introduction is shown. Once each time the app is [openedAnew], when it comes to the front: a process that only
     * the service or a receiver started has nobody to ask. If a recording is in the way, the next time decides: with automatic
     * recording the process can live for days.
     */
    fun decideIntro() {
        // A running recording needs its page.
        if (introDecided || recording.active) return
        val current = BuildConfig.VERSION_NAME
        // The English changelog decides whether there is news; it is the complete one.
        val decided = Introduction.atStart(settings.introduced, settings.lastVersion, current) { releases(Locale.ENGLISH) }
        when {
            decided == null -> {
                settings.lastVersion = current
                // Closed before its end. An interrupted recording comes first.
                if (settings.howToPending && !store.hasOpenRecording()) showHowTo()
            }
            // News can wait until the interrupted recording is finished.
            decided is Intro.Update && store.hasOpenRecording() -> return
            else -> showIntro(decided)
        }
        introDecided = true
    }

    /** Opened from the start, not only turned or brought back to the front: what [putOffIntro] put off may come now. */
    fun openedAnew() {
        introDecided = false
    }

    /**
     * Something else comes before the pages after an update and the guide. They do not count as seen, and wait until the app is
     * [openedAnew], so that they do not cover what a recording brought.
     */
    fun putOffIntro() {
        intro = null
        howToOpen = false
    }

    fun showIntroAgain() = showIntro(Intro.Again)

    private fun showIntro(what: Intro) {
        intro = what
        keepStandby()
    }

    private fun showHowTo() {
        howToOpen = true
        keepStandby()
    }

    /** Not later in [opened]: whoever leaves the app before it comes up would be without a standby that Android has ended. */
    private fun keepStandby() {
        if (settings.autoRecord) RecordingService.refresh(this)
    }

    /** Finished or skipped. The app then comes up and calls [opened], which does what waited; the first time after the guide. */
    fun endIntro() {
        if (intro == Intro.First) settings.howToPending = true
        settings.introduced = true
        settings.lastVersion = BuildConfig.VERSION_NAME
        intro = null
        if (settings.howToPending) showHowTo()
    }

    /** Gone through or skipped. */
    fun endHowTo() {
        settings.howToPending = false
        howToOpen = false
    }

    /** The only way to change the setting: off holds at once, also for a running or interrupted recording; on from the next one. */
    fun saveTracks(on: Boolean) {
        settings.saveTracks = on
        if (on) return
        recording.onTracksOff()
        scope.launch { read(Unit) { store.dropOpenTrack() } }
    }

    /** After a change of the collection. The widget follows also while only the service runs. */
    fun changed() {
        changes++
        followOverview()
        // Without a screen nobody else tells Compose state, and [followOverview] would miss the change.
        Snapshot.sendApplyNotifications()
    }

    /** Keeps [overview] and the widget up to date, from the first page or the first change on. */
    private fun followOverview() {
        if (following != null) return
        following = scope.launch {
            snapshotFlow {
                listOf(changes, settings.kinds, settings.hardcore, settings.language, settings.game, settings.streak)
            }.collectLatest {
                val current = read(null) { book.overview() }
                overviewFailed = current == null
                if (current != null) overview = current
                overview?.let { RankWidget.write(this@PathQuestApp, it) }
            }
        }
    }

    /** The language of the system or the font size may have changed. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        overview?.let { RankWidget.write(this, it) } ?: RankWidget.redraw(this)
    }

    /** Every time the app comes to the front, and when a recording ends while it is there. */
    fun opened() {
        followOverview()
        // There may be space again for what could not be stored.
        saveSettings()
        lookForUpdate()
        // Android may have ended the standby, or a permission came back.
        if (settings.autoRecord) RecordingService.refresh(this)
        scope.launch {
            // Not during a recording: its waiting points must not be assigned before it is finished.
            if (!recording.active) {
                // A journey does not go on on another device.
                val finished = finishInterrupted(
                    savedBefore = if (moved) Long.MAX_VALUE else System.currentTimeMillis() - INTERRUPTED_MILLIS,
                )
                if (moved && !store.hasOpenRecording()) {
                    moved = false
                    markHere()
                }
                // Standby has seen it above and says that it waits for it.
                if (finished != null && settings.autoRecord) RecordingService.refresh(this@PathQuestApp)
                keptUnseen(read(Gain()) { book.open(System.currentTimeMillis(), LocalDate.now().toEpochDay()) })
            }
            // All of it at once: one confetti, one dialog.
            val brought = unseen
            unseen = Gain()
            if (brought.recordings > 0) justRecorded = true
            celebrate(brought)
            loader.automatic()
        }
    }

    /** Settings that are about the device and not about the user start anew on another one. */
    private fun arrive() {
        moved = settings.introduced && !here.exists()
        if (moved) {
            settings.askedNotifications = false
            settings.roadsHinted = false
        } else {
            markHere()
        }
    }

    private fun markHere() {
        try {
            here.createNewFile()
        } catch (e: IOException) {
            // The storage is full. The next start tries again; until then the app takes this for a new device, which does no harm.
            Log.w("PathQuest", "not marked")
        }
    }

    /**
     * Finishes the interrupted recording if it began by itself or was last saved before [savedBefore], as its own stop would
     * have; null if there was none or it failed. On the main thread.
     */
    suspend fun finishInterrupted(savedBefore: Long = Long.MAX_VALUE): RecordingResult? {
        if (finishing) return null
        finishing = true
        try {
            val open = read(null) { store.openRecording() } ?: return null
            // Asked after the reading: a recording that has just started is not an interrupted one.
            if (recording.active || (!open.automatic && open.savedMillis >= savedBefore)) return null
            CrashLog.mark("recording finished")
            val result = read(null) {
                // It takes no more points, so it needs nothing that could wake it.
                RecordingSession.resume(
                    store, book, districts, library, settings.kinds, settings.saveTracks, ZoneId.systemDefault(),
                    canWake = false,
                )?.finish(System.currentTimeMillis())
            }
            changed()
            return result
        } finally {
            finishing = false
        }
    }

    /** Confetti for what a change brought, a little also for a recording without that; [news] for the dialog. */
    fun celebrate(gain: Gain) {
        val stickers = gain.stickers.filter { settings.shows(it.family) }
        if (stickers.isNotEmpty() || gain.rank != null || gain.districts.isNotEmpty()) {
            celebrations.big()
            if (settings.game) {
                val reached = Gain(stickers = stickers, rank = gain.rank, districts = gain.districts)
                news = news?.plus(reached) ?: reached
            }
        } else if (gain.streets > 0 || gain.recordings > 0) celebrations.small()
    }

    /**
     * The launcher icon for the settings and the rank; unchanged while the rank is wanted but not read yet. [AppActivity] calls it
     * when the user leaves the app, see [LauncherIcon.apply].
     */
    fun showRankIcon() {
        val wanted = settings.game && settings.rankIcon
        val rank = overview?.rank
        if (wanted && rank == null) return
        LauncherIcon.apply(this, rank.takeIf { wanted })
    }

    @OptIn(ExperimentalMaplibreComposeApi::class)
    override fun onCreate() {
        super.onCreate()
        // First, so that a crash of anything after it is kept.
        CrashLog.install(this)
        arrive()
        scope.launch(Dispatchers.IO) { clearShared() }
        // Map tiles on the storage would tell which places were looked at. There is no switch for it, but MapLibre keeps the
        // tiles in memory when it cannot open the file, so it gets one that cannot exist.
        // Its log would name them too: a tile that fails to load is logged with its place.
        MapLogging.logger = null
        DefaultMapRuntime.configure { cacheFile = Path("/dev/null/tiles.db") }
        celebrations.roads = { read(emptyList()) { book.regions().flatMap { book.lines(it).all } } }
    }
}

val Context.app: PathQuestApp get() = applicationContext as PathQuestApp

/**
 * False while Android restores the app's data, as on a new device: the process then runs without [PathQuestApp]. What the system
 * can call at any time asks this first, because a crash would end the restoring and leave the collection empty.
 */
val Context.appRuns: Boolean get() = applicationContext is PathQuestApp
