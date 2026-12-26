// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest

import android.content.Context
import android.media.AudioTimestamp
import io.github.alexschmitz222.routequest.core.Sounds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Plays samples and says how far they are, so that the picture follows the sound: the output has a delay of its own, which
 * differs from phone to phone. Without sound (switched off, silent phone) the clock runs on its own.
 */
class SoundClock(context: Context, samples: ShortArray?, volume: Float = 1f) {
    private val track = samples?.let { CelebrationSound.playSamples(context, it, Sounds.RATE, volume) }
    private val requested = System.nanoTime()
    private var start = if (track == null) requested else -1L
    private val stamp = AudioTimestamp()

    /** Seconds of the sound at [frameNanos], 0 until the phone really plays. */
    fun seconds(frameNanos: Long): Float {
        if (start < 0) {
            // The track releases itself when it is done, so asking it may fail.
            if (runCatching { track!!.getTimestamp(stamp) }.getOrDefault(false)) {
                start = stamp.nanoTime - stamp.framePosition * 1_000_000_000L / Sounds.RATE
            } else if (frameNanos - requested > TIMEOUT_NANOS) start = requested
        }
        return if (start < 0) 0f else maxOf(0f, (frameNanos - start) / 1e9f)
    }

    fun stop() {
        track?.let { runCatching { it.stop(); it.release() } }
    }

    private companion object {
        /** Some phones give no time stamp at all; then the clock counts from the start. */
        const val TIMEOUT_NANOS = 600_000_000L
    }
}

private val synthesised = ConcurrentHashMap<String, ShortArray>()

/** The sound [name], synthesised by [make] off the main thread when it is first asked for, then kept. */
internal suspend fun soundOf(name: String, make: () -> ShortArray): ShortArray =
    synthesised[name] ?: withContext(Dispatchers.Default) { synthesised.getOrPut(name, make) }
