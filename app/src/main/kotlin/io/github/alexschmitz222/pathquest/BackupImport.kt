// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.alexschmitz222.pathquest.core.DataBundle
import io.github.alexschmitz222.pathquest.core.Gain
import io.github.alexschmitz222.pathquest.core.JsonException
import io.github.alexschmitz222.pathquest.core.Measures
import io.github.alexschmitz222.pathquest.core.StorageException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException

private const val MAX_BACKUP_BYTES = 100 * 1024 * 1024

/** What is going on; null while nothing is. */
sealed interface BackupStep {
    data object Working : BackupStep

    /** The backup is read and holds [tracks] tracks. */
    class Asking(val text: String, val tracks: Int) : BackupStep
}

/** What an import came to: a text, and for a successful one what it brought. */
class Imported(@param:StringRes val text: Int, val gain: Gain? = null)

/** Reads a backup and merges it, also while other pages are open. Use it on the main thread. */
class BackupImport(private val app: PathQuestApp) {
    var step by mutableStateOf<BackupStep?>(null)
        private set
    var result by mutableStateOf<Imported?>(null)
        private set

    /** Asks before tracks are imported; without any there is nothing to ask. */
    fun read(file: Uri) {
        if (step != null) return
        work {
            val text = withContext(Dispatchers.IO) { app.readBackup(file) } ?: return@work Imported(R.string.import_failed)
            val tracks = withContext(Dispatchers.IO) { DataBundle.trackCount(text) }
            if (tracks == 0) return@work merge(text, tracks = false)
            step = BackupStep.Asking(text, tracks)
            null
        }
    }

    fun start(tracks: Boolean) {
        val text = (step as? BackupStep.Asking)?.text ?: return
        work { merge(text, tracks) }
    }

    /** Closes the question; nothing was imported. */
    fun cancel() {
        if (step is BackupStep.Asking) step = null
    }

    private suspend fun merge(text: String, tracks: Boolean): Imported {
        val gain = withContext(Dispatchers.IO) { app.book.import(text, tracks) }
        app.celebrate(gain)
        app.settings.roadsHinted = false
        app.loader.automatic()
        return Imported(R.string.import_done, gain)
    }

    /** [block] returns the [result], or null after it asked something. */
    private fun work(block: suspend () -> Imported?) {
        CrashLog.mark("import")
        result = null
        step = BackupStep.Working
        app.scope.launch {
            result = try {
                block()
            } catch (e: JsonException) {
                Imported(R.string.import_failed)
            } catch (e: OutOfMemoryError) {
                Imported(R.string.import_too_large)
            } catch (e: StorageException) {
                failed(e)
            }
            if (step is BackupStep.Working) step = null
        }
    }

    /** Null if a stored file is in the way: the dialog about it says more. */
    private fun failed(e: StorageException): Imported? = when {
        e.failedWrite -> Imported(R.string.import_partial)
        e.file != DataBundle.NAME -> {
            app.report(e)
            null
        }
        e.newer -> Imported(R.string.import_newer)
        else -> Imported(R.string.import_failed)
    }
}

/** Null if it cannot be read or is larger than any backup. */
private fun PathQuestApp.readBackup(uri: Uri): String? = try {
    contentResolver.openInputStream(uri)?.use { input ->
        val bytes = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val count = input.read(buffer)
            if (count < 0 || bytes.size() > MAX_BACKUP_BYTES) break
            bytes.write(buffer, 0, count)
        }
        bytes.takeIf { it.size() <= MAX_BACKUP_BYTES }?.toString("UTF-8")
    }
} catch (e: IOException) {
    null
} catch (e: SecurityException) {
    null
}

@Composable
internal fun ImportCard() {
    val context = LocalContext.current
    val import = context.app.backupImport
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { if (it != null) import.read(it) }
    TitledCard(stringResource(R.string.import_title)) {
        Text(stringResource(R.string.import_text), style = MaterialTheme.typography.bodyMedium)
        PillButton(
            stringResource(R.string.import_button),
            // Not every file manager knows that a backup is JSON.
            { picker.launchSafely(context, arrayOf("*/*")) },
            icon = R.drawable.ic_import, enabled = import.step == null,
        )
        import.result?.let { imported ->
            val gain = imported.gain
            val text = if (gain == null) {
                stringResource(imported.text)
            } else {
                stringResource(imported.text, Measures.length(gain.meters, LocalConfiguration.current.locales[0]))
            }
            Outcome(gain != null, text)
        }
    }
    (import.step as? BackupStep.Asking)?.let {
        ImportDialog(R.string.import_button, import::start, import::cancel) {
            Text(pluralStringResource(R.plurals.import_tracks_text, it.tracks, it.tracks))
        }
    }
}

/**
 * The question before every import that holds tracks, whatever the file is: whether they are stored too. The setting "Save tracks"
 * is about recordings; here it only decides what is chosen at first. [content] stands above.
 */
@Composable
internal fun ImportDialog(
    @StringRes title: Int, onImport: (tracks: Boolean) -> Unit, onCancel: () -> Unit, content: @Composable () -> Unit,
) {
    val settings = LocalContext.current.app.settings
    var tracks by rememberSaveable { mutableStateOf(settings.saveTracks) }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
                content()
                TracksToggle(R.string.import_tracks, tracks) { tracks = it }
            }
        },
        confirmButton = { TextButton({ onImport(tracks) }) { Text(stringResource(R.string.import_start)) } },
        dismissButton = { TextButton(onCancel) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Whether tracks come along, into a backup or out of a file. */
@Composable
internal fun TracksToggle(@StringRes title: Int, checked: Boolean, onChange: (Boolean) -> Unit) =
    SettingToggle(R.drawable.ic_map_marker_path, title, checked, onChange, R.string.export_tracks_short)
