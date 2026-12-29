// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import io.github.alexschmitz222.pathquest.core.UpdateTiming
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * The optional update notice: one request to GitHub's public release API when the app is opened ([UpdateTiming] says how often),
 * while the setting is on, and when asked for with the button. It sends nothing but the request itself (GitHub sees the IP address); nothing is downloaded or
 * installed, the card only links to the release page. The road data has its own repository, so that its releases are not
 * taken for a new version of the app.
 */
object UpdateCheck {
    const val REPO = "https://github.com/AlexSchmitz222/path-quest"
    const val RELEASES_PAGE = "https://github.com/AlexSchmitz222/path-quest/releases/latest"
    const val NEW_ISSUE = "$REPO/issues/new"
    private const val API = "https://api.github.com/repos/AlexSchmitz222/path-quest/releases/latest"

    /** Blocks: call it off the main thread. The tag of the newest release (for example "v0.2.0"), or null when it could not be read. */
    fun latestTag(): String? = runCatching {
        val connection = URL(API).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 8000
            connection.readTimeout = 8000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "PathQuest")
            if (connection.responseCode != 200) return null
            val body = connection.inputStream.use { it.readBytes().decodeToString() }
            JSONObject(body).optString("tag_name").takeIf { it.matches(Regex("v?[0-9]+(\\.[0-9]+)*")) }
        } finally {
            connection.disconnect()
        }
    }.getOrNull()
}
