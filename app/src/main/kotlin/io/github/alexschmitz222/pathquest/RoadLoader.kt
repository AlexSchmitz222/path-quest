// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.alexschmitz222.pathquest.core.Gain
import io.github.alexschmitz222.pathquest.core.RoadHostException
import io.github.alexschmitz222.pathquest.core.RoadLoadException
import io.github.alexschmitz222.pathquest.core.RoadProblem
import io.github.alexschmitz222.pathquest.core.StorageException
import io.github.alexschmitz222.pathquest.core.StorageProblem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private const val PROGRESS_MILLIS = 100L

/** Loads road data, one district after the other, also while other pages are open. Use it on the main thread. */
class RoadLoader(private val app: PathQuestApp) {
    /** How a district was asked for: to be kept, and by the app itself instead of by the user. */
    private data class Order(val keep: Boolean, val automatic: Boolean)

    /** The one being loaded first. */
    var queue by mutableStateOf(emptyList<String>())
        private set

    /** Of the first one, 0 to 1. */
    var progress by mutableFloatStateOf(0f)
        private set

    /** Why the last try ended. */
    var problem by mutableStateOf<RoadProblem?>(null)
        private set

    /** The road data now comes from here, and the last try ended because nobody agreed to it yet: [agree]. */
    var newHost by mutableStateOf<String?>(null)
        private set

    /** What is still missing because of [problem] or [newHost]. */
    var failed by mutableStateOf(emptyList<String>())
        private set

    /** [refreshIndex] is running. */
    var searching by mutableStateOf(false)
        private set

    private val orders = HashMap<String, Order>()
    private var failedOrders = emptyMap<String, Order>()
    private var automaticFailed = false
    private var job: Job? = null

    /** A cancelled load ends a moment later; the next one waits for it. */
    private val mutex = Mutex()

    fun load(districts: Collection<String>, keep: Boolean) =
        enqueue(districts.associateWith { Order(keep, automatic = false) })

    fun cancel() {
        job?.cancel()
        job = null
        clearQueue()
    }

    fun retry() {
        if (failed.isEmpty()) {
            refreshIndex()
        } else {
            enqueue(failedOrders.mapValues { it.value.copy(automatic = false) })
        }
    }

    /** The user lets road data be loaded from [host]; what waited for that is loaded now. */
    fun agree(host: String) {
        app.settings.roadsHost = host
        if (newHost != null) retry() else automatic()
    }

    fun dismiss() {
        problem = null
        newHost = null
        failed = emptyList()
        failedOrders = emptyMap()
    }

    /** [onFound] gets the number of loaded districts with newer road data, unless the search fails. */
    fun refreshIndex(onFound: (Int) -> Unit = {}) {
        if (searching) return
        searching = true
        // What failed to load stays on show.
        if (failed.isEmpty()) problem = null
        app.scope.launch {
            try {
                withContext(Dispatchers.IO) { app.library.loadIndex() }
                app.changes++
                onFound(withContext(Dispatchers.IO) { app.library.loaded().count { app.library.current(it.district) == false } })
                // Other totals can bring a sticker.
                app.celebrate(withContext(Dispatchers.IO) { app.book.settle() })
            } catch (e: RoadLoadException) {
                problem = e.problem
            } catch (e: StorageException) {
                app.report(e)
            } finally {
                searching = false
            }
        }
    }

    /**
     * Loads what waiting points need and, as far as there is room for it, what is missing for the collection, if the user turned
     * that on. Never call it from a service.
     */
    fun automatic() {
        // Not during the introduction: nothing goes online before it is answered.
        if (app.intro != null || !app.settings.autoRoads || app.recording.active || automaticFailed) return
        app.scope.launch {
            val needed = app.read(emptySet()) { if (app.library.host == app.agreedHost) missing() else emptySet() }
            // Checked after the reading: all of it may have changed meanwhile.
            if (app.settings.autoRoads && !app.recording.active && !automaticFailed && queue.isEmpty() && needed.isNotEmpty()) {
                enqueue(needed.associateWith { Order(keep = false, automatic = true) })
            }
        }
    }

