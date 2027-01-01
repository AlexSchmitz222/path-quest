// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.TriggerEvent
import android.hardware.TriggerEventListener
import android.location.Location
import android.location.LocationManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.location.LocationRequestCompat
import io.github.alexschmitz222.pathquest.core.Accuracy
import io.github.alexschmitz222.pathquest.core.AutoStart
import io.github.alexschmitz222.pathquest.core.Batching
import io.github.alexschmitz222.pathquest.core.LeavingSign
import io.github.alexschmitz222.pathquest.core.Movement
import io.github.alexschmitz222.pathquest.core.Pace
import io.github.alexschmitz222.pathquest.core.Readiness
import io.github.alexschmitz222.pathquest.core.RecordingPhase
import io.github.alexschmitz222.pathquest.core.RecordingResult
import io.github.alexschmitz222.pathquest.core.RecordingSession
import io.github.alexschmitz222.pathquest.core.SearchEnd
import io.github.alexschmitz222.pathquest.core.StandbyFacts
import io.github.alexschmitz222.pathquest.core.StandbyPhase
import io.github.alexschmitz222.pathquest.core.StorageException
import io.github.alexschmitz222.pathquest.core.TrackPoint
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import kotlin.math.abs
import kotlinx.coroutines.launch

// The ids of the channels are stored by Android with the choices of the user: never change them.
private const val CHANNEL = "recording"

/** Automatic recording needs it: nothing starts without telling. */
internal const val STARTED_CHANNEL = "recording_started"

private const val NOTIFICATION_RECORDING = 1
private const val NOTIFICATION_FINISHED = 2
private const val NOTIFICATION_STANDBY = 3
private const val NOTIFICATION_STARTED = 4

private const val ACTION_START = "start"
private const val ACTION_STOP = "stop"
private const val ACTION_CHECK = "check"

/** Follow the switch of automatic recording; Android sends no action when it starts the service again. */
private const val ACTION_STANDBY = "standby"
private const val ACTION_OFF = "off"
private const val ACTION_DISCARD = "discard"

/** The motion sensor and a car of the debug build: the emulator has none. */
private const val ACTION_MOVED = "moved"
private const val ACTION_AUDIO = "audio"
private const val EXTRA_RESUME = "resume"
private const val EXTRA_NOTIFICATION = "notification"

private const val RESTING_SECONDS = 60
private const val SEARCH_SECONDS = 1
private const val BATCH_MILLIS = 30_000L
private const val RECEPTION_MILLIS = 30_000L

/** So long the receiver may take to hand over its last batch. */
private const val FLUSH_MILLIS = 2_000L

/** Longer than any search. If one does not end, the device may sleep all the same. */
private const val AWAKE_MILLIS = 200_000L

/** So far the clock of the service may drift from the one of the system while it waits. */
private const val CLOCK_DRIFT_MILLIS = 60_000L

/**
 * Connects the satellite receiver, the motion sensor, an alarm and the notification with a [RecordingSession]; all rules are
 * there and in its recorder. It never loads road data and never celebrates: that is for the open app.
 *
 * With automatic recording it stays in standby between recordings: the receiver is off until the motion sensor or one of the
 * [LeavingSigns] wakes it, then [AutoStart] looks whether somebody travels.
 */
class RecordingService : Service() {
    private enum class End { ASKED, NOTIFICATION, UNMOVED, DISCARDED }

    private val main = Handler(Looper.getMainLooper())

    /** The thread of the session; also the positions arrive on it. */
    private val worker = Executors.newSingleThreadExecutor()

    // From here to [motion] only [worker] reads and writes; a start of a recording sets what its first notification shows.
    private var session: RecordingSession? = null
    private var movement = Movement.CAR
    /** With the accuracy as it was when the recording started. */
    private var pace = Pace(Accuracy.DEFAULT)

    /** The seconds between two positions the receiver was last asked for; null while it is off. */
    private var asked: Int? = null
    private var auto = AutoStart(::searched, ::inVain)

    /** One clock that never jumps: [startMillis] plus the time since [startElapsed]. */
    private var startMillis = 0L
    private var startElapsed = 0L

    /** When the search or the recording began: an older position says nothing about it. */
    private var beganElapsed = 0L

    /** What the running time in the notification counts from. */
    private var since = 0L
    private var phase = RecordingPhase.RUNNING
    private var listening = false
    private var receiverOff = false
    private var batching = Batching()

    /** The receiver was asked for batches. */
    private var batched = false

    /** Why the recording ends, while the last batch is on its way. */
    private var ending: End? = null

    /** The device is on a charger. */
    @Volatile private var charging = false

    /** The motion sensor could be switched on for standby. */
    @Volatile private var sensorWorks = true

    // These two only the main thread reads and writes.
    /** What the notification of standby says. */
    private var shown: StandbyNotice? = null

    /** Standby is what the service does now. */
    private var standing = false

