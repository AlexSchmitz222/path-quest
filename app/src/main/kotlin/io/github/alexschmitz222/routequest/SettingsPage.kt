// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest

import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics

/** Package 13 adds collecting, recording, online, data and info. */
@Composable
fun SettingsPage(onBack: () -> Unit) {
    val app = LocalContext.current.app
    val settings = app.settings
    val activity = LocalActivity.current
    SubPage(stringResource(R.string.page_settings), onBack) {
        SettingsGroup(R.string.settings_look) {
            ChoiceGroup(
                listOf(
                    Choice(ThemeMode.SYSTEM, stringResource(R.string.theme_system), R.drawable.ic_theme_light_dark),
                    Choice(ThemeMode.LIGHT, stringResource(R.string.theme_light), R.drawable.ic_white_balance_sunny),
                    Choice(ThemeMode.DARK, stringResource(R.string.theme_dark), R.drawable.ic_weather_night),
                ),
                settings.theme, { settings.theme = it },
            )
            ChoiceGroup(
                listOf(
                    Choice(null, stringResource(R.string.language_system)),
                    Choice("de", stringResource(R.string.language_de)),
                    Choice("en", stringResource(R.string.language_en)),
                ),
                settings.language, { settings.language = it; activity?.recreate() },
            )
            val supported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            SettingToggle(
                R.drawable.ic_palette, R.string.dynamic_colors, settings.dynamicColors && supported, { settings.dynamicColors = it },
                short = if (supported) R.string.dynamic_colors_short else R.string.dynamic_colors_unsupported, enabled = supported,
            )
        }
        SettingsGroup(R.string.settings_game) {
            SettingToggle(R.drawable.ic_trophy, R.string.game, settings.game, { settings.game = it; app.showRankIcon() }, more = R.string.game_more)
            Reveal(settings.game) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                    SettingToggle(R.drawable.ic_fire, R.string.streak, settings.streak, { settings.streak = it })
                    SettingToggle(
                        R.drawable.ic_medal_outline, R.string.rank_icon, settings.rankIcon, { settings.rankIcon = it; app.showRankIcon() },
                        short = R.string.rank_icon_short, more = R.string.rank_icon_more,
                    )
                }
            }
        }
        SettingsGroup(R.string.settings_effects) {
            SettingToggle(R.drawable.ic_party_popper, R.string.confetti, settings.confetti, { settings.confetti = it }, R.string.confetti_short)
            SettingToggle(
                R.drawable.ic_music_note_outline, R.string.celebration_sound, settings.celebrationSound, { settings.celebrationSound = it },
                R.string.celebration_sound_short,
            )
            SettingToggle(R.drawable.ic_car, R.string.vehicle_sounds, settings.vehicleSounds, { settings.vehicleSounds = it }, R.string.vehicle_sounds_short)
            SettingToggle(R.drawable.ic_vibrate, R.string.haptics, settings.haptics, { settings.haptics = it }, R.string.haptics_short)
        }
        if (BuildConfig.DEBUG) DesignGallery()
    }
}

/** A heading and its rows. */
@Composable
fun SettingsGroup(@StringRes title: Int, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.padding(top = Spacing.small), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        content()
    }
}
