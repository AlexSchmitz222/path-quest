// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import io.github.alexschmitz222.pathquest.core.Accuracy
import io.github.alexschmitz222.pathquest.core.AppLanguages
import io.github.alexschmitz222.pathquest.core.Movement
import io.github.alexschmitz222.pathquest.core.Ranks
import io.github.alexschmitz222.pathquest.core.RoadKind
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/**
 * All settings, readable from Compose (a change redraws) and stored at once. The names and values in quotes are stored on
 * phones: never change them. An unknown stored value counts as not set.
 */
class AppSettings(private val prefs: SharedPreferences) {
    /** Null follows the system. */
    var language: String? by stored("language", null, { it.takeIf(AppLanguages.SHIPPED::contains) }, { it ?: "system" })
    var theme: ThemeMode by stored("theme", ThemeMode.SYSTEM, ThemeMode::of, ThemeMode::key)
    var dynamicColors: Boolean by flag("dynamic_colors")

    /** What the user collects; never empty. */
    var kinds: Set<RoadKind> by stored(
        "kinds", RoadKind.entries.toSet(),
        { text -> text.split(',').mapNotNull(RoadKind::of).toSet().ifEmpty { null } },
        { kinds -> kinds.sorted().joinToString(",") { it.id } },
    )

    /** Districts and municipalities count as complete at 100 % only, instead of 95 %. */
    var hardcore: Boolean by flag("hardcore")
    var movement: Movement by stored("movement", Movement.CAR, Movement::of, Movement::id)
    var accuracy: Accuracy by stored("accuracy", Accuracy.DEFAULT, Accuracy::of, Accuracy::id)
    var saveTracks: Boolean by flag("save_tracks")

    /** Off until the user chooses it: it needs the location in the background. */
    var autoRecord: Boolean by flag("auto_record")

    /** The two switches that go online stay off until the introduction asked. */
    var onlineMap: Boolean by flag("online_map")
    var updateCheck: Boolean by flag("update_check")
    var introduced: Boolean by flag("introduced")

    /** Load road data by itself when waiting points need it. */
    var autoRoads: Boolean by flag("auto_roads")

    /** Notifications are asked for once, before the first recording. */
    var askedNotifications: Boolean by flag("asked_notifications")

    /** The host of the road data the user last agreed to; null is the one the app was built with. */
    var roadsHost: String? by stored("roads_host", null, { it.ifEmpty { null } }, { it.orEmpty() })

    /** Little extras, all on at first except the icon, which moves on some home screens. Sounds obey the silent mode. */
    var confetti: Boolean by flag("confetti", true)
    var celebrationSound: Boolean by flag("celebration_sound", true)
    // The stored key keeps its old name, so that the choice survives the update.
    var surpriseSounds: Boolean by flag("vehicle_sounds", true)
    var haptics: Boolean by flag("haptics", true)

    /** Ranks, stickers and the streak are hidden without [game]; they are still counted. */
    var game: Boolean by flag("game", true)
    var streak: Boolean by flag("streak", true)
    var rankIcon: Boolean by flag("rank_icon")

    /** The newest rank whose arrival the growing map has played. */
    var shownRank: Int by stored("shown_rank", 0, { text -> text.toIntOrNull()?.takeIf { it in Ranks.thresholds.indices } }, Int::toString)

    private fun flag(key: String, default: Boolean = false) = stored(key, default, String::toBooleanStrictOrNull, Boolean::toString)

    private fun <T> stored(key: String, default: T, read: (String) -> T?, write: (T) -> String) =
        object : ReadWriteProperty<Any?, T> {
            private var value by mutableStateOf(prefs.getString(key, null)?.let(read) ?: default)

            override fun getValue(thisRef: Any?, property: KProperty<*>): T = value

            override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
                this.value = value
                prefs.edit { putString(key, write(value)) }
            }
        }
}