    /** Blocks. */
    private fun missing(): Set<String> {
        val unloaded = app.unloadedRoads()
        if (unloaded.isNotEmpty() && app.library.index == null) try {
            app.library.loadIndex()
        } catch (e: RoadLoadException) {
            // Offline or the like: the map and the page "Regions" offer it, and the next start tries again.
            return app.book.needed()
        }
        // The index can name another host; then the next load asks.
        val room = if (app.library.host == app.agreedHost) app.library.fitting(unloaded) else emptyList()
        return app.book.needed() + room
    }

    fun keep(district: String) = changeFiles { app.library.keep(district) }

    fun delete(district: String) {
        app.settings.deletedRoads += district
        changeFiles { app.library.delete(district) }
    }

    private fun changeFiles(change: () -> Unit) {
        app.scope.launch {
            try {
                withContext(Dispatchers.IO) { change() }
            } catch (e: RoadLoadException) {
                problem = e.problem
            } catch (e: StorageException) {
                app.report(e)
            }
            app.changes++
        }
    }

    private fun enqueue(added: Map<String, Order>) {
        if (added.isEmpty()) return
        dismiss()
        orders.putAll(added)
        queue = queue + (added.keys - queue.toSet())
        if (job?.isActive != true) job = app.scope.launch { mutex.withLock { work() } }
    }

    private suspend fun work() {
        val worker = currentCoroutineContext().job
        while (true) {
            worker.ensureActive()
            val district = queue.firstOrNull() ?: return
            val keep = orders.getValue(district).keep
            progress = 0f
            try {
                CrashLog.mark("road data loading")
                // Once the file is in place it has to be counted, also if the user cancels just then.
                val gain = withContext(Dispatchers.IO + NonCancellable) { fetch(district, keep, worker) }
                CrashLog.mark("road data loaded")
                if (district in app.settings.deletedRoads) app.settings.deletedRoads -= district
                app.celebrate(gain)
                app.changes++
                worker.ensureActive()
                orders.remove(district)
                queue = queue - district
            } catch (e: RoadLoadException) {
                worker.ensureActive()
                fail(e.problem)
            } catch (e: RoadHostException) {
                worker.ensureActive()
                newHost = e.host
                rememberFailed()
                clearQueue()
            } catch (e: StorageException) {
                // A full storage is shown like one during the download, with a retry; anything else is reported.
                val full = e.problem == StorageProblem.FULL
                if (!full) app.report(e)
                worker.ensureActive()
                fail(RoadProblem.NO_SPACE.takeIf { full })
            }
        }
    }

    /** Blocks. [worker] tells whether the user cancelled. */
    private fun fetch(district: String, keep: Boolean, worker: Job): Gain {
        var reported = 0L
        fun report(bytes: Long) {
            worker.ensureActive()
            val now = SystemClock.elapsedRealtime()
            if (now - reported >= PROGRESS_MILLIS) {
                reported = now
                val total = app.library.index?.regions?.get(district)?.bytes ?: 0
                if (total > 0) progress = (bytes.toFloat() / total).coerceAtMost(1f)
            }
        }
        app.library.load(district, keep, ::report, agreed = { it == app.agreedHost }) { before, after ->
            app.book.replace(before, after)
        }
        val gain = app.book.settle()
        app.library.tidy(app.book.needed())
        return gain
    }

    /** One failure ends the whole queue; nothing is tried again by itself. */
    private fun fail(why: RoadProblem?) {
        if (orders.values.any { it.automatic }) automaticFailed = true
        if (why != null) {
            problem = why
            rememberFailed()
        }
        clearQueue()
    }

    private fun rememberFailed() {
        failed = queue
        failedOrders = orders.toMap()
    }

    private fun clearQueue() {
        orders.clear()
        queue = emptyList()
        progress = 0f
    }
}