    /** Under which the notification of the service is shown. */
    @Volatile private var foregroundId = NOTIFICATION_STANDBY
    private val runsInForeground get() = foregroundServiceType != ServiceInfo.FOREGROUND_SERVICE_TYPE_NONE

    private val locations by lazy { getSystemService(LocationManager::class.java) }
    private val sensors by lazy { getSystemService(SensorManager::class.java) }
    private val alarms by lazy { getSystemService(AlarmManager::class.java) }
    private val notifications by lazy { getSystemService(NotificationManager::class.java) }
    private val motionSensor: Sensor? by lazy { sensors.getDefaultSensor(Sensor.TYPE_SIGNIFICANT_MOTION) }

    private val signs by lazy { LeavingSigns(this, main, ::wifi, ::leaving) }

    /** Held from the motion sensor or a sign to the end of a search: an alarm comes up to minutes late, and the receiver would run until then. */
    private val awake by lazy {
        getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PathQuest:search")
            .apply { setReferenceCounted(false) }
    }

    private val listener = object : LocationListenerCompat {
        override fun onLocationChanged(location: Location) = take(location)
        override fun onProviderEnabled(provider: String) = receiver(off = false)
        override fun onProviderDisabled(provider: String) = receiver(off = true)
        override fun onFlushComplete(requestCode: Int) = finish()
    }

    private val motion = object : TriggerEventListener() {
        override fun onTrigger(event: TriggerEvent?) {
            // It reports once only.
            if (standing) armSensor()
            wake(::moved)
        }
    }

