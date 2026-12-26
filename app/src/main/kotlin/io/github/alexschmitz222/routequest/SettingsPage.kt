// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest

import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics

/**
 * The pages of the settings in the order of the list, with the groups, names and texts of Plate Quest. A page with a [parent] is
 * opened from there instead of from the list. Package 13 adds recording and online and the other pages below [ABOUT].
 */
private enum class SettingsGroup(@param:StringRes val title: Int, @param:DrawableRes val icon: Int, val parent: SettingsGroup? = null) {
    LOOK(R.string.settings_look, R.drawable.ic_palette),
    COLLECTING(R.string.settings_collecting, R.drawable.ic_flag_outline),
    EFFECTS(R.string.settings_effects, R.drawable.ic_bell_outline),
    ABOUT(R.string.settings_about, R.drawable.ic_information_outline),
    GALLERY(R.string.design_gallery, R.drawable.ic_palette_swatch, ABOUT),
}

/** The list of the groups, or the page that is open. */
@Composable
fun SettingsPage(onBack: () -> Unit) {
    var open by rememberSaveable { mutableStateOf<SettingsGroup?>(null) }
    BackHandler(open != null) { open = open?.parent }
    AnimatedContent(open, transitionSpec = slideTransition(rememberMotion()) { it?.ordinal?.plus(1) ?: 0 }, label = "settings") { group ->
        SubPage(stringResource(group?.title ?: R.string.page_settings), { if (group == null) onBack() else open = group.parent }) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                when (group) {
                    null -> for (entry in SettingsGroup.entries.filter { it.parent == null }) LinkRow(entry.icon, entry.title) { open = entry }
                    SettingsGroup.LOOK -> LookSettings()
                    SettingsGroup.COLLECTING -> CollectingSettings()
                    SettingsGroup.EFFECTS -> EffectSettings()
                    SettingsGroup.ABOUT -> {
                        if (BuildConfig.DEBUG) LinkRow(SettingsGroup.GALLERY.icon, SettingsGroup.GALLERY.title) { open = SettingsGroup.GALLERY }
                        AppVersion()
                    }
                    SettingsGroup.GALLERY -> DesignGallery()
                }
            }
        }
    }
}

@Composable
private fun LookSettings() {
    val app = LocalContext.current.app
    val settings = app.settings
    val activity = LocalActivity.current
    val choice = Modifier.fillMaxWidth().padding(vertical = Spacing.small)
    ChoiceGroup(
        listOf(
            Choice(ThemeMode.SYSTEM, stringResource(R.string.theme_system), R.drawable.ic_theme_light_dark),
            Choice(ThemeMode.LIGHT, stringResource(R.string.theme_light), R.drawable.ic_white_balance_sunny),
            Choice(ThemeMode.DARK, stringResource(R.string.theme_dark), R.drawable.ic_weather_night),
        ),
        settings.theme, { settings.theme = it }, choice,
    )
    val supported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    SettingToggle(
        R.drawable.ic_palette_swatch, R.string.dynamic_colors, settings.dynamicColors && supported, { settings.dynamicColors = it },
        short = if (supported) R.string.dynamic_colors_hint else R.string.dynamic_unsupported, enabled = supported,
    )
    if (settings.game) SettingToggle(
        R.drawable.ic_medal_outline, R.string.rank_icon, settings.rankIcon, { settings.rankIcon = it; app.showRankIcon() },
        R.string.rank_icon_short, R.string.rank_icon_hint,
    )
    SectionTitle(R.string.language_label)
    ChoiceGroup(
        listOf(
            Choice(null, stringResource(R.string.language_system)),
            Choice("de", stringResource(R.string.language_de)),
            Choice("en", stringResource(R.string.language_en)),
        ),
        settings.language, { settings.language = it; activity?.recreate() }, choice,
    )
}

@Composable
private fun CollectingSettings() {
    val app = LocalContext.current.app
    val settings = app.settings
    SettingToggle(
        R.drawable.ic_gamepad_variant_outline, R.string.gamification, settings.game, { settings.game = it; app.showRankIcon() },
        R.string.gamification_short, R.string.gamification_hint,
    )
    Reveal(settings.game) {
        SettingToggle(R.drawable.ic_fire, R.string.day_streak, settings.streak, { settings.streak = it }, R.string.day_streak_short, R.string.day_streak_hint)
    }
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
