// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.app.ActivityManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.LocalActivity
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.alexschmitz222.pathquest.core.Gain
import io.github.alexschmitz222.pathquest.core.Measures
import io.github.alexschmitz222.pathquest.core.RoadKind
import java.io.Serializable
import kotlinx.coroutines.launch

/**
 * The pages of the settings in the order of the list, with the groups, names and texts of Plate Quest. A page with a [parent] is
 * opened from there instead of from the list.
 */
private enum class SettingsGroup(@param:StringRes val title: Int, @param:DrawableRes val icon: Int, val parent: SettingsGroup? = null) {
    LOOK(R.string.settings_look, R.drawable.ic_palette),
    COLLECTING(R.string.settings_collecting, R.drawable.ic_flag_outline),
    RECORDING(R.string.settings_recording, R.drawable.ic_record_circle_outline),
    ONLINE(R.string.settings_online, R.drawable.ic_map),
    EFFECTS(R.string.settings_effects, R.drawable.ic_bell_outline),
    ABOUT(R.string.settings_about, R.drawable.ic_information_outline),
    BACKUP(R.string.import_export, R.drawable.ic_export, ABOUT),
    AUTOMATIC(R.string.page_automatic, R.drawable.ic_history, RECORDING),
    LICENCES(R.string.licences, R.drawable.ic_scale_balance, ABOUT),
    CHANGELOG(R.string.changelog, R.drawable.ic_history, ABOUT),
    GALLERY(R.string.design_gallery, R.drawable.ic_palette_swatch, ABOUT),

    /** Without a [parent], but not in the list at the top: their rows stand in the sections below it. */
    HOW_TO(R.string.howto_title, R.drawable.ic_gesture_tap),
    CRASHES(R.string.crash_reports, R.drawable.ic_bug_outline),
}

private val belowTheList = setOf(SettingsGroup.HOW_TO, SettingsGroup.CRASHES)

/** The list of the groups, or the page that is open. */
@Composable
fun SettingsPage(onBack: () -> Unit) {
    var open by rememberSaveable { mutableStateOf<SettingsGroup?>(null) }
    val swipe = rememberBackSwipe(open != null) { open = open?.parent }
    AnimatedContent(open, swipe, transitionSpec = slideTransition(rememberMotion()) { it?.ordinal?.plus(1) ?: 0 }, label = "settings") { group ->
        val back = { if (group == null) onBack() else open = group.parent }
        // Lists of their own, so they cannot stand in the scrolling page of the others, and a page that other pages open too.
        if (group == SettingsGroup.CHANGELOG) ChangelogPage(back)
        else if (group == SettingsGroup.CRASHES) CrashReportsPage(back)
        else if (group == SettingsGroup.AUTOMATIC) AutomaticPage(back)
        else if (group == SettingsGroup.HOW_TO) HowTo(R.string.close, closesOnBack = false, back)
        else SubPage(stringResource(group?.title ?: R.string.page_settings), back) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                when (group) {
                    null -> {
                        val top = SettingsGroup.entries.filter { it.parent == null && it !in belowTheList }
                        for (entry in top) LinkRow(entry.icon, entry.title) { open = entry }
                        Help { open = SettingsGroup.HOW_TO }
                        Feedback()
                        LinkRow(SettingsGroup.CRASHES.icon, SettingsGroup.CRASHES.title) { open = SettingsGroup.CRASHES }
                        Resets()
                    }
                    SettingsGroup.LOOK -> LookSettings()
                    SettingsGroup.COLLECTING -> CollectingSettings()
                    SettingsGroup.RECORDING -> RecordingSettings { open = SettingsGroup.AUTOMATIC }
                    SettingsGroup.ONLINE -> OnlineSettings()
                    SettingsGroup.EFFECTS -> EffectSettings()
                    SettingsGroup.ABOUT -> {
                        val children = SettingsGroup.entries.filter { it.parent == SettingsGroup.ABOUT }
                        for (entry in children.filter { it != SettingsGroup.GALLERY || BuildConfig.DEBUG }) {
                            LinkRow(entry.icon, entry.title) { open = entry }
                        }
                        val context = LocalContext.current
                        LinkRow(R.drawable.ic_open_in_new, R.string.github_link) { context.openLink(UpdateCheck.REPO) }
                        AppVersion()
                    }
                    SettingsGroup.BACKUP -> BackupSettings()
                    SettingsGroup.LICENCES -> Licences()
                    SettingsGroup.CHANGELOG, SettingsGroup.CRASHES, SettingsGroup.AUTOMATIC, SettingsGroup.HOW_TO -> Unit
                    SettingsGroup.GALLERY -> if (BuildConfig.DEBUG) DesignGallery()
                }
            }
        }
    }
}

