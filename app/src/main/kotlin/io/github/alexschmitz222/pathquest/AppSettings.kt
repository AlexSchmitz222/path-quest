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
import io.github.alexschmitz222.pathquest.core.Readiness
import io.github.alexschmitz222.pathquest.core.SearchUse
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/**
 * All settings, readable from Compose (a change redraws) and stored at once. The names and values in quotes are stored on
 * phones: never change them. An unknown stored value counts as not set. [onChange] is told after every change, to ask [save].
 */
class AppSettings(private val prefs: SharedPreferences, private val onChange: () -> Unit) {
    /** Filled by every [stored] property that [reset] sets back, so it must stand before all of them. */
    private val resets = mutableListOf<() -> Unit>()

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

    /** Goes online, so it stays off until the user chooses it. */
    var onlineMap: Boolean by flag("online_map")

    /** What the user chose about looking for updates; null: nothing yet. */
    private var updateChoice: Boolean? by stored("update_check", null, String::toBooleanStrictOrNull, { it?.toString().orEmpty() })

    /** The introduction has shown the switch for updates. A reset must not turn on what was never shown. */
    var updateOffered: Boolean by flag("update_offered", reset = false)

    /** On by default, but only once the introduction has shown the switch: who skips it before is not asked for on GitHub. */
    var updateCheck: Boolean
        get() = updateChoice ?: updateOffered
        set(value) {
            updateChoice = value
        }

    /** What the introduction shows, which becomes [updateCheck] with [updateOffered]. */
    val updateProposal: Boolean get() = updateChoice ?: true

    /** Buttons to zoom the map; with TalkBack they are there anyway. */
    var zoomButtons: Boolean by flag("zoom_buttons")
    var introduced: Boolean by flag("introduced", reset = false)

    /** The guide "How to use the app" is still to be shown after the first introduction, also if the app is closed in between. */
    var howToPending: Boolean by flag("how_to_pending", reset = false)

    /** The version that was last on the screen: after an update the introduction shows what is new since then. */
    var lastVersion: String? by stored("last_version", null, { it.ifEmpty { null } }, { it.orEmpty() }, reset = false)

    /** Load road data by itself when waiting points need it. */
    var autoRoads: Boolean by flag("auto_roads")

    /** Notifications are asked for once, before the first recording. */
    var askedNotifications: Boolean by flag("asked_notifications", reset = false)

    /** Districts whose road data the user deleted: the app does not ask for them again. */
    var deletedRoads: Set<String> by stored(
        "deleted_roads", emptySet(), { it.split(',').toSet() - "" }, { it.sorted().joinToString(",") }, reset = false,
    )

    /** The map said once that road data for the collection is missing. */
    var roadsHinted: Boolean by flag("roads_hinted", reset = false)

    /** The host of the road data the user last agreed to; null is the one the app was built with. */
    var roadsHost: String? by stored("roads_host", null, { it.ifEmpty { null } }, { it.orEmpty() }, reset = false)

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
    var shownRank: Int by stored(
        "shown_rank", 0, { text -> text.toIntOrNull()?.takeIf { it in Ranks.thresholds.indices } }, Int::toString, reset = false,
    )

    /** The lines of the widget as it shows them, so that it never has to read the collection. */
    var widgetLines: String by stored("widget_lines", "", { it }, { it }, reset = false)

    /** The problem of automatic recording that a notification told of, until it is over: it must not tell of it again after a restart. */
    var toldProblem: Readiness? by stored(
        "told_problem", null, { text -> Readiness.entries.find { it.name == text } }, { it?.name.orEmpty() }, reset = false,
    )

    /** How much automatic recording searched today and yesterday, for the pages only. */
    var searchUse: SearchUse by stored("search_use", SearchUse(), SearchUse::of, SearchUse::text, reset = false)

    /** All settings back to their defaults, but not what the app only remembers, such as that the introduction was seen. */
    fun reset() {
        resets.forEach { it() }
        onChange()
    }

    /**
     * Whether everything is on the storage; what is not is tried again. Blocks. Without asking nobody would know that the storage
     * is full, and after the next start the old values would be back.
     */
    fun save(): Boolean = prefs.edit().commit()

    private fun flag(key: String, default: Boolean = false, reset: Boolean = true) =
        stored(key, default, String::toBooleanStrictOrNull, Boolean::toString, reset)

    private fun <T> stored(key: String, default: T, read: (String) -> T?, write: (T) -> String, reset: Boolean = true) =
        object : ReadWriteProperty<Any?, T> {
            private var value by mutableStateOf(prefs.getString(key, null)?.let(read) ?: default)

            init {
                if (reset) {
                    resets += {
                        value = default
                        prefs.edit { remove(key) }
                    }
                }
            }

            override fun getValue(thisRef: Any?, property: KProperty<*>): T = value

            override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
                this.value = value
                prefs.edit { putString(key, write(value)) }
                onChange()
            }
        }
}
