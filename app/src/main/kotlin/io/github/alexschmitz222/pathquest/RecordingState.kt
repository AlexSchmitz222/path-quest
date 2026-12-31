// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.alexschmitz222.pathquest.core.Movement
import io.github.alexschmitz222.pathquest.core.Readiness
import io.github.alexschmitz222.pathquest.core.RecordingPhase
import io.github.alexschmitz222.pathquest.core.RecordingResult
import io.github.alexschmitz222.pathquest.core.RoadKind
import io.github.alexschmitz222.pathquest.core.SearchEnd
import io.github.alexschmitz222.pathquest.core.StandbyPhase
import kotlinx.coroutines.flow.MutableStateFlow

enum class RecordingProblem { NOT_ALLOWED, FAILED }

/** What standby does right now. Times are those of the device clock; nothing of it is stored. */
data class StandbyState(
    val phase: StandbyPhase,
    /** The motion sensor could be switched on. */
    val sensor: Boolean,
    /** Until then no movement begins a search. */
    val pausedUntil: Long?,
    val lastMoved: Long?,
    val lastSearch: SearchEnd?,
)

/**
 * What standby really could do when it was looked at. [at]: time of the device clock. [exit]: why the process before ended, one of the
 * reasons of ApplicationExitInfo; only if Android does not let standby come back, and from Android 11 on. No data class: every check
 * is a new one.
 */
class Checked(val readiness: Readiness, val at: Long, val exit: Int? = null)

/** What the pages see of the recording; Compose state, one instance in [PathQuestApp]. Written on the main thread only. */
class RecordingState {
    var active by mutableStateOf(false)
        internal set
    /** It began by itself. */
    var automatic by mutableStateOf(false)
        internal set
    var phase by mutableStateOf(RecordingPhase.RUNNING)
        internal set
    var movement: Movement? by mutableStateOf(null)
        internal set
    var meters by mutableDoubleStateOf(0.0)
        internal set
    /** Up to the newest point. */
    var seconds by mutableLongStateOf(0L)
        internal set
    /** When [seconds] last changed, as elapsed real time; null before the first point of this session, nothing counts until then. */
    var secondsAt: Long? = null
        internal set
    var speed: Double? by mutableStateOf(null)
        internal set

    /** A point in the last 30 seconds; says something while running only. */
    var reception by mutableStateOf(false)
        internal set
    var problem: RecordingProblem? by mutableStateOf(null)
        internal set

    /** Null while nothing waits for a journey. */
    var standby: StandbyState? by mutableStateOf(null)
        internal set

    /** The last check of automatic recording; null while it is switched off or nothing was looked at yet. */
    internal val checked = MutableStateFlow<Checked?>(null)

    /** Of the last recording, until the page has shown it. */
    var result: RecordingResult? by mutableStateOf(null)
        internal set

    /** The page "Record" sets it while it is visible: positions then come at once instead of in batches. */
    var watched = false
        set(value) {
            if (field == value) return
            field = value
            onWatched()
        }

    internal var onWatched: () -> Unit = {}

    /** Tracks are no longer saved; see [PathQuestApp.saveTracks]. */
    internal var onTracksOff: () -> Unit = {}

    /** What was collected of this kind is being deleted. */
    internal var onKindRemoved: (RoadKind) -> Unit = {}
}
