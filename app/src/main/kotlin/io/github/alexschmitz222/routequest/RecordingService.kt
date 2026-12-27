// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.TriggerEvent
import android.hardware.TriggerEventListener
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.location.LocationRequestCompat
import io.github.alexschmitz222.routequest.core.Batching
import io.github.alexschmitz222.routequest.core.Movement
import io.github.alexschmitz222.routequest.core.RecordingPhase
import io.github.alexschmitz222.routequest.core.RecordingResult
import io.github.alexschmitz222.routequest.core.RecordingSession
import io.github.alexschmitz222.routequest.core.StorageException
import io.github.alexschmitz222.routequest.core.TrackPoint
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException

private const val CHANNEL = "recording"
private const val NOTIFICATION_RECORDING = 1
private const val NOTIFICATION_FINISHED = 2

private const val ACTION_START = "start"
private const val ACTION_STOP = "stop"
private const val ACTION_CHECK = "check"
private const val EXTRA_RESUME = "resume"
private const val EXTRA_NOTIFICATION = "notification"

private const val RESTING_SECONDS = 60
private const val BATCH_MILLIS = 30_000L
private const val RECEPTION_MILLIS = 30_000L

/** So long the receiver may take to hand over its last batch. */
private const val FLUSH_MILLIS = 2_000L

/**
 * Connects the satellite receiver, the motion sensor, an alarm and the notification with a [RecordingSession]; all rules are
 * there and in its recorder. It never loads road data and never celebrates: that is for the open app.
 */
class RecordingService : Service() {
    private enum class End { ASKED, NOTIFICATION, UNMOVED }

    private val main = Handler(Looper.getMainLooper())

    /** The thread of the session; also the positions arrive on it. */
    private val worker = Executors.newSingleThreadExecutor()

    // From here to [motion] only [worker] reads and writes.
    private var session: RecordingSession? = null
    private var movement = Movement.CAR

    /** One clock that never jumps: [startMillis] plus the time since [startElapsed]. */
    private var startMillis = 0L
    private var startElapsed = 0L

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

    private val locations by lazy { getSystemService(LocationManager::class.java) }
    private val sensors by lazy { getSystemService(SensorManager::class.java) }
    private val alarms by lazy { getSystemService(AlarmManager::class.java) }
    private val notifications by lazy { getSystemService(NotificationManager::class.java) }
    private val motionSensor: Sensor? by lazy { sensors.getDefaultSensor(Sensor.TYPE_SIGNIFICANT_MOTION) }

    private val listener = object : LocationListenerCompat {
        override fun onLocationChanged(location: Location) = take(location)
        override fun onProviderEnabled(provider: String) = receiver(off = false)
        override fun onProviderDisabled(provider: String) = receiver(off = true)
        override fun onFlushComplete(requestCode: Int) = finish()
    }

    private val motion = object : TriggerEventListener() {
        override fun onTrigger(event: TriggerEvent?) = onWorker {
            session?.moved(now())
            update()
        }
    }