@Composable
private fun LookSettings() {
    ThemeChoice()
    DynamicColorsToggle()
    if (LocalContext.current.app.settings.game) RankIconToggle()
    SectionTitle(R.string.language_label)
    LanguageChoice()
}

@Composable
internal fun ThemeChoice() {
    val settings = LocalContext.current.app.settings
    ChoiceGroup(
        listOf(
            Choice(ThemeMode.SYSTEM, stringResource(R.string.theme_system), R.drawable.ic_theme_light_dark),
            Choice(ThemeMode.LIGHT, stringResource(R.string.theme_light), R.drawable.ic_white_balance_sunny),
            Choice(ThemeMode.DARK, stringResource(R.string.theme_dark), R.drawable.ic_weather_night),
        ),
        settings.theme, { settings.theme = it }, Modifier.fillMaxWidth().padding(vertical = Spacing.small),
    )
}

/** [compact] here and in the switches below: for the introduction, see [SettingToggle]. */
@Composable
internal fun DynamicColorsToggle(compact: Boolean = false) {
    val settings = LocalContext.current.app.settings
    val supported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    SettingToggle(
        R.drawable.ic_palette_swatch, R.string.dynamic_colors, settings.dynamicColors && supported, { settings.dynamicColors = it },
        short = if (supported) R.string.dynamic_colors_hint else R.string.dynamic_unsupported, enabled = supported, compact = compact,
    )
}

@Composable
internal fun RankIconToggle(compact: Boolean = false) {
    val settings = LocalContext.current.app.settings
    SettingToggle(
        R.drawable.ic_medal_outline, R.string.rank_icon, settings.rankIcon, { settings.rankIcon = it },
        R.string.rank_icon_short, R.string.rank_icon_hint, compact = compact,
    )
}

/** Changes the language of the app at once: the activity starts anew. */
@Composable
internal fun LanguageChoice() {
    val settings = LocalContext.current.app.settings
    val activity = LocalActivity.current
    ChoiceGroup(
        listOf(
            Choice(null, stringResource(R.string.language_system)),
            Choice("de", stringResource(R.string.language_de)),
            Choice("en", stringResource(R.string.language_en)),
        ),
        settings.language, { settings.language = it; activity?.recreate() }, Modifier.fillMaxWidth().padding(vertical = Spacing.small),
    )
}

@Composable
private fun CollectingSettings() {
    val settings = LocalContext.current.app.settings
    NextRecordingHint()
    SectionTitle(R.string.kinds_title)
    KindToggles()
    SettingToggle(
        R.drawable.ic_shield_check_outline, R.string.hardcore, settings.hardcore, { settings.hardcore = it },
        R.string.hardcore_short, R.string.hardcore_hint,
    )
    GameToggles()
}

/** Gamification and, only with it, the day streak. */
@Composable
internal fun GameToggles(compact: Boolean = false) {
    val app = LocalContext.current.app
    val settings = app.settings
    SettingToggle(
        R.drawable.ic_gamepad_variant_outline, R.string.gamification, settings.game,
        { on ->
            settings.game = on
            // Or it would come up when the game is switched on again.
            if (!on) app.news = null
        },
        R.string.gamification_short, R.string.gamification_hint, compact = compact,
    )
    Reveal(settings.game) {
        SettingToggle(
            R.drawable.ic_fire, R.string.day_streak, settings.streak, { settings.streak = it },
            R.string.day_streak_short, R.string.day_streak_hint, compact = compact,
        )
    }
}

/** Shown above what a running recording does not follow any more. */
@Composable
internal fun NextRecordingHint() {
    if (LocalContext.current.app.recording.active) InfoRow(R.drawable.ic_information_outline, stringResource(R.string.next_recording))
}

/** A kind that is to be switched off, with how much of it was collected. Serializable, so that the question outlives turning the device. */
private class CollectedKind(val kind: RoadKind, val meters: Double) : Serializable

