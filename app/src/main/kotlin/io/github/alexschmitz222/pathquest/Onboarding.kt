// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.icu.text.ListFormatter
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.alexschmitz222.pathquest.core.ChangelogRelease
import io.github.alexschmitz222.pathquest.core.Intro
import io.github.alexschmitz222.pathquest.core.Introduction
import io.github.alexschmitz222.pathquest.core.IntroStep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs

/**
 * The first start in small steps, one decision on each page, and after an update only what is new. Swiping and the buttons
 * both move between the steps. Nothing that goes online is on before its step was shown, and "Skip" before it leaves it off.
 */
@Composable
internal fun Onboarding(intro: Intro) {
    val context = LocalContext.current
    val app = context.app
    // Found out once when it opens, so that the step does not vanish after an import.
    var nothingCollected by rememberSaveable { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(Unit) {
        if (nothingCollected == null) {
            nothingCollected = app.read(false) { app.book.overview().let { it.meters == 0.0 && it.totals.recordings == 0 } }
        }
    }
    val sensor = remember { context.hasMotionSensor() }
    // Until it is known, the first start is taken for a new one: the number of steps must not change while TalkBack reads it.
    val steps = Introduction.steps(intro, sensor, nothingCollected ?: (intro == Intro.First))
    val pager = rememberPagerState { steps.size }
    val scope = rememberCoroutineScope()
    val page = pager.currentPage.coerceAtMost(steps.lastIndex)
    val step = steps[page]
    val last = page == steps.lastIndex
    LaunchedEffect(step) { CrashLog.mark("introduction ${step.name}") }

    // Proposals only: stored when the user goes on from their step.
    var auto by rememberSaveable { mutableStateOf(intro == Intro.First || app.settings.autoRecord) }
    var roads by rememberSaveable { mutableStateOf(intro == Intro.First || app.settings.autoRoads) }

    fun go(to: Int) {
        scope.launch { pager.animateScrollToPage(to) }
    }

    fun finish(celebrate: Boolean = false) {
        app.endIntro()
        if (celebrate) app.celebrations.small()
    }

    fun after(from: Int) = if (from >= steps.lastIndex) finish(celebrate = true) else go(from + 1)

    val askAuto = rememberAutoRequest { allowed ->
        if (allowed) {
            app.settings.autoRecord = true
            RecordingService.refresh(context)
        }
        // A no goes on too.
        after(steps.indexOf(IntroStep.AUTO))
    }

    fun next() {
        when {
            step == IntroStep.AUTO && auto -> askAuto()
            step == IntroStep.AUTO -> {
                app.settings.autoRecord = false
                RecordingService.refresh(context)
                after(page)
            }
            else -> {
                if (step == IntroStep.ROADS) app.settings.autoRoads = roads
                after(page)
            }
        }
    }

    // Swiping past the road data stores the proposal as the button does; automatic recording needs the button. Looking for
    // updates is on by default from the moment its step is on the screen.
    var settled by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(pager.settledPage) {
        val roadsAt = steps.indexOf(IntroStep.ROADS)
        if (roadsAt >= 0 && settled <= roadsAt && pager.settledPage > roadsAt) app.settings.autoRoads = roads
        val updatesAt = steps.indexOf(IntroStep.UPDATES)
        if (updatesAt >= 0 && pager.settledPage >= updatesAt) app.settings.updateOffered = true
        settled = pager.settledPage
    }

    // Back on the first page of the first start closes the app.
    BackHandler(page > 0 || intro != Intro.First) { if (page > 0) go(page - 1) else finish() }

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding()) {
            Row(
                Modifier.pageWidth().heightIn(min = 56.dp).padding(horizontal = Spacing.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.weight(1f))
                if (!last) PillButton(stringResource(R.string.onboarding_skip), { finish() }, Modifier)
            }
            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.Top) { index ->
                val shown = steps[index]
                StepPage(
                    shown, intro,
                    auto = auto, onAuto = { auto = it }, roads = roads, onRoads = { roads = it },
                    steps = steps, onJump = { target -> go(steps.indexOf(target)) },
                )
            }
            StepDots(
                { pager.currentPage + pager.currentPageOffsetFraction }, steps.size,
                stringResource(R.string.onboarding_step, page + 1, steps.size, stepTitle(step)),
                Modifier.align(Alignment.CenterHorizontally).padding(top = Spacing.medium),
            )
            Row(Modifier.pageWidth().padding(Spacing.medium), verticalAlignment = Alignment.CenterVertically) {
                if (page > 0) PillButton(stringResource(R.string.back), { go(page - 1) }, Modifier)
                Spacer(Modifier.weight(1f))
                PillButton(
                    stringResource(if (last) R.string.welcome_start else R.string.onboarding_next), ::next, Modifier, PillKind.Primary,
                )
            }
        }
    }
}

