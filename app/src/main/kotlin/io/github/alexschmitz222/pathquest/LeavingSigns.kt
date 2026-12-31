// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Handler
import android.os.PowerManager
import android.util.Log
import io.github.alexschmitz222.pathquest.core.LeavingSign

/**
 * What tells besides the motion sensor that somebody may leave: the Wi-Fi is gone, or headphones or a car connected by Bluetooth. It
 * only learns that there is a connection, never with what: names and addresses are not read. Everything on the thread of [main].
 */
internal class LeavingSigns(
    context: Context, private val main: Handler, private val onWifi: (connected: Boolean) -> Unit, private val onSign: (LeavingSign) -> Unit,
) {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val audio = context.getSystemService(AudioManager::class.java)

    /** Only while a loss waits to be confirmed: a sleeping device would not count the seconds. */
    private val awake = context.getSystemService(PowerManager::class.java)
        .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PathQuest:wifi").apply { setReferenceCounted(false) }

    private var running = false
    private val networks = HashSet<Network>()

    /** Read by other threads too. */
    @Volatile var connected = false
        private set

    private val lost = Runnable {
        connected = false
        onWifi(false)
        onSign(LeavingSign.WIFI_LOST)
        awake.release()
    }

    // Every connection is a new network, also one with the same router.
    private val wifi = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            if (!running) return
            networks += network
            confirmLoss(false)
            connected = true
            onWifi(true)
        }

        override fun onLost(network: Network) {
            networks -= network
            if (running && connected && networks.isEmpty()) confirmLoss(true)
        }
    }

    private val devices = object : AudioDeviceCallback() {
        /** The first call only lists what is there already. */
        var listed = false

        override fun onAudioDevicesAdded(added: Array<AudioDeviceInfo>) {
            if (running && listed && added.any { it.type in BLUETOOTH }) onSign(LeavingSign.AUDIO)
            listed = true
        }
    }

    /** Does nothing if it runs already. */
    fun start() {
        if (running) return
        running = true
        // Nobody listened for a while. If there is a connection, [wifi] hears of it at once.
        onWifi(false)
        // A car may have a network of its own without the internet.
        val any = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build()
        try {
            connectivity.registerNetworkCallback(any, wifi, main)
        } catch (e: SecurityException) {
            // Some devices with Android 11 refuse it by mistake; the other signs still work.
            Log.w("PathQuest", e.javaClass.simpleName)
        }
        devices.listed = false
        audio.registerAudioDeviceCallback(devices, main)
    }

    fun stop() {
        if (!running) return
        running = false
        try {
            connectivity.unregisterNetworkCallback(wifi)
        } catch (e: IllegalArgumentException) {
            // It was refused in [start].
            Log.w("PathQuest", e.javaClass.simpleName)
        }
        audio.unregisterAudioDeviceCallback(devices)
        confirmLoss(false)
        networks.clear()
        connected = false
    }

    /** A phone changes from one router to the next, or loses the connection for a moment. */
    private fun confirmLoss(wait: Boolean) {
        main.removeCallbacks(lost)
        if (wait) {
            awake.acquire(2 * LOST_MILLIS)
            main.postDelayed(lost, LOST_MILLIS)
        } else {
            awake.release()
        }
    }

    private companion object {
        const val LOST_MILLIS = 10_000L

        /** The last two exist from Android 12 on; before that no device has them. */
        val BLUETOOTH = setOf(
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER,
        )
    }
}