/** One switch per kind of road; the last one stays on. */
@Composable
internal fun KindToggles(compact: Boolean = false) {
    val app = LocalContext.current.app
    val scope = rememberCoroutineScope()
    var asking by rememberSaveable { mutableStateOf<CollectedKind?>(null) }
    val chosen = app.settings.kinds
    for (kind in RoadKind.entries) {
        val last = chosen == setOf(kind)
        SettingToggle(
            kindIcon(kind), kindName(kind), kind in chosen,
            { wanted ->
                if (wanted) {
                    app.chooseKinds(app.settings.kinds + kind)
                } else {
                    scope.launch {
                        val meters = app.read(null) { app.collectedMeters(kind) } ?: return@launch
                        if (meters > 0) asking = CollectedKind(kind, meters) else app.chooseKinds(app.settings.kinds - kind)
                    }
                }
            },
            short = if (last) R.string.kinds_one else kindShort(kind),
            more = R.string.kind_rail_hint.takeIf { kind == RoadKind.RAIL }, enabled = !last, compact = compact,
        )
    }
    asking?.let { collected ->
        val kind = collected.kind
        fun off(delete: Boolean) {
            asking = null
            app.chooseKinds(app.settings.kinds - kind, delete = kind.takeIf { delete })
        }
        val length = Measures.length(collected.meters, LocalConfiguration.current.locales[0])
        KeepOrDeleteDialog(
            R.string.kind_off_title, stringResource(R.string.kind_off_text, stringResource(kindName(kind)), length),
            onKeep = { off(delete = false) }, onDelete = { off(delete = true) }, onCancel = { asking = null },
        )
    }
}

/** Reads files; [kind] must still be chosen. */
private fun PathQuestApp.collectedMeters(kind: RoadKind): Double =
    book.regions().sumOf { region -> book.lines(region).all.filter { it.kind == kind }.sumOf { it.meters() } }

/** Collects [kinds] from now on and, if asked, deletes what was collected of [delete]. */
private fun PathQuestApp.chooseKinds(kinds: Set<RoadKind>, delete: RoadKind? = null) {
    if (kinds.isEmpty()) return
    settings.kinds = kinds
    delete?.let(recording.onKindRemoved)
    scope.launch {
        celebrate(
            read(Gain()) {
                delete?.let(book::removeKind)
                book.settle()
            },
        )
    }
}

@DrawableRes
private fun kindIcon(kind: RoadKind): Int = when (kind) {
    RoadKind.STREET -> R.drawable.ic_road_variant
    RoadKind.TRACK -> R.drawable.ic_vector_line
    RoadKind.PATH -> R.drawable.ic_walk
    RoadKind.RAIL -> R.drawable.ic_train
}

@StringRes
private fun kindShort(kind: RoadKind): Int = when (kind) {
    RoadKind.STREET -> R.string.kind_street_short
    RoadKind.TRACK -> R.string.kind_track_short
    RoadKind.PATH -> R.string.kind_path_short
    RoadKind.RAIL -> R.string.kind_rail_short
}

/** Switching off something that has stored data: keep it, delete it, or leave the switch on. */
@Composable
internal fun KeepOrDeleteDialog(@StringRes title: Int, text: String, onKeep: () -> Unit, onDelete: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(title)) },
        text = { Text(text, Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = {
            TextButton(onDelete) { Text(stringResource(R.string.delete)) }
            TextButton(onKeep) { Text(stringResource(R.string.keep)) }
        },
        dismissButton = { TextButton(onCancel) { Text(stringResource(R.string.cancel)) } },
    )
}

/** A report starts on GitHub with the versions and the device filled in; the user sends it, or not. */
@Composable
private fun Feedback() {
    val context = LocalContext.current
    SectionTitle(R.string.feedback_section)
    FilledRow(
        Modifier.clickable(role = Role.Button) {
            val device = "Path Quest ${BuildConfig.VERSION_NAME}, Android ${Build.VERSION.RELEASE}, ${Build.MANUFACTURER} ${Build.MODEL}"
            context.openLink("${UpdateCheck.NEW_ISSUE}?body=${Uri.encode(device)}")
        },
    ) {
        ListItem(
            headlineContent = { Text(stringResource(R.string.report_problem)) },
            modifier = it,
            supportingContent = { Text(stringResource(R.string.report_problem_short)) },
            leadingContent = { SymbolIcon(R.drawable.ic_bug_outline, null) },
            colors = rowColors(),
        )
    }
}

/** The guide and the introduction once more. */
@Composable
private fun Help(onHowTo: () -> Unit) {
    val app = LocalContext.current.app
    SectionTitle(R.string.help_section)
    LinkRow(SettingsGroup.HOW_TO.icon, SettingsGroup.HOW_TO.title, onHowTo)
    val recording = app.recording.active
    PillButton(stringResource(R.string.repeat_welcome), app::showIntroAgain, icon = R.drawable.ic_refresh, enabled = !recording)
    // It would hide the recording until its end, and can switch off an automatic one.
    if (recording) InfoRow(R.drawable.ic_information_outline, stringResource(R.string.reset_blocked))
}