    private val power = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            charging = intent.action == Intent.ACTION_POWER_CONNECTED
            onWorker {
                auto.charging = charging
                if (session != null) update() else tellStandby()
            }
            if (charging && standing) leaving(LeavingSign.CHARGER)
        }
    }

    /** The location or the battery saver was switched on or off: what the app says about it must be true at once. */
    private val surroundings = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (standing) onWorker { if (session == null) standbyNow() }
        }
    }

    private val receptionLost = Runnable { app.recording.reception = false }
    private val searchOver = Runnable { onWorker(::check) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannels()
        anchor()
        // Android keeps the last state of the battery for whoever asks.
        val battery = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        charging = (battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        auto.charging = charging
        val changes = IntentFilter(Intent.ACTION_POWER_CONNECTED).apply { addAction(Intent.ACTION_POWER_DISCONNECTED) }
        ContextCompat.registerReceiver(this, power, changes, ContextCompat.RECEIVER_NOT_EXPORTED)
        // Not MODE_CHANGED_ACTION: it may come before the receiver is switched, and the old state would be told.
        val switches = IntentFilter(LocationManager.PROVIDERS_CHANGED_ACTION).apply { addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED) }
        ContextCompat.registerReceiver(this, surroundings, switches, ContextCompat.RECEIVER_NOT_EXPORTED)
        app.recording.onWatched = { onWorker { if (session != null && listening) listen() } }
        app.recording.onTracksOff = { onWorker { guarded { session?.dropTrack(now()) } } }
        app.recording.onKindRemoved = { kind -> onWorker { guarded { session?.dropKind(kind, now()) } } }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val active = app.recording.active
        when (val action = intent?.action) {
            ACTION_START -> if (!active) begin(intent.getBooleanExtra(EXTRA_RESUME, false))
            ACTION_STOP, ACTION_DISCARD -> if (active) {
                val why = when {
                    action == ACTION_DISCARD -> End.DISCARDED
                    intent.getBooleanExtra(EXTRA_NOTIFICATION, false) -> End.NOTIFICATION
                    else -> End.ASKED
                }
                onWorker {
                    // The journey goes on, and it must not begin the next recording.
                    auto.hold(now())
                    end(why)
                }
            } else {
                stand()
            }
            ACTION_CHECK -> {
                if (!active) stand()
                onWorker(::check)
            }
            ACTION_OFF -> {
                app.settings.autoRecord = false
                stand()
            }
            ACTION_MOVED -> if (BuildConfig.DEBUG) {
                if (!active) stand()
                wake(::moved)
            }
            ACTION_AUDIO -> if (BuildConfig.DEBUG && !active) {
                stand()
                leaving(LeavingSign.AUDIO)
            }
            // [ACTION_STANDBY], or Android starts the service again after it ended the process.
            else -> stand()
        }
        // Standby has to come back by itself; without it Android allows no start in the background anyway.
        return if (app.settings.autoRecord) START_STICKY else START_NOT_STICKY
    }

    override fun onDestroy() {
        unregisterReceiver(power)
        unregisterReceiver(surroundings)
        signs.stop()
        app.recording.onWatched = {}
        app.recording.onTracksOff = {}
        app.recording.onKindRemoved = {}
        onWorker {
            val open = session
            release()
            awake.release()
            auto.stop(now())
            if (open != null) guarded { open.save(now()) }
        }
        worker.shutdown()
        main.removeCallbacks(receptionLost)
        standing = false
        app.recording.standby = null
        app.recording.runningSince = null
        app.recording.active = false
        super.onDestroy()
    }

    /** Without a recording: standby if automatic recording is on and allowed, else no service. */
    private fun stand() {
        if (app.recording.active) {
            // Switched off: what began by itself ends with it, one by hand goes on.
            if (!app.settings.autoRecord && app.recording.automatic) onWorker { end(End.ASKED) }
            return
        }
        standByOrStop()
    }

    /** What keeps standby from running is told. */
    private fun standByOrStop() {
        val wanted = autoWanted()
        if (wanted) StandbyReceiver.planNext(this) else StandbyReceiver.cancel(this)
        val problem = when {
            !wanted -> null
            !autoAllowed() -> StandbyFacts(allowed = false)
            standBy() -> return
            // Without a service before, it cannot begin in the background while the location is off.
            else -> receiverOn().let { StandbyFacts(ended = it, locationOn = it) }
        }
        standing = false
        signs.stop()
        app.recording.standby = null
        app.recording.runningSince = null
        app.standbyChecked(problem?.readiness, due = true)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /** False if Android refuses the notification a service needs. */
    private fun standBy(): Boolean {
        // Not anew while it stands: a notification that somebody wiped away stays away.
        if (!standing || !runsInForeground) {
            val notice = app.standbyNotice()
            if (!foreground(NOTIFICATION_STANDBY, standbyNotification(notice))) return false
            shown = notice
        }
        standing = true
        if (app.recording.runningSince == null) app.recording.runningSince = System.currentTimeMillis()
        notifications.cancel(NOTIFICATION_STARTED)
        armSensor()
        signs.start()
        onWorker {
            if (session == null) {
                standbyNow()
                // The break after a stop ends with it.
                setAlarm()
            }
        }
        finishAutomatic()
        return true
    }

    /** Also anew after hours: a sensor may fall silent. */
    private fun armSensor() {
        // Off first: Android says no as well if it is on already, and only a real no may be told.
        motionSensor?.let { sensors.cancelTriggerSensor(motion, it) }
        // The debug build pretends to have one.
        sensorWorks = awaitMotion() || (BuildConfig.DEBUG && motionSensor == null)
    }

    /**
     * Looks what standby can do now, tells the app and changes the notification; null if the storage fails. [due]: somebody may be
     * leaving. On [worker].
     */
    private fun standbyNow(due: Boolean = false): Readiness? {
        // The alarm at the end of the break after a stop may be late.
        if (auto.phase == StandbyPhase.HELD) auto.check(now())
        val interrupted = guarded { app.store.openRecording()?.automatic == false } ?: return null
        val now = StandbyFacts(
            sensorWorks = sensorWorks, interrupted = interrupted, locationOn = receiverOn(), locationAwake = locationAwake(),
            held = auto.phase == StandbyPhase.HELD,
        ).readiness
        tellStandby()
        main.post {
            if (!standing) return@post
            app.standbyChecked(now, due)
            val notice = app.standbyNotice()
            if (notice == shown) return@post
            shown = notice
            notifications.notify(foregroundId, standbyNotification(notice))
        }
        return now
    }

    /** Tells the page what standby does. On [worker], after everything that can change it. */
    private fun tellStandby() {
        val state = StandbyState(auto.phase, sensorWorks, auto.pausedUntil(now()), auto.lastMoved)
        main.post { app.recording.standby = state.takeIf { standing } }
    }

    private fun newAutoStart() = AutoStart(::searched, ::inVain).also {
        it.charging = charging
        it.wifi(signs.connected, now())
    }

    /** The receiver ran that long for a search. */
    private fun searched(millis: Long) {
        val today = LocalDate.now().toEpochDay()
        main.post { app.settings.searchUse = app.settings.searchUse.plus(today, millis) }
    }

    private fun inVain(end: SearchEnd) {
        main.post { app.recording.log = app.recording.log.searched(System.currentTimeMillis(), end) }
    }

    /** An automatic recording that was interrupted ends without a question. */
    private fun finishAutomatic() {
        val app = app
        app.scope.launch {
            // Nothing is saved before the earliest time: this finishes automatic ones only.
            val result = app.finishInterrupted(savedBefore = Long.MIN_VALUE)
            if (result == RecordingResult.PENDING && !app.visible) finished(R.string.recording_done)
        }
    }

    /** False if Android does not let the service run. */
    private fun foreground(id: Int, notification: Notification): Boolean = try {
        ServiceCompat.startForeground(this, id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        foregroundId = id
        true
    } catch (e: SecurityException) {
        Log.w("PathQuest", e.javaClass.simpleName)
        // In the background Android refuses it also while the location is switched off. A service that runs may go on as it is.
        runsInForeground.also { if (it) notifications.notify(foregroundId, notification) }
    } catch (e: IllegalStateException) {
        // ForegroundServiceStartNotAllowedException, which exists from Android 12 on.
        Log.w("PathQuest", e.javaClass.simpleName)
        false
    }

    /** By hand. */
    private fun begin(resume: Boolean) {
        movement = app.settings.movement
        if (!prepare(System.currentTimeMillis())) {
            app.recording.problem = RecordingProblem.NOT_ALLOWED
            standByOrStop()
            return
        }
        activate(movement, automatic = false)
        onWorker { open(resume, found = null) }
    }

    /** By itself, with the points [AutoStart] found. */
    private fun beginAutomatic(found: List<TrackPoint>) {
        if (app.recording.active) return
        // Without the notification nothing is recorded; standby ends then too.
        if (!autoAllowed() || !prepare(found.first().millis!!)) {
            onWorker(::listen)
            standByOrStop()
            return
        }
        activate(null, automatic = true)
        onWorker { open(resume = false, found) }
    }

    /** The foreground notification of a new recording; false if Android refuses it. */
    private fun prepare(from: Long): Boolean {
        since = from
        // The instance may have recorded before.
        phase = RecordingPhase.RUNNING
        receiverOff = false
        batching = Batching()
        if (!foreground(NOTIFICATION_RECORDING, notification())) return false
        standing = false
        signs.stop()
        app.recording.standby = null
        return true
    }

    private fun activate(chosen: Movement?, automatic: Boolean) {
        CrashLog.mark("recording started")
        notifications.cancel(NOTIFICATION_FINISHED)
        notifications.cancel(NOTIFICATION_STARTED)
        app.recording.apply {
            active = true
            this.automatic = automatic
            movement = chosen
            phase = RecordingPhase.RUNNING
            meters = 0.0
            seconds = 0
            secondsAt = null
            speed = null
            reception = false
            problem = null
            result = null
        }
    }

    /** Sets the clock anew, not before [atLeast]. */
    private fun anchor(atLeast: Long = 0) {
        startElapsed = SystemClock.elapsedRealtime()
        startMillis = maxOf(System.currentTimeMillis(), atLeast)
    }

    private fun now(): Long = startMillis + SystemClock.elapsedRealtime() - startElapsed

    private fun open(resume: Boolean, found: List<TrackPoint>?) {
        val app = app
        // Ends a search. An automatic recording keeps its clock: the points found are on it.
        release()
        // A change in the settings holds from the next recording on.
        pace = Pace(app.settings.accuracy)
        var failed = true
        val opened = guarded {
            val zone = ZoneId.systemDefault()
            val canWake = motionSensor != null
            val nowMillis = System.currentTimeMillis()
            val today = LocalDate.now(zone).toEpochDay()
            // Also for an automatic one: a movement may have begun the next search since its points were found.
            auto.stop(now())
            if (found == null) {
                auto = newAutoStart()
                anchor()
                beganElapsed = startElapsed
            }
            when {
                resume -> {
                    // A clock that was set back must not put the new points before the stored ones.
                    app.store.openRecording()?.let { open ->
                        anchor(maxOf(open.countedUntil, open.points.lastOrNull()?.millis ?: 0) + 1000)
                        beganElapsed = startElapsed
                    }
                    RecordingSession.resume(
                        app.store, app.book, app.districts, app.library, app.settings.kinds, app.settings.saveTracks,
                        zone, canWake,
                    )
                }
                found == null -> RecordingSession.start(
                    app.store, app.book, app.districts, app.library, app.settings.kinds, movement,
                    app.settings.saveTracks, zone, canWake, nowMillis, today,
                )
                // One interrupted by hand waits to be resumed: it is never replaced.
                app.store.openRecording() != null -> null
                else -> {
                    keepPrevious()
                    RecordingSession.start(
                        app.store, app.book, app.districts, app.library, app.settings.kinds, movement = null,
                        app.settings.saveTracks, zone, canWake, nowMillis, today, found,
                    )
                }
            }?.also {
                it.moved(now())
                it.save(now())
            }.also { failed = false }
        }
        if (opened == null) {
            // Without a failure there was nothing to resume or nothing may start.
            main.post {
                if (failed && found == null) app.recording.problem = RecordingProblem.FAILED
                close()
            }
            return
        }
        session = opened
        movement = opened.recorder.movement
        phase = opened.recorder.phase
        since = System.currentTimeMillis() - opened.recorder.seconds * 1000
        try {
            listen()
        } catch (e: SecurityException) {
            fail(e, byHand = found == null)
            return
        } catch (e: IllegalArgumentException) {
            // No satellite receiver at all.
            fail(e, byHand = found == null)
            return
        }
        show()
        publish()
        // Also one that goes on after a crash is told only once, so never here.
        if (found == null) return
        val sign = auto.startedBy
        main.post {
            app.recording.log = app.recording.log.started(System.currentTimeMillis(), sign)
            if (app.recording.active) notifications.notify(NOTIFICATION_STARTED, startedNotification())
        }
    }

    /** The recording before can no longer be discarded; the open app celebrates later what it brought, never the service. */
    private fun keepPrevious() {
        if (app.store.pending() == null) return
        val gain = app.book.keep()
        main.post { app.keptUnseen(gain) }
    }

    private fun fail(e: Exception, byHand: Boolean) {
        Log.w("PathQuest", e.javaClass.simpleName)
        release()
        main.post {
            // Nobody waits for one that began by itself, and the page would say it much later.
            if (byHand) app.recording.problem = RecordingProblem.FAILED
            close()
        }
    }

    /**
     * Runs [block], which reads or writes stored data; null if that failed. The process goes on: what the session holds
     * goes into its next save.
     */
    private fun <T> guarded(block: () -> T): T? = try {
        block()
    } catch (e: StorageException) {
        main.post { app.report(e) }
        null
    }

    /** Keeps the device awake while [tell] decides whether to search, and as long as it then searches. On the main thread. */
    private fun wake(tell: () -> Unit) {
        if (standing) awake.acquire(AWAKE_MILLIS)
        onWorker {
            tell()
            if (session != null || auto.phase != StandbyPhase.PROBING) awake.release()
        }
    }

    private fun wifi(connected: Boolean) = onWorker { if (session == null) follow { auto.wifi(connected, now()) } }

    private fun leaving(sign: LeavingSign) = wake { if (session == null) notice { auto.sign(sign, now()) } }

    /** The motion sensor. */
    private fun moved() {
        val open = session
        if (open != null) {
            open.moved(now())
            update()
            return
        }
        notice { auto.moved(now()) }
    }

    /** In standby something says that somebody may leave; [tell] hands it on to [auto]. */
    private fun notice(tell: () -> Unit) {
        if (!autoAllowed()) {
            main.post { stand() }
            return
        }
        if (auto.phase == StandbyPhase.WAITING && abs(System.currentTimeMillis() - now()) > CLOCK_DRIFT_MILLIS) {
            // Standby may run for days, and the clock of the system may have been wrong when it began.
            anchor()
            auto = newAutoStart()
        }
        val ready = standbyNow(due = true)
        // Nothing can begin then, so looking would only cost battery.
        if (ready == null || ready == Readiness.INTERRUPTED || ready == Readiness.LOCATION_OFF) return
        if (ready == Readiness.LOCATION_ASLEEP && !screenOn()) return
        follow(tell)
    }

    /** In standby: [change] may begin or end a search, and the receiver, the alarm and the page follow. */
    private fun follow(change: () -> Unit) {
        val before = auto.phase
        val since = auto.since
        change()
        tellStandby()
        // A sign can begin the next search at the moment when one ends.
        if (auto.phase == before && auto.since == since) {
            setAlarm()
            return
        }
        if (auto.phase == StandbyPhase.PROBING) beganElapsed = SystemClock.elapsedRealtime()
        try {
            listen()
        } catch (e: SecurityException) {
            Log.w("PathQuest", e.javaClass.simpleName)
        } catch (e: IllegalArgumentException) {
            Log.w("PathQuest", e.javaClass.simpleName)
        }
    }

    private fun take(location: Location) {
        val elapsed = location.elapsedRealtimeNanos / 1_000_000
        if (elapsed < beganElapsed) return
        val millis = startMillis + elapsed - startElapsed
        val accuracy = location.accuracy.takeIf { location.hasAccuracy() }
        val point = TrackPoint(location.latitude, location.longitude, millis, accuracy)
        val session = session
        if (session == null) {
            val certain = location.hasSpeed() &&
                (!location.hasSpeedAccuracy() || location.speedAccuracyMetersPerSecond <= AutoStart.SPEED_ACCURACY)
            search(point, location.speed.takeIf { certain })
            return
        }
        batching.heard(millis, now())
        guarded { session.add(point) { CrashLog.mark("recording block") } }
        main.post {
            if (!app.recording.active) return@post
            app.recording.reception = true
            if (app.recording.secondsAt == null) app.recording.secondsAt = SystemClock.elapsedRealtime()
            main.removeCallbacks(receptionLost)
            main.postDelayed(receptionLost, RECEPTION_MILLIS)
        }
        update()
    }

    private fun search(point: TrackPoint, speed: Float?) {
        if (auto.phase != StandbyPhase.PROBING) return
        val found = auto.add(point, speed)
        if (found != null) {
            // The receiver stays on and the device awake until [open] takes over.
            main.post { beginAutomatic(found) }
        } else if (auto.phase != StandbyPhase.PROBING) {
            tellStandby()
            listen()
        }
    }

    private fun receiver(off: Boolean) {
        if (session == null || receiverOff == off) return
        receiverOff = off
        if (off) main.post { app.recording.reception = false }
        show()
    }

    /** When the time has come that [setAlarm] waits for. */
    private fun check() {
        val session = session
        if (session == null) {
            val held = auto.phase == StandbyPhase.HELD
            follow { auto.check(now()) }
            if (held) standbyNow()
            return
        }
        guarded { session.check(now()) }
        batching.check(now())
        update()
        if (batched && !batching.allowed) listen() else setAlarm()
    }

    /** Follows the phase after everything that can change it. */
    private fun update() {
        val recorder = session?.recorder ?: return
        if (recorder.phase == RecordingPhase.ENDED) {
            end(End.UNMOVED)
            return
        }
        // An automatic recording may find another means of travel with every point.
        val changed = recorder.phase != phase || recorder.movement != movement
        if (recorder.phase != phase) {
            // Nothing else could end the pause.
            if (recorder.phase == RecordingPhase.PAUSED && !awaitMotion()) recorder.cannotWake()
            phase = recorder.phase
            if (phase != RecordingPhase.PAUSED) motionSensor?.let { sensors.cancelTriggerSensor(motion, it) }
        }
        movement = recorder.movement
        pace.heard(recorder.speed, now())
        if (changed) {
            listen()
            show()
        } else if (phase == RecordingPhase.RUNNING && asked != pace.seconds(movement, charging)) {
            listen(again = true)
        }
        publish()
    }

    private fun awaitMotion(): Boolean = motionSensor?.let { sensors.requestTriggerSensor(motion, it) } ?: false

    /**
     * Asks for positions as often as the phase needs them, not at all in a pause or while standby waits. [again]: only the time
     * between them changes; the new request then replaces the old one without a gap.
     */
    @SuppressLint("MissingPermission") // [start] and [autoAllowed] check it, and Android ends the process if it is taken away.
    private fun listen(again: Boolean = false) {
        if (!again) LocationManagerCompat.removeUpdates(locations, listener)
        // Android tells about a change only while somebody listens.
        receiverOff = !receiverOn()
        val seconds = if (session == null) {
            // As often as possible, so that a search ends soon.
            SEARCH_SECONDS.takeIf { auto.phase == StandbyPhase.PROBING }
        } else {
            when (phase) {
                RecordingPhase.RUNNING -> pace.seconds(movement, charging)
                RecordingPhase.RESTING -> RESTING_SECONDS
                RecordingPhase.PAUSED, RecordingPhase.ENDED -> null
            }
        }
        listening = seconds != null
        asked = seconds
        // Android 12 is the first that can; once a minute is too seldom for it.
        batched = session != null && phase == RecordingPhase.RUNNING && batching.allowed && !app.recording.watched &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        batching.requested(batched, now())
        if (session == null && seconds != null) awake.acquire(AWAKE_MILLIS) else awake.release()
        setAlarm()
        if (seconds == null) return
        val request = LocationRequestCompat.Builder(seconds * 1000L)
            .setQuality(LocationRequestCompat.QUALITY_HIGH_ACCURACY)
            // With a delay the device may collect the positions and sleep in between.
            .setMaxUpdateDelayMillis(if (batched) BATCH_MILLIS else 0)
            .build()
        LocationManagerCompat.requestLocationUpdates(
            locations, LocationManager.GPS_PROVIDER, request, { onWorker(it::run) }, listener,
        )
    }

    /** Wakes the device for the next check. It need not be on time, except in a search, which keeps the device awake itself. */
    private fun setAlarm() {
        main.removeCallbacks(searchOver)
        val recorder = session?.recorder
        val next = if (recorder != null) minOf(recorder.nextCheck(), batching.nextCheck()) else auto.nextCheck()
        if (next == Long.MAX_VALUE) {
            alarms.cancel(command(ACTION_CHECK))
            return
        }
        if (recorder == null && auto.phase == StandbyPhase.PROBING) main.postDelayed(searchOver, next - now())
        alarms.setAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME_WAKEUP, startElapsed + next - startMillis, command(ACTION_CHECK),
        )
    }

    private fun publish() {
        val recorder = session?.recorder ?: return
        val phase = recorder.phase
        val movement = recorder.movement
        // Also one that is resumed by hand may have begun by itself.
        val automatic = recorder.automatic
        val meters = recorder.meters
        val seconds = recorder.seconds
        val speed = recorder.speed
        main.post {
            val state = app.recording
            if (!state.active) return@post
            state.automatic = automatic
            state.phase = phase
            state.movement = movement
            state.meters = meters
            if (state.seconds != seconds) {
                state.seconds = seconds
                if (state.secondsAt != null) state.secondsAt = SystemClock.elapsedRealtime()
            }
            state.speed = speed
        }
    }

    private fun end(why: End) {
        if (session == null || ending != null) return
        ending = why
        if (batched && why != End.UNMOVED && why != End.DISCARDED && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                // The last positions are still in the receiver; [finish] comes after them, or without them if it does not answer.
                locations.requestFlush(LocationManager.GPS_PROVIDER, listener, 0)
                main.postDelayed({ onWorker(::finish) }, FLUSH_MILLIS)
                return
            } catch (e: IllegalArgumentException) {
                Log.w("PathQuest", e.javaClass.simpleName)
            }
        }
        finish()
    }

    private fun finish() {
        val open = session ?: return
        val why = ending ?: return
        val automatic = open.recorder.automatic
        CrashLog.mark("recording finished")
        release()
        if (why == End.UNMOVED) auto.rested(open.recorder.restingPlace)
        // Not only in [standBy]: the device may fall asleep before that, and then only the sensor wakes it.
        if (autoAllowed()) awaitMotion()
        val discarded = why == End.DISCARDED
        val result = guarded {
            if (discarded) {
                open.discard()
                null
            } else {
                open.finish(now())
            }
        }
        main.post {
            // The page would tell about one that began and ended by itself much later, when nobody asks any more.
            if (!automatic || why == End.ASKED) app.recording.result = result
            // Without a result the open recording stays as far as it was saved, to be resumed; [problem] is about starting.
            if (result != null || discarded) app.changed()
            val pending = result == RecordingResult.PENDING
            when {
                discarded -> Unit
                // One that began by itself says nothing if nothing came of it.
                automatic -> if (pending && !app.visible) finished(R.string.recording_done)
                why == End.UNMOVED -> finished(R.string.recording_ended)
                why == End.NOTIFICATION && pending && !app.visible -> finished(R.string.recording_done)
            }
            close()
        }
    }

    /** Stops everything that would call the session; it is gone afterwards. */
    @SuppressLint("MissingPermission") // Without it Android has ended the process.
    private fun release() {
        session = null
        ending = null
        listening = false
        batched = false
        LocationManagerCompat.removeUpdates(locations, listener)
        motionSensor?.let { sensors.cancelTriggerSensor(motion, it) }
        main.removeCallbacks(searchOver)
        alarms.cancel(command(ACTION_CHECK))
    }

    /** On the main thread. */
    private fun close() {
        app.recording.apply {
            active = false
            automatic = false
            speed = null
            reception = false
        }
        main.removeCallbacks(receptionLost)
        notifications.cancel(NOTIFICATION_STARTED)
        // A movement may have begun the next search meanwhile.
        onWorker { if (!listening) awake.release() }
        standByOrStop()
    }

    private fun onWorker(task: () -> Unit) {
        try {
            worker.execute(task)
        } catch (e: RejectedExecutionException) {
            // A last position or sensor event of a service that is gone.
        }
    }

    private fun createChannels() {
        createStandbyChannels()
        val localized = inAppLanguage()
        fun channel(id: String, name: Int, importance: Int) =
            NotificationChannel(id, localized.getString(name), importance)
        notifications.createNotificationChannels(
            listOf(
                channel(CHANNEL, R.string.recording_channel, NotificationManager.IMPORTANCE_LOW),
                channel(STARTED_CHANNEL, R.string.auto_started_channel, NotificationManager.IMPORTANCE_DEFAULT).apply {
                    setSound(null, null)
                    enableVibration(false)
                },
            ),
        )
    }

    private fun standbyNotification(notice: StandbyNotice): Notification {
        val localized = inAppLanguage()
        val interrupted = app.recording.checked.value?.readiness == Readiness.INTERRUPTED
        return NotificationCompat.Builder(localized, STANDBY_CHANNEL)
            .setSmallIcon(R.drawable.ic_map_marker_path)
            .setContentTitle(notice.title)
            .setContentText(notice.text)
            .setStyle(notice.text?.let { NotificationCompat.BigTextStyle().bigText(it) })
            .setContentIntent(if (interrupted) openApp(2) else openPage(Page.AUTOMATIC, 4))
            .addAction(
                R.drawable.ic_close, localized.getString(R.string.standby_hide), openSettingsFromNotification(standbyChannelSettings(), 7),
            )
            .addAction(R.drawable.ic_stop, localized.getString(R.string.standby_off), action(ACTION_OFF))
            // Nobody has to learn from the locked phone whether the app waits.
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setOngoing(true)
            .setShowWhen(false)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    /** Once for every start by itself, so that nobody overlooks it. */
    private fun startedNotification(): Notification {
        val localized = inAppLanguage()
        return NotificationCompat.Builder(localized, STARTED_CHANNEL)
            .setSmallIcon(R.drawable.ic_map_marker_path)
            .setContentTitle(localized.getString(R.string.auto_started))
            .setContentIntent(openApp(3))
            .addAction(R.drawable.ic_stop, localized.getString(R.string.recording_stop), stopFromNotification())
            .addAction(
                // Nothing brings a discarded recording back: whoever finds the locked phone must not do that. Before Android 12
                // there is no such protection.
                NotificationCompat.Action.Builder(
                    R.drawable.ic_delete_outline, localized.getString(R.string.summary_discard), action(ACTION_DISCARD),
                ).setAuthenticationRequired(true).build(),
            )
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun action(action: String): PendingIntent = PendingIntent.getService(this, 0, intent(this, action), FLAGS)

    private fun stopFromNotification(): PendingIntent =
        PendingIntent.getService(this, 0, intent(this, ACTION_STOP).putExtra(EXTRA_NOTIFICATION, true), FLAGS)

    /** Renews the notification; on a change of the phase, the movement and the receiver only. */
    private fun show() = notifications.notify(foregroundId, notification())

    /** No places and no distances: it shows on the lock screen. */
    private fun notification(): Notification {
        val localized = inAppLanguage()
        val title = when {
            // In a pause the receiver is not needed, and nobody would tell when it is switched on again.
            receiverOff && phase != RecordingPhase.PAUSED -> R.string.recording_no_location
            phase == RecordingPhase.RESTING -> R.string.recording_resting
            phase == RecordingPhase.PAUSED -> R.string.recording_paused
            else -> R.string.recording_running
        }
        return NotificationCompat.Builder(localized, CHANNEL)
            .setSmallIcon(R.drawable.ic_map_marker_path)
            .setContentTitle(localized.getString(title))
            .setContentText(localized.getString(movementName(movement)))
            .setContentIntent(openApp(0))
            .addAction(R.drawable.ic_stop, localized.getString(R.string.recording_stop), stopFromNotification())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setUsesChronometer(true)
            .setWhen(since)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    /** Says that the recording is over while nobody looks; silently dropped without the permission. */
    private fun finished(text: Int) {
        val localized = inAppLanguage()
        val message = localized.getString(text)
        val notification = NotificationCompat.Builder(localized, CHANNEL)
            .setSmallIcon(R.drawable.ic_map_marker_path)
            .setContentTitle(localized.getString(R.string.app_name))
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(openApp(1))
            .setAutoCancel(true)
            .build()
        notifications.notify(NOTIFICATION_FINISHED, notification)
    }

    private fun openApp(request: Int): PendingIntent {
        val intent = Intent(this, AppActivity::class.java)
            .setAction(AppActivity.ACTION_SHOW_RECORDING)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(this, request, intent, FLAGS)
    }

    private fun command(action: String): PendingIntent = PendingIntent.getService(this, 1, intent(this, action), FLAGS)

    companion object {
        private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

        private fun intent(context: Context, action: String) =
            Intent(context, RecordingService::class.java).setAction(action)

        /** Only while the app is visible: Android allows no other start with the location. */
        fun start(context: Context, resume: Boolean = false) {
            val state = context.app.recording
            if (context.locationAccess() != LocationAccess.PRECISE) {
                state.problem = RecordingProblem.NOT_ALLOWED
                return
            }
            try {
                // Not startForegroundService: a refused start would then end in a crash.
                context.startService(intent(context, ACTION_START).putExtra(EXTRA_RESUME, resume))
            } catch (e: IllegalStateException) {
                Log.w("PathQuest", e.javaClass.simpleName)
                state.problem = RecordingProblem.NOT_ALLOWED
            }
        }

        fun stop(context: Context) {
            if (context.app.recording.active) context.startService(intent(context, ACTION_STOP))
        }

        /** Makes the service follow the switch of automatic recording. Only while the app is visible. */
        fun refresh(context: Context) {
            try {
                context.startService(intent(context, ACTION_STANDBY))
            } catch (e: IllegalStateException) {
                Log.w("PathQuest", e.javaClass.simpleName)
            }
        }

        /**
         * Standby comes back, or looks whether everything still works if it is there. The answer is in [RecordingState.checked]. False if
         * it cannot run; that is told then.
         */
        fun standByInBackground(context: Context): Boolean {
            fun problem(facts: StandbyFacts): Boolean {
                context.app.standbyChecked(facts.readiness, due = true)
                return false
            }
            // Checked first: a service started like this must show its notification.
            if (!context.autoAllowed()) return problem(StandbyFacts(allowed = false))
            return try {
                context.startForegroundService(intent(context, ACTION_STANDBY))
                true
            } catch (e: IllegalStateException) {
                // From Android 12 on only a restart and an update may do it, unless the service runs already.
                Log.w("PathQuest", e.javaClass.simpleName)
                problem(StandbyFacts(ended = true))
            }
        }

        /** The motion sensor of the debug build. */
        fun pretendMove(context: Context) = pretend(context, ACTION_MOVED)

        /** Headphones or a car of the debug build. */
        fun pretendAudio(context: Context) = pretend(context, ACTION_AUDIO)

        private fun pretend(context: Context, action: String) {
            try {
                context.startService(intent(context, action))
            } catch (e: IllegalStateException) {
                Log.w("PathQuest", e.javaClass.simpleName)
            }
        }
    }
}
