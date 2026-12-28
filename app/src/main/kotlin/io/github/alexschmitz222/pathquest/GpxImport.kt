// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.alexschmitz222.pathquest.core.Gain
import io.github.alexschmitz222.pathquest.core.GpxException
import io.github.alexschmitz222.pathquest.core.Gpx
import io.github.alexschmitz222.pathquest.core.GpxFile
import io.github.alexschmitz222.pathquest.core.GpxNotes
import io.github.alexschmitz222.pathquest.core.GpxProblem
import io.github.alexschmitz222.pathquest.core.GpxTrack
import io.github.alexschmitz222.pathquest.core.Measures
import io.github.alexschmitz222.pathquest.core.Movement
import io.github.alexschmitz222.pathquest.core.StorageException
import io.github.alexschmitz222.pathquest.core.Track
import io.github.alexschmitz222.pathquest.core.Tracks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.time.LocalDate
import java.util.UUID

private const val MAX_BYTES = 50L * 1024 * 1024

/** The longest name of a track, imported or typed. */
internal const val MAX_NAME = 100

/** What is going on; null while nothing is. */
sealed interface ImportStep {
    data class Reading(val done: Int, val total: Int) : ImportStep

    /** The tracks are read; [suggested] is how they were travelled, as far as anyone knows. */
    class Asking(val tracks: List<GpxTrack>, val suggested: Movement) : ImportStep

    data class Importing(val number: Int, val total: Int) : ImportStep
}

/** A file that could not be used: [text] has one placeholder for its name. */
class ImportError(@param:StringRes val text: Int, val file: String)

/** What the imported tracks brought together. */
data class ImportResult(val gain: Gain, val meters: Double, val waiting: Set<String>)

/** What the card shows of the last import. */
data class ImportReport(val errors: List<ImportError>, val notes: GpxNotes = GpxNotes(), val result: ImportResult? = null)

/** Reads GPX files and collects their roads, also while other pages are open. Use it on the main thread. */
class GpxImport(private val app: PathQuestApp) {
    var step by mutableStateOf<ImportStep?>(null)
        private set
    var report by mutableStateOf<ImportReport?>(null)
        private set

    private var job: Job? = null
    private var cancelled = false
    private var notes = GpxNotes()

    fun read(files: List<Uri>) {
        if (step != null) return
        report = null
        notes = GpxNotes()
        CrashLog.mark("import")
        step = ImportStep.Reading(0, files.size)
        job = app.scope.launch {
            val tracks = ArrayList<GpxTrack>()
            val errors = ArrayList<ImportError>()
            files.forEachIndexed { i, uri ->
                step = ImportStep.Reading(i, files.size)
                val (file, error) = withContext(Dispatchers.IO) { readFile(uri) }
                ensureActive()
                if (file != null) {
                    tracks += file.tracks
                    notes = notes.copy(
                        skippedPoints = notes.skippedPoints + file.notes.skippedPoints,
                        routes = notes.routes + file.notes.routes,
                    )
                }
                error?.let(errors::add)
            }
            report = errors.takeIf { it.isNotEmpty() }?.let { ImportReport(it) }
            val named = tracks.map { it.movement }.toSet().singleOrNull()
            step = if (tracks.isEmpty()) null else ImportStep.Asking(tracks, named ?: app.settings.movement)
        }
    }

    fun start(movement: Movement) {
        val tracks = (step as? ImportStep.Asking)?.tracks ?: return
        cancelled = false
        CrashLog.mark("import")
        step = ImportStep.Importing(1, tracks.size)
        job = app.scope.launch {
            val today = LocalDate.now().toEpochDay()
            var sum: ImportResult? = null
            for ((i, track) in tracks.withIndex()) {
                if (cancelled) break
                step = ImportStep.Importing(i + 1, tracks.size)
                // Null: the storage failed, and that is reported.
                val one = app.read(null) { collect(track, movement, today) } ?: break
                sum = sum?.plus(one) ?: one
                app.changes++
            }
            report = ImportReport(report?.errors.orEmpty(), notes, sum)
            step = null
            sum?.let { app.celebrate(it.gain) }
            app.loader.automatic()
        }
    }

    /** Stops reading at once, importing after the current track. Also closes the question. */
    fun cancel() {
        if (step is ImportStep.Importing) {
            cancelled = true
        } else {
            job?.cancel()
            step = null
        }
    }

    private fun collect(track: GpxTrack, movement: Movement, today: Long): ImportResult {
        // The track first: if the storage is full, its roads are not collected without the result saying so.
        val saved = if (app.settings.saveTracks) save(track, movement) else null
        val one = try {
            app.book.importTrack(track.segments, movement, today)
        } catch (e: StorageException) {
            saved?.let(app.store::deleteTrack)
            throw e
        }
        return ImportResult(one.gain, one.meters, one.waiting)
    }

    /** The id of the stored track; null if there was nothing to store. */
    private fun save(track: GpxTrack, movement: Movement): String? {
        val segments = Tracks.clean(track.segments, movement).ifEmpty { return null }
        val name = track.name?.take(MAX_NAME)?.takeIf { it.isNotBlank() }
        val id = UUID.randomUUID().toString()
        app.store.saveTrack(Track(id, movement, name, segments))
        return id
    }

    private operator fun ImportResult.plus(other: ImportResult) = ImportResult(
        Gain(
            gain.meters + other.gain.meters, gain.streets + other.gain.streets, gain.districts + other.gain.districts,
            gain.stickers + other.gain.stickers, other.gain.rank ?: gain.rank,
        ),
        meters + other.meters, waiting + other.waiting,
    )