/** Back to the default settings, or to an app as just installed. */
@Composable
private fun Resets() {
    val app = LocalContext.current.app
    val activity = LocalActivity.current
    var settingsAsked by rememberSaveable { mutableStateOf(false) }
    var appAsked by rememberSaveable { mutableStateOf(false) }
    SectionTitle(R.string.reset_section)
    PillButton(stringResource(R.string.reset_settings), { settingsAsked = true }, icon = R.drawable.ic_cog_refresh_outline)
    val recording = app.recording.active
    PillButton(
        stringResource(R.string.reset_app), { appAsked = true }, kind = PillKind.Danger, icon = R.drawable.ic_delete_outline,
        enabled = !recording,
    )
    if (recording) InfoRow(R.drawable.ic_information_outline, stringResource(R.string.reset_blocked))
    if (settingsAsked) ConfirmDialog(
        R.string.reset_settings_title, R.string.reset_settings_text, R.string.reset_settings_confirm, { settingsAsked = false },
    ) {
        val language = app.settings.language
        app.resetSettings()
        if (app.settings.language != language) activity?.recreate()
    }
    if (appAsked) ConfirmDialog(R.string.reset_title, R.string.reset_text, R.string.reset_confirm, { appAsked = false }) {
        // An automatic recording may have started while the question was open.
        if (!app.recording.active) app.resetAll()
    }
}

private fun PathQuestApp.resetSettings() {
    settings.reset()
    saveTracks(false)
    // Ends the standby of automatic recording.
    RecordingService.refresh(this)
    chooseKinds(settings.kinds)
}

/** Android deletes all data and permissions and closes the app. */
private fun PathQuestApp.resetAll() {
    // These two live outside the data of the app and would stay.
    LauncherIcon.apply(this, null)
    settings.widgetLines = ""
    RankWidget.redraw(this)
    getSystemService(ActivityManager::class.java).clearApplicationUserData()
}

@Composable
private fun ConfirmDialog(
    @StringRes title: Int, @StringRes text: Int, @StringRes confirm: Int, onClose: () -> Unit, onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(title)) },
        text = { Text(stringResource(text), Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = {
            TextButton({
                onClose()
                onConfirm()
            }) { Text(stringResource(confirm)) }
        },
        dismissButton = { TextButton(onClose) { Text(stringResource(R.string.cancel)) } },
    )
}

/** What belongs to the game is shown only with it, and [CelebrationLayer] stays quiet without it too. */
@Composable
private fun EffectSettings() {
    val settings = LocalContext.current.app.settings
    if (settings.game) {
        SettingToggle(
            R.drawable.ic_party_popper, R.string.confetti, settings.confetti, { settings.confetti = it },
            R.string.confetti_short, R.string.confetti_hint,
        )
        SettingToggle(
            R.drawable.ic_music_note_outline, R.string.celebration_sound, settings.celebrationSound, { settings.celebrationSound = it },
            R.string.celebration_sound_short, R.string.celebration_sound_hint,
        )
    }
    SettingToggle(R.drawable.ic_vibrate, R.string.haptics, settings.haptics, { settings.haptics = it }, R.string.haptics_short, R.string.haptics_hint)
    if (settings.game) SettingToggle(
        R.drawable.ic_image_filter_hdr, R.string.surprise_sounds, settings.surpriseSounds, { settings.surpriseSounds = it },
        R.string.surprise_sounds_short, R.string.surprise_sounds_hint,
    )
}

private const val SECRET_TAPS = 5
private const val SECRET_PAUSE_MILLIS = 900L

/** The last row of the page about the app. Tapping it five times in a row lights up the roads. */
@Composable
private fun AppVersion() {
    val celebrations = LocalContext.current.app.celebrations
    val tick = rememberTick()
    ListItem(
        headlineContent = { Text(stringResource(R.string.app_name)) },
        // Not clickable: it stays a secret, and TalkBack announces no button without a visible effect.
        modifier = Modifier.pointerInput(Unit) {
            var taps = 0
            var last = 0L
            detectTapGestures {
                val now = SystemClock.uptimeMillis()
                taps = if (now - last <= SECRET_PAUSE_MILLIS) taps + 1 else 1
                last = now
                if (taps == SECRET_TAPS) {
                    taps = 0
                    tick()
                    celebrations.glow()
                }
            }
        },
        supportingContent = { Text(stringResource(R.string.version, BuildConfig.VERSION_NAME)) },
        leadingContent = { SymbolIcon(R.drawable.ic_information_outline, null) },
    )
}

/** A heading between the rows of a page. */
@Composable
fun SectionTitle(@StringRes title: Int) = SectionTitle(stringResource(title))

@Composable
fun SectionTitle(title: String) =
    Text(
        title, Modifier.padding(top = Spacing.small).semantics { heading() },
        style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
    )
