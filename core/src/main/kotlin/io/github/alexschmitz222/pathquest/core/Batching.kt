// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

/**
 * Whether the receiver may collect positions and hand them over late, so that the device can sleep in between. Some devices then
 * hand over nothing at all, or nothing more after the first batch, and Android does not tell; so silence ends it for the rest of
 * the recording. After a batch it is more likely that there is just no reception, so it takes longer. Times as in [Recorder].
 */
class Batching {
    var allowed = true
        private set

    /** Since when nothing came although batches were asked for; null while they are not. */
    private var silentSince: Long? = null
    private var proven = false

    /** With every request to the receiver. */
    fun requested(batched: Boolean, now: Long) {
        silentSince = if (batched) now else null
    }

    /**
     * A position measured at [millis] has arrived. Only one that comes late was in a batch: another app may ask for them at
     * once.
     */
    fun heard(millis: Long, now: Long) {
        if (silentSince == null) return
        silentSince = now
        if (now - millis >= LATE_MILLIS) proven = true
    }

    fun check(now: Long) {
        if (now >= nextCheck()) allowed = false
    }

    /** [Long.MAX_VALUE] if there is nothing to check. */
    fun nextCheck(): Long {
        val since = silentSince
        return if (since == null) Long.MAX_VALUE else since + if (proven) PROVEN_SILENCE_MILLIS else SILENCE_MILLIS
    }

    private companion object {
        const val SILENCE_MILLIS = 90_000L

        /** Longer than most tunnels: without batches the battery pays for the rest of the way. */
        const val PROVEN_SILENCE_MILLIS = 5 * 60_000L
        const val LATE_MILLIS = 10_000L
    }
}
