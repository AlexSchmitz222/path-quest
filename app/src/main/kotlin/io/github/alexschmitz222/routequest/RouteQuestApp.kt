// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest

import android.app.Application
import android.content.Context
import io.github.alexschmitz222.routequest.core.Districts
import kotlinx.io.files.Path
import org.maplibre.compose.map.DefaultMapRuntime
import org.maplibre.compose.util.ExperimentalMaplibreComposeApi

/** Holds what the pages and the recording service share. */
class RouteQuestApp : Application() {
    val settings by lazy { AppSettings(getSharedPreferences("settings", MODE_PRIVATE)) }

    /** Takes a moment to read: first use it off the main thread. */
    val districts by lazy { Districts.parse(assets.open("districts.json").bufferedReader().use { it.readText() }) }

    val celebrations = Celebrations()

    /** Package 12 passes the real rank; until then everyone is at the start. */
    fun showRankIcon(rank: Int = 0) = LauncherIcon.apply(this, rank.takeIf { settings.game && settings.rankIcon })

    @OptIn(ExperimentalMaplibreComposeApi::class)
    override fun onCreate() {
        super.onCreate()
        // Map tiles on the storage would tell which places were looked at. There is no switch for it, but MapLibre keeps the
        // tiles in memory when it cannot open the file, so it gets one that cannot exist (and logs a warning once).
        DefaultMapRuntime.configure { cacheFile = Path("/dev/null/tiles.db") }
    }
}

val Context.app: RouteQuestApp get() = applicationContext as RouteQuestApp