    private val receptionLost = Runnable { app.recording.reception = false }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel(
            CHANNEL, inAppLanguage().getString(R.string.recording_channel), NotificationManager.IMPORTANCE_LOW,
        )
        notifications.createNotificationChannel(channel)
        app.recording.onWatched = { onWorker { if (listening) listen() } }
        app.recording.onTracksOff = { onWorker { guarded { session?.dropTrack(now()) } } }
    }

    // Not sticky: Android does not allow a service with location to be restarted on its own.
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val active = app.recording.active
        when (intent?.action) {
            ACTION_START -> if (!active) begin(intent.getBooleanExtra(EXTRA_RESUME, false))
            ACTION_STOP -> if (active) {
                val why = if (intent.getBooleanExtra(EXTRA_NOTIFICATION, false)) End.NOTIFICATION else End.ASKED
                onWorker { end(why) }
            } else {
                stopSelf(startId)
            }
            ACTION_CHECK -> if (active) {
                onWorker(::check)
            } else {
                stopSelf(startId)
            }
            else -> stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        app.recording.onWatched = {}
        app.recording.onTracksOff = {}
        onWorker {
            val open = session ?: return@onWorker
            release()
            guarded { open.save(now()) }
        }
        worker.shutdown()
        main.removeCallbacks(receptionLost)
        app.recording.active = false
        super.onDestroy()
    }

    private fun begin(resume: Boolean) {
        movement = app.settings.movement
        since = System.currentTimeMillis()
        // The instance may have recorded before.
        phase = RecordingPhase.RUNNING
        receiverOff = false
        batching = Batching()
        try {
            ServiceCompat.startForeground(
                this, NOTIFICATION_RECORDING, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
            )
        } catch (e: SecurityException) {
            refuse(e)
            return
        } catch (e: IllegalStateException) {
            // ForegroundServiceStartNotAllowedException, which exists from Android 12 on.
            refuse(e)
            return
        }
        notifications.cancel(NOTIFICATION_FINISHED)
        app.recording.apply {
            active = true
            movement = this@RecordingService.movement
            phase = RecordingPhase.RUNNING
            meters = 0.0
            seconds = 0
            speed = null
            reception = false
            problem = null
            result = null
        }
        onWorker { open(resume) }
    }

    private fun refuse(e: Exception) {
        Log.w("RouteQuest", e.javaClass.simpleName)
        app.recording.problem = RecordingProblem.NOT_ALLOWED
        stopSelf()
    }

    private fun now(): Long = startMillis + SystemClock.elapsedRealtime() - startElapsed

    private fun open(resume: Boolean) {
        val app = app
        var failed = true
        val opened = guarded {
            startElapsed = SystemClock.elapsedRealtime()
            startMillis = System.currentTimeMillis()
            val zone = ZoneId.systemDefault()
            val canWake = motionSensor != null
            if (resume) {
                // A clock that was set back must not put the new points before the stored ones.
                app.store.openRecording()?.let { open ->
                    startMillis = maxOf(startMillis, maxOf(open.countedUntil, open.points.lastOrNull()?.millis ?: 0) + 1000)
                }
                RecordingSession.resume(
                    app.store, app.book, app.districts, app.library, app.settings.kinds, app.settings.saveTracks, zone,
                    canWake,
                )
            } else {
                RecordingSession.start(
                    app.store, app.book, app.districts, app.library, app.settings.kinds, movement,
                    app.settings.saveTracks, zone, canWake, LocalDate.now(zone).toEpochDay(),
                )
            }?.also {
                it.moved(now())
                it.save(now())
            }.also { failed = false }
        }
        if (opened == null) {
            // Without a failure there was nothing to resume.
            main.post {
                if (failed) app.recording.problem = RecordingProblem.FAILED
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
            fail(e)
            return
        } catch (e: IllegalArgumentException) {
            // No satellite receiver at all.
            fail(e)
            return
        }
        show()
        publish()
    }

    private fun fail(e: Exception) {
        Log.w("RouteQuest", e.javaClass.simpleName)
        release()
        main.post {
            app.recording.problem = RecordingProblem.FAILED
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
    } catch (e: IOException) {
        Log.w("RouteQuest", e.javaClass.simpleName)
        null
    }

    private fun take(location: Location) {
        val session = session ?: return
        val elapsed = location.elapsedRealtimeNanos / 1_000_000
        // A position from before the recording says nothing about it.
        if (elapsed < startElapsed) return
        val millis = startMillis + elapsed - startElapsed
        batching.heard(millis, now())
        val accuracy = location.accuracy.takeIf { location.hasAccuracy() }
        guarded { session.add(TrackPoint(location.latitude, location.longitude, millis, accuracy)) }
        main.post {
            if (!app.recording.active) return@post
            app.recording.reception = true
            main.removeCallbacks(receptionLost)
            main.postDelayed(receptionLost, RECEPTION_MILLIS)
        }
        update()
    }

    private fun receiver(off: Boolean) {
        if (session == null || receiverOff == off) return
        receiverOff = off
        if (off) main.post { app.recording.reception = false }
        show()
    }

    /** When the alarm comes. */
    private fun check() {
        val session = session ?: return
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
        if (recorder.phase != phase) {
            // Nothing else could end the pause.
            if (recorder.phase == RecordingPhase.PAUSED && !awaitMotion()) recorder.cannotWake()
            phase = recorder.phase
            if (phase != RecordingPhase.PAUSED) motionSensor?.let { sensors.cancelTriggerSensor(motion, it) }
            listen()
            show()
        }
        publish()
    }

    private fun awaitMotion(): Boolean = motionSensor?.let { sensors.requestTriggerSensor(motion, it) } ?: false

    /** Asks for positions as often as the phase needs them, not at all in a pause. */
    @SuppressLint("MissingPermission") // [start] checks it, and Android ends the process if it is taken away.
    private fun listen() {
        LocationManagerCompat.removeUpdates(locations, listener)
        // Android tells about a change only while somebody listens.
        receiverOff = !receiverOn()
        val seconds = when (phase) {
            RecordingPhase.RUNNING -> app.settings.accuracy.seconds(movement)
            RecordingPhase.RESTING -> RESTING_SECONDS
            RecordingPhase.PAUSED, RecordingPhase.ENDED -> null
        }
        listening = seconds != null
        // Android 12 is the first that can; once a minute is too seldom for it.
        batched = phase == RecordingPhase.RUNNING && batching.allowed && !app.recording.watched &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        batching.requested(batched, now())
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

    /** Wakes the device for the next check; it need not be on time. */
    private fun setAlarm() {
        val next = minOf(session?.recorder?.nextCheck() ?: return, batching.nextCheck())
        if (next == Long.MAX_VALUE) return
        alarms.setAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME_WAKEUP, startElapsed + next - startMillis, command(ACTION_CHECK),
        )
    }

    private fun publish() {
        val recorder = session?.recorder ?: return
        val phase = recorder.phase
        val movement = recorder.movement
        val meters = recorder.meters
        val seconds = recorder.seconds
        val speed = recorder.speed
        main.post {
            val state = app.recording
            if (!state.active) return@post
            state.phase = phase
            state.movement = movement
            state.meters = meters
            state.seconds = seconds
            state.speed = speed
        }
    }

    private fun end(why: End) {
        if (session == null || ending != null) return
        ending = why
        if (batched && why != End.UNMOVED && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                // The last positions are still in the receiver; [finish] comes after them, or without them if it does not answer.
                locations.requestFlush(LocationManager.GPS_PROVIDER, listener, 0)
                main.postDelayed({ onWorker(::finish) }, FLUSH_MILLIS)
                return
            } catch (e: IllegalArgumentException) {
                Log.w("RouteQuest", e.javaClass.simpleName)
            }
        }
        finish()
    }

    private fun finish() {
        val open = session ?: return
        val why = ending ?: return
        release()
        val result = guarded { open.finish(now()) }
        main.post {
            app.recording.result = result
            // The open recording stays as far as it was saved, to be resumed.
            if (result == null) app.recording.problem = RecordingProblem.FAILED else app.changes++
            if (why == End.UNMOVED) {
                finished(R.string.recording_ended)
            } else if (why == End.NOTIFICATION && !app.visible && result == RecordingResult.PENDING) {
                finished(R.string.recording_done)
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
        alarms.cancel(command(ACTION_CHECK))
    }

    /** On the main thread. */
    private fun close() {
        app.recording.apply {
            active = false
            speed = null
            reception = false
        }
        main.removeCallbacks(receptionLost)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun onWorker(task: () -> Unit) {
        try {
            worker.execute(task)
        } catch (e: RejectedExecutionException) {
            // A last position or sensor event of a service that is gone.
        }
    }

    /** Renews the notification; on a change of the phase and of the receiver only. */
    private fun show() = notifications.notify(NOTIFICATION_RECORDING, notification())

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
        val stop = PendingIntent.getService(
            this, 0, intent(this, ACTION_STOP).putExtra(EXTRA_NOTIFICATION, true), FLAGS,
        )
        return NotificationCompat.Builder(localized, CHANNEL)
            .setSmallIcon(R.drawable.ic_map_marker_path)
            .setContentTitle(localized.getString(title))
            .setContentText(localized.getString(movementName(movement)))
            .setContentIntent(openApp(0, page = null))
            .addAction(R.drawable.ic_stop, localized.getString(R.string.recording_stop), stop)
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
            .setContentIntent(openApp(1, Page.RECORD))
            .setAutoCancel(true)
            .build()
        notifications.notify(NOTIFICATION_FINISHED, notification)
    }

    private fun openApp(request: Int, page: Page?): PendingIntent {
        val intent = Intent(this, AppActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (page != null) intent.putExtra(AppActivity.EXTRA_PAGE, page.name)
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
                Log.w("RouteQuest", e.javaClass.simpleName)
                state.problem = RecordingProblem.NOT_ALLOWED
            }
        }

        fun stop(context: Context) {
            if (context.app.recording.active) context.startService(intent(context, ACTION_STOP))
        }
    }
}