    /** Blocks. Names of files are shown to the user and never logged. */
    private fun readFile(uri: Uri): Pair<GpxFile?, ImportError?> {
        var name = uri.lastPathSegment.orEmpty()
        fun failed(@StringRes text: Int) = null to ImportError(text, name)
        return try {
            val resolver = app.contentResolver
            var size = 0L
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use {
                if (it.moveToFirst()) {
                    it.getString(0)?.let { shown -> name = shown }
                    size = it.getLong(1)
                }
            }
            if (size > MAX_BYTES) return failed(R.string.gpx_too_large)
            val stream = resolver.openInputStream(uri) ?: return failed(R.string.gpx_unreadable)
            // Not every provider knows the size in advance.
            stream.use { Gpx.read(Limited(it)) } to null
        } catch (e: TooLarge) {
            failed(R.string.gpx_too_large)
        } catch (e: GpxException) {
            failed(
                when (e.problem) {
                    GpxProblem.NOT_XML -> R.string.gpx_not_xml
                    GpxProblem.NOT_GPX -> R.string.gpx_not_gpx
                    GpxProblem.NO_TRACK -> R.string.gpx_no_track
                },
            )
        } catch (e: IOException) {
            failed(R.string.gpx_unreadable)
        } catch (e: SecurityException) {
            failed(R.string.gpx_unreadable)
        }
    }

    private class TooLarge : IOException()

    /** Fails as soon as more than [MAX_BYTES] have been read. */
    private class Limited(input: InputStream) : FilterInputStream(input) {
        private var count = 0L

        override fun read(): Int = super.read().also { if (it >= 0) add(1) }

        override fun read(b: ByteArray, off: Int, len: Int): Int = super.read(b, off, len).also { if (it > 0) add(it) }

        private fun add(bytes: Int) {
            count += bytes
            if (count > MAX_BYTES) throw TooLarge()
        }
    }
}

/** Choosing GPX files and what came of them. Not [primary] where the page has a main action of its own. */
@Composable
fun GpxImportCard(primary: Boolean = true) {
    val context = LocalContext.current
    val import = context.app.gpxImport
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        if (it.isNotEmpty()) import.read(it)
    }
    val step = import.step
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Text(
                stringResource(R.string.gpx_title), Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            Text(stringResource(R.string.gpx_text), style = MaterialTheme.typography.bodyMedium)
            when (step) {
                is ImportStep.Reading -> {
                    ProgressBar(step.done.toFloat() / step.total)
                    PillButton(stringResource(R.string.cancel), import::cancel)
                }
                is ImportStep.Importing -> {
                    Text(stringResource(R.string.gpx_running, step.number, step.total))
                    ProgressBar((step.number - 1f) / step.total)
                    PillButton(stringResource(R.string.cancel), import::cancel)
                }
                // GPX has no type that every file manager agrees on.
                else -> PillButton(
                    stringResource(R.string.gpx_choose), { picker.launchSafely(context, arrayOf("*/*")) },
                    kind = if (primary) PillKind.Primary else PillKind.Tonal, icon = R.drawable.ic_import,
                )
            }
            import.report?.let { Report(it) }
        }
    }
    if (step is ImportStep.Asking) MovementDialog(step, import)
}

@Composable
private fun MovementDialog(step: ImportStep.Asking, import: GpxImport) {
    var movement by remember(step) { mutableStateOf(step.suggested) }
    AlertDialog(
        onDismissRequest = import::cancel,
        title = { Text(stringResource(R.string.movement_title)) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { MovementChoice(movement) { movement = it } } },
        confirmButton = { TextButton({ import.start(movement) }) { Text(stringResource(R.string.gpx_title)) } },
        dismissButton = { TextButton(import::cancel) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun Report(report: ImportReport) {
    for (error in report.errors) InfoRow(R.drawable.ic_alert_outline, stringResource(error.text, error.file))
    val result = report.result ?: return
    val locale = LocalConfiguration.current.locales[0]
    InfoRow(
        R.drawable.ic_check_circle,
        stringResource(
            R.string.gpx_result, Measures.length(result.gain.meters, locale), Measures.length(result.meters, locale),
        ),
    )
    MissingRoads(result.waiting)
    val skipped = report.notes.skippedPoints
    if (skipped > 0) InfoRow(R.drawable.ic_information_outline, pluralStringResource(R.plurals.gpx_skipped, skipped, skipped))
    if (report.notes.routes > 0) InfoRow(R.drawable.ic_information_outline, stringResource(R.string.gpx_routes))
}

/** Those of [districts] whose road data is still missing, with a button that loads them. */
@Composable
internal fun MissingRoads(districts: Set<String>) {
    val app = LocalContext.current.app
    val missing by produceState(emptySet<String>(), districts, app.changes) {
        value = app.read(value) { app.book.needed().intersect(districts) }
    }
    if (missing.isEmpty()) return
    val loader = app.loader
    InfoRow(R.drawable.ic_download, pluralStringResource(R.plurals.gpx_waiting, missing.size, missing.size))
    val newHost = loader.newHost
    if (newHost != null) {
        HostQuestion(newHost)
        return
    }
    loader.problem?.let { InfoRow(R.drawable.ic_alert_outline, stringResource(problemText(it))) }
    PillButton(
        stringResource(R.string.regions_load_all), { loader.load(missing, keep = !app.settings.autoRoads) },
        enabled = loader.queue.isEmpty(),
    )
    if (loader.queue.isNotEmpty()) ProgressBar(loader.progress)
}
