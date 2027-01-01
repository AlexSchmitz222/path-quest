// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.Hyphens
import io.github.alexschmitz222.pathquest.core.AreaSum
import io.github.alexschmitz222.pathquest.core.HowToStep
import io.github.alexschmitz222.pathquest.core.Introduction
import io.github.alexschmitz222.pathquest.core.Measures
import io.github.alexschmitz222.pathquest.core.Movement
import io.github.alexschmitz222.pathquest.core.Overview
import io.github.alexschmitz222.pathquest.core.Totals
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What the small app in the picture shows, with the tab it belongs to. */
private enum class View(val tab: Page) {
    MAP(Page.MAP), START(Page.RECORD), RUNNING(Page.RECORD), SUMMARY(Page.RECORD), PROGRESS(Page.PROGRESS)
}

/** One moment of it. [travelled]: the journey is made. [lower]: the page is scrolled to its end. */
private data class Scene(
    val view: View, val movement: Movement = Movement.BIKE, val travelled: Boolean = false, val automatic: Boolean = false,
    val lower: Boolean = false,
)

/** The finger taps between the first scene of a step and the second. */
private fun scenes(step: HowToStep): List<Scene> = when (step) {
    HowToStep.OPEN -> listOf(Scene(View.MAP), Scene(View.START, Movement.CAR))
    HowToStep.MOVEMENT -> listOf(Scene(View.START, Movement.CAR), Scene(View.START))
    HowToStep.START -> listOf(Scene(View.START, lower = true), Scene(View.RUNNING), Scene(View.RUNNING, travelled = true))
    HowToStep.STOP -> listOf(Scene(View.RUNNING, travelled = true), Scene(View.SUMMARY))
    HowToStep.MAP -> listOf(Scene(View.SUMMARY), Scene(View.MAP, travelled = true))
    HowToStep.PROGRESS -> listOf(Scene(View.MAP, travelled = true), Scene(View.PROGRESS))
    HowToStep.AUTO -> listOf(Scene(View.START, lower = true), Scene(View.START, automatic = true, lower = true))
}

// The journey in the pictures.
private const val SAMPLE_METERS = 3200.0
private const val SAMPLE_MILLIS = 12 * 60_000L
private const val SAMPLE_SPEED = SAMPLE_METERS / (SAMPLE_MILLIS / 1000)

/**
 * The guide "How to use the app": the few things everybody needs, one on each page, in plain words, with a picture in which a finger
 * does it. It comes once after the first introduction and is a page of the settings. [done] is the button on the last page.
 */
