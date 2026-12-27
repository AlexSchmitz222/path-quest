// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

/** The only folder another app may read, one file at a time (res/xml/file_paths.xml). */
private fun Context.sharedFolder() = File(cacheDir, "share")

/** A shared file holds positions: it goes before the next one is written and at the start of the app. */
fun Context.clearShared() {
    sharedFolder().deleteRecursively()
}

/** Writes [text] to a file and returns what hands it to another app. Throws an IOException if it cannot be written. */
fun Context.shareIntent(name: String, type: String, text: String): Intent {
    clearShared()
    val file = File(sharedFolder().apply { mkdirs() }, name)
    file.writeText(text)
    val uri = FileProvider.getUriForFile(this, "$packageName.files", file)
    return Intent(Intent.ACTION_SEND)
        .setType(type)
        .putExtra(Intent.EXTRA_STREAM, uri)
        // The chooser passes the permission on by the clip data.
        .apply { clipData = ClipData.newRawUri(null, uri) }
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}