@Composable
private fun stepTitle(step: IntroStep): String = if (step == IntroStep.UPDATED) {
    stringResource(R.string.onboarding_update_title, BuildConfig.VERSION_NAME)
} else {
    stringResource(
        when (step) {
            IntroStep.UPDATED -> R.string.onboarding_update_title
            IntroStep.WELCOME -> R.string.welcome_title
            IntroStep.KINDS -> R.string.kinds_title
            IntroStep.LOCATION -> R.string.onboarding_location_title
            IntroStep.AUTO -> R.string.onboarding_auto_title
            IntroStep.ROADS -> R.string.onboarding_roads_title
            IntroStep.MAPS -> R.string.onboarding_maps_title
            IntroStep.UPDATES -> R.string.onboarding_updates_title
            IntroStep.LOOK -> R.string.onboarding_look_title
            IntroStep.PLAY -> R.string.onboarding_play_title
            IntroStep.IMPORT -> R.string.onboarding_import_title
            IntroStep.TIPS -> R.string.onboarding_tips_title
            IntroStep.DONE -> R.string.onboarding_done_title
        },
    )
}

@Composable
private fun StepPage(
    step: IntroStep,
    intro: Intro,
    auto: Boolean,
    onAuto: (Boolean) -> Unit,
    roads: Boolean,
    onRoads: (Boolean) -> Unit,
    steps: List<IntroStep>,
    onJump: (IntroStep) -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).pageWidth().padding(horizontal = Spacing.medium, vertical = Spacing.small),
        verticalArrangement = Arrangement.spacedBy(Spacing.medium),
    ) {
        StepIcon(step)
        if (intro is Intro.Update && step != IntroStep.UPDATED) {
            Text(stringResource(R.string.onboarding_new), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        val title = stepTitle(step)
        // A headline wraps between words, not inside "Wege-atlas".
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall.copy(hyphens = Hyphens.None))
        when (step) {
            IntroStep.UPDATED -> News((intro as? Intro.Update)?.since)
            IntroStep.WELCOME -> {
                Body(R.string.welcome_text)
                Body(R.string.onboarding_welcome_privacy)
                SectionTitle(R.string.language_label)
                LanguageChoice()
            }
            IntroStep.KINDS -> {
                Body(R.string.onboarding_kinds_text)
                Toggles { KindToggles(compact = true) }
                Body(R.string.onboarding_kinds_size)
            }
            IntroStep.LOCATION -> Location(title)
            IntroStep.AUTO -> {
                Body(R.string.onboarding_auto_text)
                Toggles { SettingToggle(R.drawable.ic_record_circle_outline, R.string.auto_record, auto, onAuto, compact = true) }
            }
            IntroStep.ROADS -> {
                Body(R.string.onboarding_roads_text)
                Toggles { SettingToggle(R.drawable.ic_download, R.string.auto_roads, roads, onRoads, compact = true) }
            }
            IntroStep.MAPS -> {
                Body(R.string.onboarding_maps_text)
                InfoLink(title, stringResource(R.string.onboarding_maps_details))
                Toggles { OnlineMapToggle(compact = true) }
            }
            IntroStep.UPDATES -> {
                Body(R.string.onboarding_updates_text)
                InfoLink(title, stringResource(R.string.onboarding_updates_details))
                Toggles { UpdateToggle(compact = true, checked = AppSettings::updateProposal) }
            }
            IntroStep.LOOK -> {
                Body(R.string.onboarding_look_text)
                ThemeChoice()
                Toggles { DynamicColorsToggle(compact = true) }
            }
            IntroStep.PLAY -> {
                Body(R.string.onboarding_play_text)
                val settings = LocalContext.current.app.settings
                Toggles {
                    GameToggles(compact = true)
                    if (settings.game) RankIconToggle(compact = true)
                }
            }
            IntroStep.IMPORT -> {
                Body(R.string.onboarding_import_text)
                ImportCard()
                GpxImportCard(primary = false)
            }
            IntroStep.TIPS -> {
                Tip(R.drawable.ic_record_circle_outline, stringResource(R.string.tip_shortcut, stringResource(R.string.shortcut_record_short)))
                Tip(R.drawable.ic_train, stringResource(R.string.tip_train))
                Tip(R.drawable.ic_export, stringResource(R.string.tip_backup))
                Tip(R.drawable.ic_cog, stringResource(R.string.tip_settings))
            }
            IntroStep.DONE -> {
                Body(R.string.onboarding_done_text)
                Summary(steps, onJump)
            }
        }
    }
}

