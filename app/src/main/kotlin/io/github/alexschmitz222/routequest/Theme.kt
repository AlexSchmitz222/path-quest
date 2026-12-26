// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

enum class ThemeMode(val key: String) {
    SYSTEM("system"), LIGHT("light"), DARK("dark");

    companion object {
        fun of(key: String): ThemeMode? = entries.firstOrNull { it.key == key }
    }
}

/** Palette derived from the logo colour #865E3C. */
private val LightColors = lightColorScheme(
    primary = Color(0xFF855426), onPrimary = Color(0xFFFFF7F4),
    primaryContainer = Color(0xFFFEBC85), onPrimaryContainer = Color(0xFF63370B),
    secondary = Color(0xFF745A44), onSecondary = Color(0xFFFFF7F4),
    secondaryContainer = Color(0xFFFFDCC2), onSecondaryContainer = Color(0xFF664D38),
    tertiary = Color(0xFF65612A), onTertiary = Color(0xFFFFFADA),
    tertiaryContainer = Color(0xFFFDF6B0), onTertiaryContainer = Color(0xFF615D27),
    error = Color(0xFFA73B21), onError = Color(0xFFFFF7F6),
    errorContainer = Color(0xFFFD795A), onErrorContainer = Color(0xFF6E1400),
    background = Color(0xFFFFF8F5), onBackground = Color(0xFF3C3026),
    surface = Color(0xFFFFF8F5), onSurface = Color(0xFF3C3026),
    surfaceVariant = Color(0xFFF4DFD0), onSurfaceVariant = Color(0xFF6B5C51),
    outline = Color(0xFF88786C), outlineVariant = Color(0xFFC1AEA1),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFFF1E8),
    surfaceContainer = Color(0xFFFDEBDF), surfaceContainerHigh = Color(0xFFF8E5D8),
    surfaceContainerHighest = Color(0xFFF4DFD0),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFF2BC90), onPrimary = Color(0xFF5C3816),
    primaryContainer = Color(0xFF714A27), onPrimaryContainer = Color(0xFFFFDDC4),
    secondary = Color(0xFFE3C0A5), onSecondary = Color(0xFF533B28),
    secondaryContainer = Color(0xFF4E3723), onSecondaryContainer = Color(0xFFDBB99F),
    tertiary = Color(0xFFFFFADF), onTertiary = Color(0xFF65612A),
    tertiaryContainer = Color(0xFFF4EEA8), onTertiaryContainer = Color(0xFF5C5823),
    error = Color(0xFFF97758), onError = Color(0xFF450900),
    errorContainer = Color(0xFF85230A), onErrorContainer = Color(0xFFFFC4B5),
    background = Color(0xFF130D09), onBackground = Color(0xFFF7E2D3),
    surface = Color(0xFF130D09), onSurface = Color(0xFFF7E2D3),
    surfaceVariant = Color(0xFF2F231A), onSurfaceVariant = Color(0xFFBAA89B),
    outline = Color(0xFF837267), outlineVariant = Color(0xFF53453B),
    surfaceContainerLowest = Color(0xFF000000), surfaceContainerLow = Color(0xFF19120C),
    surfaceContainer = Color(0xFF211811), surfaceContainerHigh = Color(0xFF271E16),
    surfaceContainerHighest = Color(0xFF2F231A),
)

private val RoundedShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun isDark(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

/** Light, dark or system theme; with [dynamic] the wallpaper colours on Android 12 and newer. */
@Composable
fun RouteQuestTheme(mode: ThemeMode, dynamic: Boolean, content: @Composable () -> Unit) {
    val dark = isDark(mode)
    val context = LocalContext.current
    val colors = when {
        dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colors, shapes = RoundedShapes, typography = HyphenatedTypography, content = content)
}

/**
 * Long German words (Fortbewegungsart, Baden-Württemberg) must break at a syllable, not after any letter,
 * when the font is large; the system's hyphenation does that for the app's language.
 */
private val HyphenatedTypography = androidx.compose.material3.Typography().run {
    fun androidx.compose.ui.text.TextStyle.hyphenated() = copy(
        hyphens = androidx.compose.ui.text.style.Hyphens.Auto,
        lineBreak = androidx.compose.ui.text.style.LineBreak.Paragraph,
    )
    copy(
        displayLarge = displayLarge.hyphenated(), displayMedium = displayMedium.hyphenated(), displaySmall = displaySmall.hyphenated(),
        headlineLarge = headlineLarge.hyphenated(), headlineMedium = headlineMedium.hyphenated(), headlineSmall = headlineSmall.hyphenated(),
        titleLarge = titleLarge.hyphenated(), titleMedium = titleMedium.hyphenated(), titleSmall = titleSmall.hyphenated(),
        bodyLarge = bodyLarge.hyphenated(), bodyMedium = bodyMedium.hyphenated(), bodySmall = bodySmall.hyphenated(),
        labelLarge = labelLarge.hyphenated(), labelMedium = labelMedium.hyphenated(), labelSmall = labelSmall.hyphenated(),
    )
}

/** The small symbol inside a button or chip (next to its text). */
val SmallIcon = 18.dp

/** The few distances of the app: between items in a group, between groups, and the outer margin of a page. */
object Spacing {
    val tiny = 4.dp
    val small = 8.dp
    val medium = 16.dp
    val large = 24.dp
}

/** The lines and areas of the map. Collected roads differ by width too, never by colour alone. */
object MapSizes {
    val missing = 1.dp
    val collected = 4.dp
    val outline = 1.dp
    val startedOutline = 1.5.dp
    val hatchGap = 8.dp
    val hatchLine = 1.5.dp
}
