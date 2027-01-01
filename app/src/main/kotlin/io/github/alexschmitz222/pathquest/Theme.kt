// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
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
    inverseSurface = Color(0xFF3C3026), inverseOnSurface = Color(0xFFFFF1E8), inversePrimary = Color(0xFFF2BC90),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFFF1E8),
    surfaceContainer = Color(0xFFFDEBDF), surfaceContainerHigh = Color(0xFFF8E5D8),
    surfaceContainerHighest = Color(0xFFF4DFD0),
)

/** The shared picture is always light, whatever the theme; its brown is R.color.ic_launcher_background. */
object ShareColours {
    val background = LightColors.surface.toArgb()
    val text = LightColors.onSurface.toArgb()
    val soft = LightColors.onSurfaceVariant.toArgb()
    val track = LightColors.surfaceVariant.toArgb()
}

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
    inverseSurface = Color(0xFFF7E2D3), inverseOnSurface = Color(0xFF3C3026), inversePrimary = Color(0xFF855426),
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
fun PathQuestTheme(mode: ThemeMode, dynamic: Boolean, content: @Composable () -> Unit) {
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

/** From this width of the window on, the tabs stand at its side: a phone held sideways, a tablet. */
val WideWidth = 600.dp

/** No page gets wider: longer lines are hard to read. Only the map fills the window. */
val PageWidth = 720.dp

/** The symbols and the dots of the introduction. */
object IntroSizes {
    val appIcon = 80.dp
    val circle = 72.dp
    val symbol = 36.dp
    val dot = 8.dp
    /** How much longer the dot of the open step is. */
    val dotStretch = 16.dp
}

/** The pictures of the guide [HowTo] and the hand in them. */
object HowToSizes {
    val width = 400.dp
    val height = 400.dp
    val border = 2.dp
    val hand = 56.dp
    /** How much larger the hand behind the hand is on each side, and the ring around a tap. */
    val outline = 3.dp
    val ring = 28.dp
}

/** What is missing in a nearly finished street. Fixed: the error colour is too close to the one of the collected roads. */
val ColorScheme.gap: Color get() = if (surface.luminance() < 0.5f) Color(0xFFFF5252) else Color(0xFFD50000)

/** The lines and areas of the map. Collected roads differ by width too, never by colour alone. */
object MapSizes {
    val missing = 1.dp
    val collected = 4.dp
    val outline = 1.dp
    val startedOutline = 1.5.dp
    val hatchGap = 8.dp
    val hatchLine = 1.5.dp
    val selected = 10.dp
    val gap = 4.dp
    val position = 8.dp
    val positionEdge = 3.dp
    val track = 4.dp
    /** How high the map of one stored track is. */
    val trackMap = 280.dp
}

/** The colours of the growing map by their names in rank_map.tsv: fixed, not taken from the system's colours. */
object MapColours {
    private val light = mapOf(
        "card" to Color(0xFFF4EAD9), "fold" to Color(0x0D000000),
        "water" to Color(0xFF8FC3DC), "shore" to Color(0xFFE9D29A),
        "field" to Color(0xFFDFD58F), "field2" to Color(0xFFC9D79A), "mown" to Color(0xFFE0F2B2),
        "tree" to Color(0xFF6F9B5A), "tree2" to Color(0xFF55824A),
        "wall" to Color(0xFFFFFDF8), "wall2" to Color(0xFFE2D2C2),
        "roof" to Color(0xFFC4553A), "roof2" to Color(0xFF9D3F2A),
        "rock" to Color(0xFFA99C94), "rock2" to Color(0xFF877B75),
        "snow" to Color(0xFFFFFFFF), "moon" to Color(0xFFF0B93A),
        "glow" to Color(0xFFFF9D2E), "rain" to Color(0xFF4A93BB),
    )
    private val dark = mapOf(
        "card" to Color(0xFF211B14), "fold" to Color(0x0DFFFFFF),
        "water" to Color(0xFF24505F), "shore" to Color(0xFF6A5937),
        "field" to Color(0xFF4A4526), "field2" to Color(0xFF38452A), "mown" to Color(0xFF546C3C),
        "tree" to Color(0xFF4C7446), "tree2" to Color(0xFF3A5C38),
        "wall" to Color(0xFFD8C7B6), "wall2" to Color(0xFFA08D7C),
        "roof" to Color(0xFFB5553C), "roof2" to Color(0xFF8A3C29),
        "rock" to Color(0xFF6E655F), "rock2" to Color(0xFF524A46),
        "snow" to Color(0xFFE6E1DC), "moon" to Color(0xFFFFD97A),
        "glow" to Color(0xFFFFF0C9), "rain" to Color(0xFF8FC3DC),
    )

    fun of(isDark: Boolean): Map<String, Color> = if (isDark) dark else light

    /** A fixed colour of the drawing, written as #rrggbb. */
    fun fixed(hex: String): Color = Color(0xFF000000 or hex.removePrefix("#").toLong(16))
}

/** The glowing roads: light in the night on dark ground, embers on paper on light ground. */
class GlowColours(
    val ground: Color, val groundAlpha: Float, val net: Color, val netAlpha: Float, val halo: Color,
    /** Width and opacity of the two halos around a lit road. */
    val halos: List<Pair<Dp, Float>>,
    val core: Color, val coreWidth: Dp,
    /** Only on light ground: the core behind the wave has this colour and stays opaque. */
    val after: Color?,
) {
    companion object {
        val netWidth = 1.8.dp
        private val light = GlowColours(
            Color(0xFFFFF8EC), 1f, Color(0xFFC9A888), 0.7f, Color(0xFFFF8A1F), listOf(14.dp to 0.14f, 7.dp to 0.38f),
            Color(0xFFC23C00), 2.6.dp, after = Color(0xFFFFB768),
        )
        private val dark = GlowColours(
            Color(0xFF130D09), 0.985f, Color(0xFF7A5636), 0.55f, Color(0xFFFF9D2E), listOf(12.dp to 0.10f, 6.dp to 0.25f),
            Color(0xFFFFE2B0), 2.4.dp, after = null,
        )

        fun of(isDark: Boolean) = if (isDark) dark else light
    }
}

/** The plaques of the sticker book. */
object StickerSizes {
    /** How wide a tile is at least, growing with the font size up to [MAX_CELL_SCALE]. */
    val cell = 104.dp
    const val MAX_CELL_SCALE = 1.5f
    val disc = 88.dp
    val tooth = 3.dp
    val faceInset = 7.dp
    val ringInset = 11.dp
    val ringLine = 1.dp
    val arc = 2.5.dp
    /** How far the outer symbols stand from the middle. */
    val spread = 30.dp

    /** One of [count] symbols. */
    fun symbol(count: Int): Dp = when (count) {
        1 -> 34.dp
        2 -> 26.dp
        3 -> 22.dp
        else -> 19.dp
    }
}

/** The highest sticker of a family is gold, whatever the colours of the system. */
object StickerColours {
    val goldRing = Color(0xFFE0A800)
    val goldFace = Color(0xFF5A4300)
}

/** How far a swipe of the secret code has to go at least. */
val SwipeMinimum = 80.dp

/** The dots of the ranks under the growing map. */
object RankSizes {
    /** So far beside a landmark a tap still means it: with both sides at least 48 dp. */
    val reach = 24.dp
    val dot = 26.dp
    val dotEdge = 2.dp
    val check = 16.dp
}