/** The releases since [since], with the blocks of the page "What's new". */
@Composable
private fun News(since: String?) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val releases by produceState(emptyList<ChangelogRelease>(), since, locale) {
        value = withContext(Dispatchers.IO) { since?.let { Introduction.news(context.releases(locale), it) }.orEmpty() }
    }
    Body(R.string.onboarding_update_text)
    for (release in releases) Release(release, locale)
}

/** What is recorded, and the question of Android for the location. A no is fine: the first recording asks again. */
@Composable
private fun Location(title: String) {
    val context = LocalContext.current
    var access by remember { mutableStateOf(context.locationAccess()) }
    var refused by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        access = context.locationAccess()
        onPauseOrDispose {}
    }
    val ask = rememberLocationRequest {
        access = it
        refused = it != LocationAccess.PRECISE && context.neverAsksAgain(android.Manifest.permission.ACCESS_FINE_LOCATION)
    }
    Body(R.string.onboarding_location_text)
    InfoLink(title, stringResource(R.string.onboarding_location_details))
    if (access == LocationAccess.PRECISE) {
        InfoRow(R.drawable.ic_check_circle, stringResource(R.string.onboarding_location_ok))
    } else {
        PillButton(stringResource(R.string.onboarding_location_allow), ask, icon = R.drawable.ic_crosshairs_gps)
    }
    // Else the button would do nothing any more.
    if (refused) LocationDialog(off = false) { refused = false }
}

private class SummaryRow(@param:DrawableRes val icon: Int, val step: IntroStep, val text: String)