@Composable
internal fun HowTo(@StringRes done: Int, closesOnBack: Boolean, onEnd: () -> Unit) {
    val context = LocalContext.current
    val steps = remember { Introduction.howTo(context.hasMotionSensor(), context.app.settings.autoRecord) }
    val pager = rememberPagerState { steps.size }
    val scope = rememberCoroutineScope()
    LaunchedEffect(pager.currentPage) { CrashLog.mark("guide ${steps[pager.currentPage].name}") }
    StepPager(
        pager, { stringResource(title(steps[it])) }, done, closesOnBack,
        onNext = {
            val next = pager.currentPage + 1
            if (next < steps.size) scope.launch { pager.animateScrollToPage(next) } else onEnd()
        },
        onSkip = onEnd,
    ) { index ->
        val step = steps[index]
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).pageWidth().padding(horizontal = Spacing.medium, vertical = Spacing.small),
            verticalArrangement = Arrangement.spacedBy(Spacing.medium),
        ) {
            Text(stringResource(R.string.howto_title), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(
                stringResource(title(step)), Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall.copy(hyphens = Hyphens.None),
            )
            Text(instruction(step), style = MaterialTheme.typography.bodyLarge)
            HowToPicture(step, playing = index == pager.settledPage, Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

@StringRes
private fun title(step: HowToStep): Int = when (step) {
    HowToStep.OPEN -> R.string.howto_open_title
    HowToStep.MOVEMENT -> R.string.howto_movement_title
    HowToStep.START -> R.string.howto_start_title
    HowToStep.STOP -> R.string.howto_stop_title
    HowToStep.MAP -> R.string.howto_map_title
    HowToStep.PROGRESS -> R.string.howto_progress_title
    HowToStep.AUTO -> R.string.howto_auto_title
}

/** What is tapped in a step, by the name it has in the app. */
@Composable
private fun target(step: HowToStep): String = stringResource(
    when (step) {
        HowToStep.OPEN -> R.string.page_record
        HowToStep.MOVEMENT -> R.string.movement_bike
        HowToStep.START -> R.string.record_start
        HowToStep.STOP -> R.string.recording_stop
        HowToStep.MAP -> R.string.summary_map
        HowToStep.PROGRESS -> R.string.page_progress
        HowToStep.AUTO -> R.string.auto_record
    },
)

@Composable
private fun instruction(step: HowToStep): String = stringResource(
    when (step) {
        HowToStep.OPEN -> R.string.howto_open_text
        HowToStep.MOVEMENT -> R.string.howto_movement_text
        HowToStep.START -> R.string.howto_start_text
        HowToStep.STOP -> R.string.howto_stop_text
        HowToStep.MAP -> R.string.howto_map_text
        HowToStep.PROGRESS -> R.string.howto_progress_text
        HowToStep.AUTO -> R.string.howto_auto_text
    },
    target(step),
)

/** The picture in words, for screen readers. */
@Composable
private fun description(step: HowToStep): String = stringResource(
    when (step) {
        HowToStep.OPEN -> R.string.howto_open_picture
        HowToStep.MOVEMENT -> R.string.howto_movement_picture
        HowToStep.START -> R.string.howto_start_picture
        HowToStep.STOP -> R.string.howto_stop_picture
        HowToStep.MAP -> R.string.howto_map_picture
        HowToStep.PROGRESS -> R.string.howto_progress_picture
        HowToStep.AUTO -> R.string.howto_auto_picture
    },
    target(step),
)

/**
 * A small app made of the real building blocks, so that it changes with them, and a finger that taps in it, over and over while
 * [playing]. Without animations it stands still at the tap, with the finger on its target. A screen reader gets one picture with a
 * description; nothing in it can be tapped or focused.
 */
@Composable
internal fun HowToPicture(step: HowToStep, playing: Boolean, modifier: Modifier = Modifier) {
    val motion = rememberMotion()
    val scenes = remember(step) { scenes(step) }
    var scene by remember(step) { mutableIntStateOf(0) }
    // 0: the finger is away, 1: it is on its target; the same for the ring around a tap.
    val reach = remember(step) { Animatable(if (motion) 0f else 1f) }
    val tap = remember(step) { Animatable(if (motion) 0f else 1f) }
    if (motion) LaunchedEffect(step, playing) {
        scene = 0
        reach.snapTo(0f)
        tap.snapTo(0f)
        while (playing) {
            delay(Motion.GUIDE_LOOK)
            reach.animateTo(1f, tween(Motion.GUIDE_REACH))
            tap.animateTo(1f, tween(Motion.GUIDE_TAP))
            scene = 1
            tap.animateTo(0f, tween(Motion.GUIDE_TAP))
            // Out of the way, so that what the tap brought can be seen.
            reach.animateTo(0f, tween(Motion.GUIDE_REACH))
            for (next in 2..scenes.lastIndex) {
                scene = next
                delay(Motion.GUIDE_HOLD)
            }
            delay(Motion.GUIDE_HOLD)
            scene = 0
        }
    }

    var origin by remember { mutableStateOf(Offset.Zero) }
    var target by remember(step) { mutableStateOf(Offset.Zero) }
    /** Put on what the finger taps in the step [of]; [across] says where, from the left (0) to the right edge (1). */
    fun mark(of: HowToStep, across: Float) = if (of != step) Modifier else Modifier.onGloballyPositioned {
        target = it.positionInRoot() + Offset(it.size.width * across, it.size.height / 2f)
    }

    val words = description(step)
    val hand = painterResource(R.drawable.ic_hand_pointing_up)
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier.widthIn(max = HowToSizes.width).fillMaxWidth().height(HowToSizes.height)
            .onGloballyPositioned { origin = it.positionInRoot() }
            .clearAndSetSemantics {
                contentDescription = words
                role = Role.Image
            },
    ) {
        Surface(
            Modifier.fillMaxSize().focusProperties { canFocus = false },
            shape = MaterialTheme.shapes.extraLarge, border = BorderStroke(HowToSizes.border, scheme.outline),
        ) { FixedTextSize { SmallApp(scenes[scene], ::mark) } }
        // Lies on top and takes the touches, so that nothing in the picture reacts; swiping and scrolling go on.
        Canvas(Modifier.matchParentSize().pointerInput(Unit) {}) {
            val away = Offset(size.width * 0.8f, size.height)
            val tip = lerp(away, target - origin, reach.value)
            drawCircle(scheme.primary, HowToSizes.ring.toPx() * tap.value, tip, alpha = 0.4f)
            val visible = (reach.value * 4).coerceAtMost(1f)
            // The same hand a little larger behind it is its outline, so that it stands out from everything.
            for ((grow, colour) in listOf(HowToSizes.outline.toPx() to scheme.surface, 0f to scheme.onSurface)) {
                val side = HowToSizes.hand.toPx()
                translate(tip.x - side * TIP.x - grow, tip.y - side * TIP.y - grow) {
                    with(hand) { draw(Size(side + 2 * grow, side + 2 * grow), visible, ColorFilter.tint(colour)) }
                }
            }
        }
    }
}

/** Where the fingertip is in the symbol of the hand, as a share of its size. */
private val TIP = Offset(13f / 24, 2f / 24)

@Composable
private fun SmallApp(scene: Scene, mark: (HowToStep, Float) -> Modifier) = Column {
    // The whole scene, so that what goes away does not change to the next one on its way out.
    AnimatedContent(
        scene, Modifier.weight(1f).clipToBounds(), transitionSpec = slideTransition(rememberMotion()) { it.view.ordinal },
        label = "guide", contentKey = { it.view },
    ) { shown ->
        when (shown.view) {
            View.MAP -> SampleMap(shown.travelled)
            View.START -> Part(shown.lower) { StartPage(shown, mark) }
            View.RUNNING -> Part {
                if (shown.travelled) RunningCard(shown.movement, R.string.recording_running, SAMPLE_METERS, SAMPLE_MILLIS, SAMPLE_SPEED)
                else RunningCard(shown.movement, R.string.recording_running, 0.0, 0, null)
                PillButton(
                    stringResource(R.string.recording_stop), {}, mark(HowToStep.STOP, 0.5f).fillMaxWidth(),
                    kind = PillKind.Danger, icon = R.drawable.ic_stop,
                )
            }
            View.SUMMARY -> Part { SummaryCard(mark) }
            View.PROGRESS -> Part { TotalCard(sampleOverview, started = true) {} }
        }
    }
    TabBar(
        scene.view.tab, {}, WindowInsets(0),
        mark = {
            when (it) {
                Page.RECORD -> mark(HowToStep.OPEN, 0.5f)
                Page.PROGRESS -> mark(HowToStep.PROGRESS, 0.5f)
                else -> Modifier
            }
        },
    )
}

/** A page of the app without its header, as high as it likes: what does not fit is cut off, at the top if it is scrolled to its end. */
@Composable
private fun Part(lower: Boolean = false, content: @Composable ColumnScope.() -> Unit) = Box(Modifier.fillMaxSize()) {
    val side = if (lower) Alignment.Bottom else Alignment.Top
    Column(
        Modifier.align(if (lower) Alignment.BottomCenter else Alignment.TopCenter).wrapContentHeight(side, unbounded = true).padding(Spacing.medium),
        verticalArrangement = Arrangement.spacedBy(Spacing.medium), content = content,
    )
}

/** The page "Record" before the start, as in [RecordPage]. */
@Composable
private fun StartPage(scene: Scene, mark: (HowToStep, Float) -> Modifier) {
    SectionTitle(R.string.movement_next)
    // Beside the name, so that the finger does not hide it.
    MovementChoice(scene.movement, { if (it == Movement.BIKE) mark(HowToStep.MOVEMENT, 0.6f) else Modifier }) {}
    PillButton(
        stringResource(R.string.record_start), {}, mark(HowToStep.START, 0.5f).fillMaxWidth(),
        kind = PillKind.Primary, icon = R.drawable.ic_record_circle_outline,
    )
    // On the switch at its right end.
    Box(mark(HowToStep.AUTO, 0.88f)) {
        SettingToggle(R.drawable.ic_record_circle_outline, R.string.auto_record, scene.automatic, {}, short = R.string.auto_record_short)
    }
}

/** What a recording brought, as on the page "Record". */
@Composable
private fun SummaryCard(mark: (HowToStep, Float) -> Modifier) = AppCard(Modifier.fillMaxWidth()) {
    val length = Measures.length(SAMPLE_METERS, LocalConfiguration.current.locales[0])
    FoldRow(stringResource(R.string.summary_title), shown = true, {}, detail = stringResource(R.string.summary_new, length))
    Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        InfoRow(R.drawable.ic_map_marker_path, stringResource(R.string.summary_travelled, length))
        PillButton(stringResource(R.string.summary_map), {}, mark(HowToStep.MAP, 0.5f).fillMaxWidth(), icon = R.drawable.ic_map)
    }
}

private val sampleOverview = Overview(
    done = mapOf("" to AreaSum(streetMeters = SAMPLE_METERS)), total = null, names = emptyMap(),
    totals = Totals(recordings = 1, meters = SAMPLE_METERS), stickers = emptySet(),
)

/** Roads on a field of [MAP_WIDTH] by [MAP_HEIGHT]; those of the journey are collected. */
private val otherRoads = listOf(
    "M0,22 C20,18 35,30 55,26 S85,10 100,14", "M18,0 C20,20 14,45 22,80", "M62,0 C58,20 66,50 60,80", "M17.8,44 L38.1,44", "M61.9,40 L82,38",
)
private val journey = listOf("M0,60 C25,56 50,66 100,54", "M36,25.8 L40,60", "M80,16.8 L84,57.3")
private const val MAP_WIDTH = 100f
private const val MAP_HEIGHT = 80f

/** A made-up piece of the map, with the lines of the real one: collected roads are wider, not only in another colour. */
@Composable
private fun SampleMap(travelled: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Spacer(
        Modifier.fillMaxSize().drawWithCache {
            val scale = Matrix().apply { scale(size.width / MAP_WIDTH, size.height / MAP_HEIGHT) }
            fun path(data: String) = PathParser().parsePathString(data).toPath().apply { transform(scale) }
            val missing = (if (travelled) otherRoads else otherRoads + journey).map(::path)
            val collected = if (travelled) journey.map(::path) else emptyList()
            val thin = Stroke(MapSizes.missing.toPx())
            val wide = Stroke(MapSizes.collected.toPx(), cap = StrokeCap.Round)
            onDrawBehind {
                for (road in missing) drawPath(road, scheme.outline, style = thin)
                for (road in collected) drawPath(road, scheme.primary, style = wide)
            }
        },
    )
}
