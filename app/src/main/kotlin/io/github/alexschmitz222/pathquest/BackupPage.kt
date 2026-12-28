// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.net.Uri
import android.provider.DocumentsContract
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream

private const val BACKUP_NAME = "path-quest-backup.json"

/** "Import & export": the whole collection as a file, and GPX files. */
@Composable
internal fun BackupSettings() {
    ExportCard()
    ImportCard()
    GpxImportCard()
}

/** What decides about the hints below the export: stored tracks, damaged ones, and journeys that wait for road data. */
private class StoredParts(val tracks: Boolean = false, val unreadable: Boolean = false, val waiting: Boolean = false)

@Composable
private fun ExportCard() {
    val context = LocalContext.current
    val app = context.app
    val stored by produceState(StoredParts(), app.changes) {
        value = app.read(value) {
            StoredParts(
                app.store.trackIds().isNotEmpty(), app.store.unreadableTracks().isNotEmpty(),
                app.store.waiting().isNotEmpty(),
            )
        }
    }
    var withTracks by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var result by rememberSaveable { mutableStateOf<Int?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        app.scope.launch {
            result = if (app.export(uri, withTracks)) R.string.export_done else R.string.export_failed
            busy = false
        }
    }
    TitledCard(stringResource(R.string.export_title)) {
        Text(stringResource(R.string.export_text), style = MaterialTheme.typography.bodyMedium)
        if (stored.tracks) TracksToggle(R.string.export_tracks, withTracks) { withTracks = it }
        if (stored.unreadable && withTracks) InfoRow(R.drawable.ic_alert_outline, stringResource(R.string.export_unreadable))
        if (stored.waiting) InfoRow(R.drawable.ic_information_outline, stringResource(R.string.export_waiting))
        PillButton(
            stringResource(R.string.export_button),
            {
                result = null
                picker.launchSafely(context, BACKUP_NAME)
            },
            icon = R.drawable.ic_export, enabled = !busy,
        )
        result?.let { Outcome(it == R.string.export_done, stringResource(it)) }
    }
}

/**
 * Writes the backup to [uri]. A document that could not be filled is removed again, but not an older backup that the user
 * wanted to replace, as long as nothing was written into it.
 */
private suspend fun PathQuestApp.export(uri: Uri, tracks: Boolean): Boolean {
    var begun = false
    val written = read(false) {
        try {
            val text = book.export(tracks).toByteArray()
            contentResolver.openOutputStream(uri, "wt")?.use {
                begun = true
                it.write(text)
                it.sync()
                true
            } ?: false
        } catch (e: OutOfMemoryError) {
            // All of it is one text. The largest collections do not fit into the memory of every device.
            false
        } catch (e: IOException) {
            false
        } catch (e: SecurityException) {
            false
        }
    }
    if (!written) withContext(Dispatchers.IO) {
        // Not every provider can read it again or delete it.
        runCatching { if (begun || isEmpty(uri)) DocumentsContract.deleteDocument(contentResolver, uri) }
    }
    return written
}

/** A full card or stick can take everything at first and fail only here; closing would hide that. */
private fun OutputStream.sync() {
    val descriptor = (this as? FileOutputStream)?.fd ?: return
    try {
        Os.fsync(descriptor)
    } catch (e: ErrnoException) {
        // Not a file but a pipe to the app that stores it: there is nothing to wait for.
        if (e.errno != OsConstants.EINVAL && e.errno != OsConstants.EROFS) throw IOException(e)
    }
}

private fun PathQuestApp.isEmpty(uri: Uri): Boolean = contentResolver.openInputStream(uri)?.use { it.read() } == -1

@Composable
internal fun Outcome(good: Boolean, text: String) =
    InfoRow(if (good) R.drawable.ic_check_circle else R.drawable.ic_alert_outline, text)