/** What was chosen in the steps, in plain sentences, to check it once more before starting. */
@Composable
private fun Summary(steps: List<IntroStep>, jump: (IntroStep) -> Unit) {
    val context = LocalContext.current
    val settings = context.app.settings
    var access by remember { mutableStateOf(context.locationAccess()) }
    LifecycleResumeEffect(Unit) {
        access = context.locationAccess()
        onPauseOrDispose {}
    }
    val resources = LocalResources.current
    val locale: Locale = LocalConfiguration.current.locales[0]
    val kinds = ListFormatter.getInstance(locale).format(settings.kinds.sorted().map { resources.getString(kindName(it)) })
    val look = stringResource(
        when (settings.theme) {
            ThemeMode.SYSTEM -> R.string.sum_look_system
            ThemeMode.LIGHT -> R.string.sum_look_light
            ThemeMode.DARK -> R.string.sum_look_dark
        },
    )
    val dynamic = if (settings.dynamicColors) "\n" + stringResource(R.string.sum_dynamic_on) else ""

    @Composable
    fun row(icon: Int, step: IntroStep, @StringRes text: Int) = SummaryRow(icon, step, stringResource(text))

    val rows = buildList {
        val language = when (settings.language) {
            "de" -> R.string.sum_lang_de
            "en" -> R.string.sum_lang_en
            else -> R.string.sum_lang_system
        }
        add(row(R.drawable.ic_translate, IntroStep.WELCOME, language))
        add(SummaryRow(R.drawable.ic_road_variant, IntroStep.KINDS, stringResource(R.string.sum_kinds, kinds)))
        val located = if (access == LocationAccess.PRECISE) R.string.sum_location_on else R.string.sum_location_off
        add(row(R.drawable.ic_crosshairs_gps, IntroStep.LOCATION, located))
        add(row(R.drawable.ic_record_circle_outline, IntroStep.AUTO, if (settings.autoRecord) R.string.sum_auto_on else R.string.sum_auto_off))
        add(row(R.drawable.ic_download, IntroStep.ROADS, if (settings.autoRoads) R.string.sum_roads_on else R.string.sum_roads_off))
        add(row(R.drawable.ic_map, IntroStep.MAPS, if (settings.onlineMap) R.string.sum_maps_on else R.string.sum_maps_off))
        add(row(R.drawable.ic_update, IntroStep.UPDATES, if (settings.updateCheck) R.string.sum_updates_on else R.string.sum_updates_off))
        add(SummaryRow(R.drawable.ic_palette, IntroStep.LOOK, look + dynamic))
        if (!settings.game) {
            add(row(R.drawable.ic_gamepad_variant_outline, IntroStep.PLAY, R.string.sum_game_off))
        } else {
            add(row(R.drawable.ic_fire, IntroStep.PLAY, if (settings.streak) R.string.sum_streak_on else R.string.sum_streak_off))
            add(row(R.drawable.ic_medal_outline, IntroStep.PLAY, if (settings.rankIcon) R.string.sum_rankicon_on else R.string.sum_rankicon_off))
        }
    }.filter { it.step in steps }

    SectionTitle(R.string.onboarding_summary)
    // Each row leads back to its step, to change the choice.
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        for (row in rows) FilledRow(Modifier.clickable(onClickLabel = stringResource(R.string.sum_change), role = Role.Button) { jump(row.step) }) {
            Row(
                it.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = Spacing.medium, vertical = Spacing.small),
                horizontalArrangement = Arrangement.spacedBy(Spacing.medium), verticalAlignment = Alignment.CenterVertically,
            ) {
                SymbolIcon(row.icon, null, tint = MaterialTheme.colorScheme.primary)
                Box(Modifier.weight(1f)) { Marked(row.text) }
                SymbolIcon(R.drawable.ic_chevron_right, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** A sentence with its «marked» words in bold and the primary colour, so that colour is not the only cue. */
@Composable
private fun Marked(text: String) {
    val primary = MaterialTheme.colorScheme.primary
    val marked = buildAnnotatedString {
        for (part in Regex("«([^»]*)»|[^«]+").findAll(text)) {
            val word = part.groups[1]?.value
            if (word == null) append(part.value) else withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = primary)) { append(word) }
        }
    }
    Text(marked, style = MaterialTheme.typography.bodyMedium)
}

/** The step's symbol in a round tile; the greeting steps show the app's own icon. */
@Composable
private fun StepIcon(step: IntroStep) {
    val icon = when (step) {
        IntroStep.UPDATED, IntroStep.WELCOME -> {
            Image(
                painterResource(R.drawable.ic_launcher_foreground), null,
                Modifier.size(IntroSizes.appIcon).background(colorResource(R.color.ic_launcher_background), CircleShape),
            )
            return
        }
        IntroStep.KINDS -> R.drawable.ic_road_variant
        IntroStep.LOCATION -> R.drawable.ic_crosshairs_gps
        IntroStep.AUTO -> R.drawable.ic_record_circle_outline
        IntroStep.ROADS -> R.drawable.ic_download
        IntroStep.MAPS -> R.drawable.ic_map
        IntroStep.UPDATES -> R.drawable.ic_update
        IntroStep.LOOK -> R.drawable.ic_palette
        IntroStep.PLAY -> R.drawable.ic_gamepad_variant_outline
        IntroStep.IMPORT -> R.drawable.ic_import
        IntroStep.TIPS -> R.drawable.ic_information_outline
        IntroStep.DONE -> R.drawable.ic_flag_outline
    }
    Box(
        Modifier.size(IntroSizes.circle).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        SymbolIcon(icon, null, size = IntroSizes.symbol, tint = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

/** The switches of a step on one card. */
@Composable
private fun Toggles(content: @Composable () -> Unit) = AppCard(Modifier.fillMaxWidth()) { content() }

@Composable
private fun Body(@StringRes text: Int) = Text(stringResource(text), style = MaterialTheme.typography.bodyLarge)

@Composable
private fun Tip(@DrawableRes icon: Int, text: String) = Row(horizontalArrangement = Arrangement.spacedBy(Spacing.medium)) {
    SymbolIcon(icon, null, tint = MaterialTheme.colorScheme.primary)
    Text(text, style = MaterialTheme.typography.bodyMedium)
}

/** Where in the steps we are: dots for the eye, "Step 2 of 13: …" for screen readers, read out on each change. */
@Composable
private fun StepDots(position: () -> Float, count: Int, label: String, modifier: Modifier) {
    Row(
        modifier.clearAndSetSemantics {
            contentDescription = label
            liveRegion = LiveRegionMode.Polite
        },
        horizontalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        repeat(count) { i ->
            // The dot grows with the swipe itself, not on a timer of its own.
            val near = (1f - abs(i - position())).coerceIn(0f, 1f)
            Box(
                Modifier.height(IntroSizes.dot).width(IntroSizes.dot + IntroSizes.dotStretch * near).background(
                    lerp(MaterialTheme.colorScheme.outlineVariant, MaterialTheme.colorScheme.primary, near), CircleShape,
                ),
            )
        }
    }
}
