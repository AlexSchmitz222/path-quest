// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.alexschmitz222.pathquest.core.MapBox
import io.github.alexschmitz222.pathquest.core.MapPart
import io.github.alexschmitz222.pathquest.core.MapShape
import io.github.alexschmitz222.pathquest.core.PlacePose
import io.github.alexschmitz222.pathquest.core.Pose
import io.github.alexschmitz222.pathquest.core.RankMap
import io.github.alexschmitz222.pathquest.core.Scene
import io.github.alexschmitz222.pathquest.core.Sounds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.random.Random

@StringRes
fun rankName(rank: Int): Int =
    intArrayOf(R.string.rank_0, R.string.rank_1, R.string.rank_2, R.string.rank_3, R.string.rank_4, R.string.rank_5, R.string.rank_6)[rank]

/** The colour of the app icon at each rank. */
private val rankColours = intArrayOf(
    R.color.ic_launcher_rank0, R.color.ic_launcher_rank1, R.color.ic_launcher_rank2, R.color.ic_launcher_rank3,
    R.color.ic_launcher_rank4, R.color.ic_launcher_rank5, R.color.ic_launcher_rank6,
)

/** What appears on the map with [rank]. */
@StringRes
private fun landmarkName(rank: Int): Int = intArrayOf(
    R.string.landmark_0, R.string.landmark_1, R.string.landmark_2, R.string.landmark_3, R.string.landmark_4, R.string.landmark_5,
    R.string.landmark_6,
)[rank]

// The drawing, read once.

/** A line of rank_map.tsv with its path; roads know their place among the roads of their rank. */
internal class DrawnShape(val shape: MapShape, val path: Path, val road: Int = 0, val roads: Int = 0) {
    val isRoad get() = shape.part == MapPart.SIDE || shape.part == MapPart.MAIN
    val stroke = shape.width?.let { width ->
        Stroke(
            width, cap = if (shape.round) StrokeCap.Round else StrokeCap.Butt, join = if (shape.round) StrokeJoin.Round else StrokeJoin.Miter,
            pathEffect = shape.dash.takeIf { it.isNotEmpty() }?.let { PathEffect.dashPathEffect(it.toFloatArray()) },
        )
    }
}

internal class MapArt(val shapes: List<DrawnShape>) {
    /** The main road of every rank, for the dot "me". */
    val mainRoads = shapes.filter { it.shape.part == MapPart.MAIN }.associate { it.shape.rank!! to it.path }

    // What moves without a line of its own is drawn between these shapes.
    val lawnBefore = shapes.indexOfFirst { it.shape.group == "mower" }
    val rainBefore = shapes.indexOfFirst { it.shape.rank == 5 && it.shape.rare == true }
    val smokeAfter = shapes.indexOfLast { it.shape.group == "steam" }
    val arcsAfter = shapes.indexOfLast { it.shape.group == "wolf" }
    val hornAfter = shapes.indexOfLast { it.shape.group == "ship" }
}

private var loadedArt: MapArt? = null

private fun path(data: String): Path = PathParser().parsePathString(data).toPath()

internal suspend fun mapArt(context: Context): MapArt = loadedArt ?: withContext(Dispatchers.Default) {
    val shapes = RankMap.parse(context.assets.open("rank_map.tsv").bufferedReader().use { it.readText() })
    fun isRoad(shape: MapShape) = shape.part == MapPart.SIDE || shape.part == MapPart.MAIN
    val perRank = shapes.filter(::isRoad).groupingBy { it.rank }.eachCount()
    val seen = HashMap<Int?, Int>()
    MapArt(
        shapes.map { shape ->
            if (!isRoad(shape)) return@map DrawnShape(shape, path(shape.path))
            val index = seen.merge(shape.rank, 1, Int::plus)!! - 1
            DrawnShape(shape, path(shape.path), index, perRank.getValue(shape.rank))
        },
    )
}.also { loadedArt = it }

// What the map does.

/**
 * What the map shows at one moment. [scene] is that of the landmark of [place], the own rank or an earlier one. [from] and [fade] carry
 * the new rank in, [grow] lets its landmark rise from its foot and [hop] makes the animals of [place] jump. The guest of [guestRank] is
 * [guest] there (0 to 1) and keeps its last pose in [guestScene].
 */
private data class MapFrame(
    val rank: Int, val camera: MapBox, val scene: Scene, val from: Int = rank, val fade: Float = 1f, val grow: Float = 1f,
    val hop: Float = 1f, val guestRank: Int = rank, val guest: Float = 0f, val guestScene: Scene? = null, val place: Int = rank,
)

private fun restFrame(rank: Int) = MapFrame(rank, RankMap.boxes[rank], PlacePose.of(rank, false, null))

private val Pop = CubicBezierEasing(0.3f, 1.5f, 0.5f, 1f)

private const val CAMERA_SECONDS = 1.1f
private const val FADE_SECONDS = 0.7f
private const val GROW_FROM = 0.55f
private const val GROW_SECONDS = 0.7f
private const val SOUND_FROM = 0.9f
private const val HOP_SECONDS = 0.4f

private fun lim(u: Float) = u.coerceIn(0f, 1f)

private fun ease(u: Float) = u * u * (3 - 2 * u)

private fun between(a: MapBox, b: MapBox, u: Float) =
    MapBox(a.x + (b.x - a.x) * u, a.y + (b.y - a.y) * u, a.width + (b.width - a.width) * u)

/** [value] on its way to [target], which takes [FADE_SECONDS] from one end to the other. */
private fun towards(value: Float, target: Float, seconds: Float): Float {
    val step = seconds / FADE_SECONDS
    return if (value < target) minOf(target, value + step) else maxOf(target, value - step)
}

/** Runs the arrivals and scenes of the map; only one at a time, and frames are asked for only while something moves. */
private class MapStage(
    private val context: Context, private val scope: CoroutineScope, private val motion: Boolean, initialRank: Int,
    private val onShown: (Int) -> Unit,
) {
    var frame by mutableStateOf(restFrame(initialRank))
        private set

    /** The rank that is arriving right now. */
    var arriving: Int? = null
        private set
    private var job: Job? = null
    private var sound: SoundClock? = null
    private var lastRare = false

    /** Ends what runs, with its sound. */
    fun release() {
        job?.cancel()
        sound?.stop()
        sound = null
    }

    /** Ends what runs and shows [rank] at rest; an arrival that was cut short counts as seen. */
    fun show(rank: Int = frame.rank) {
        release()
        frame = restFrame(rank)
        arriving?.let { arriving = null; onShown(it) }
    }

    fun arrive(rank: Int) {
        release()
        arriving = rank
        job = scope.launch {
            val samples = samples(rank, rare = false)
            mapArt(context)
            if (motion) playArrival(rank, samples) else {
                frame = restFrame(rank)
                sound = SoundClock(context, samples)
                delay((PlacePose.seconds(rank, false) * 1000).toLong())
            }
            arriving = null
            onShown(rank)
        }
    }

    /** A tap at [x], [y] of the picture, both from 0 to 1. [reach]: how far beside a landmark still counts. */
    fun tap(x: Float, y: Float, reach: Float) {
        // What arrives is not where it will be.
        if (arriving != null) return play()
        val camera = frame.camera
        play(RankMap.place(camera.x + (x - 0.5f) * camera.width, camera.y + (y - 0.5f) * camera.width, reach * camera.width, frame.rank))
    }

    /** The scene of the landmark of [place] again, now and then with the rare guest. Null: of the own rank. */
    fun play(place: Int? = null) {
        val own = arriving ?: frame.rank
        val rank = place ?: own
        if (arriving != null) show(own) else release()
        val rare = RankMap.rare(lastRare, Random.nextFloat())
        lastRare = rare
        job = scope.launch {
            val samples = samples(rank, rare)
            if (motion) {
                playScene(own, rank, rare, samples)
                goHome(own)
            } else {
                val still = PlacePose.of(rank, rare, null)
                frame = restFrame(own).copy(scene = still, place = rank, guest = if (rare) 1f else 0f, guestRank = rank, guestScene = still)
                sound = SoundClock(context, samples)
                delay((PlacePose.seconds(rank, rare) * 1000).toLong())
                frame = restFrame(own)
            }
        }
    }

    private suspend fun samples(rank: Int, rare: Boolean): ShortArray? {
        val settings = context.app.settings
        return if (settings.game && settings.surpriseSounds) soundOf("place $rank $rare") { Sounds.place(rank, rare) } else null
    }

    /** The camera glides to the new size, the landmark rises and then moves with its sound. */
    private suspend fun playArrival(rank: Int, samples: ShortArray?) {
        val before = frame
        val length = PlacePose.seconds(rank, false)
        var start = -1L
        var last = -1L
        var clock: SoundClock? = null
        var guest = before.guest
        while (true) {
            val now = withFrameNanos { it }
            if (start < 0) { start = now; last = now }
            val elapsed = (now - start) / 1e9f
            guest = towards(guest, 0f, (now - last) / 1e9f)
            last = now
            if (clock == null && elapsed >= SOUND_FROM) clock = SoundClock(context, samples).also { sound = it }
            val t = clock?.seconds(now) ?: -1f
            frame = MapFrame(
                rank, between(before.camera, RankMap.boxes[rank], ease(lim(elapsed / CAMERA_SECONDS))),
                PlacePose.of(rank, false, t.takeIf { it < length }),
                from = before.rank, fade = ease(lim(elapsed / FADE_SECONDS)),
                grow = Pop.transform(lim((elapsed - GROW_FROM) / GROW_SECONDS)),
                guestRank = before.guestRank, guest = guest, guestScene = before.guestScene,
            )
            if (clock != null && t >= length && elapsed >= GROW_FROM + GROW_SECONDS) break
        }
        frame = restFrame(rank)
    }

    /** The scene of [place] on the map of rank [own]. The camera goes to an earlier landmark first: far away it would be too small to see. */
    private suspend fun playScene(own: Int, place: Int, rare: Boolean, samples: ShortArray?) {
        val length = PlacePose.seconds(place, rare)
        val camera = frame.camera
        val near = RankMap.boxes[place]
        val soundFrom = if (camera === near) 0f else SOUND_FROM
        var clock: SoundClock? = null
        var guest = if (frame.guestRank == place) frame.guest else 0f
        var guestScene = frame.guestScene.takeIf { frame.guestRank == place }
        var start = -1L
        var last = -1L
        while (true) {
            val now = withFrameNanos { it }
            if (start < 0) { start = now; last = now }
            val elapsed = (now - start) / 1e9f
            if (clock == null && elapsed >= soundFrom) clock = SoundClock(context, samples).also { sound = it }
            val t = clock?.seconds(now) ?: -1f
            val running = t < length
            // Until it begins, the landmark stands there as before.
            val scene = if (clock != null && running) PlacePose.of(place, rare, t) else PlacePose.of(place, false, null)
            if (rare && running) guestScene = PlacePose.of(place, true, t)
            val target = if (rare && running) 1f else 0f
            guest = towards(guest, target, (now - last) / 1e9f)
            last = now
            val hop = if (clock == null) 1f else lim((elapsed - soundFrom) / HOP_SECONDS)
            frame = restFrame(own).copy(
                camera = glide(camera, near, elapsed), scene = scene, place = place, hop = Pop.transform(hop),
                guest = guest, guestRank = place, guestScene = guestScene,
            )
            if (!running && guest == target && hop >= 1f) break
        }
    }

    /** The camera goes back to the whole map of rank [own]. */
    private suspend fun goHome(own: Int) {
        val camera = frame.camera
        val home = RankMap.boxes[own]
        var start = -1L
        while (frame.camera !== home) {
            val now = withFrameNanos { it }
            if (start < 0) start = now
            frame = restFrame(own).copy(camera = glide(camera, home, (now - start) / 1e9f))
        }
    }

    /** Ends at [to] itself, which tells that the camera is there. */
    private fun glide(from: MapBox, to: MapBox, elapsed: Float): MapBox =
        if (from === to || elapsed >= CAMERA_SECONDS) to else between(from, to, ease(lim(elapsed / CAMERA_SECONDS)))
}

// How it is drawn.

private const val PALE = 0.22f

/** Standing animals, which jump when the map is tapped. */
private val ANIMALS = setOf("cock", "cow", "owl", "wolf")

private class MapPaints(private val named: Map<String, Color>, val got: Color, val road: Color, val app: Color, val ink: Color) {
    operator fun get(name: String): Color = when (name) {
        "got" -> got
        "road" -> road
        "app" -> app
        "ink" -> ink
        else -> named[name] ?: MapColours.fixed(name)
    }
}

/** The symbols of the notes (Material Design Icons by Pictogrammers, Apache-2.0); the middle of the head is 12, 17. */
private val NotePaths by lazy {
    mapOf(
        1 to path("M14 3V13.550C13.410 13.210 12.730 13 12 13C9.790 13 8 14.790 8 17S9.790 21 12 21 16 19.210 16 17V7H20V3H14Z"),
        2 to path("M14 3V13.560C13.410 13.210 12.730 13 12 13C9.790 13 8 14.790 8 17S9.790 21 12 21 16 19.210 16 17V3H14Z"),
        4 to path("M16 3H14V13.560A3.960 3.960 0 0 0 12 13A4 4 0 1 0 16 17V3M12 19A2 2 0 1 1 14 17A2 2 0 0 1 12 19Z"),
    )
}

private val DropPath by lazy { path("M0-13C3-5 4.500-1 4.500 3A4.500 4.500 0 0 1-4.500 3C-4.500-1-3-5 0-13z") }

/** Lets everything drawn until [end] fade and lose its colour as one piece, not every shape for itself. */
private class Layers(private val scope: DrawScope) {
    private var alpha = 1f
    private var pale = false

    fun enter(alpha: Float, pale: Boolean = false) {
        if (alpha == this.alpha && pale == this.pale) return
        end()
        this.alpha = alpha
        this.pale = pale
        if (alpha >= 1f && !pale) return
        val paint = Paint().also { paint ->
            paint.alpha = alpha
            if (pale) paint.colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
        }
        scope.drawIntoCanvas { it.saveLayer(Rect(-100f, -100f, RankMap.SIZE + 100f, RankMap.SIZE + 100f), paint) }
    }

    fun end() {
        if (alpha < 1f || pale) scope.drawIntoCanvas { it.restore() }
        alpha = 1f
        pale = false
    }
}

/** How much of [shape] is seen at [rank], before guests and fading: not at all, pale as a preview, or fully. */
private fun opacity(shape: MapShape, rank: Int): Float {
    val of = shape.rank ?: return 1f
    return when {
        of <= rank -> 1f
        of == rank + 1 && (shape.part == MapPart.GROUND || shape.part == MapPart.STAND) && !shape.landmark && shape.rare != true -> PALE
        else -> 0f
    }
}

private fun DrawScope.drawMap(art: MapArt, frame: MapFrame, share: Float, paints: MapPaints) {
    val camera = frame.camera
    withTransform({
        translate(size.width / 2, size.height / 2)
        scale(size.width / camera.width, size.width / camera.width, Offset.Zero)
        translate(-camera.x, -camera.y)
    }) {
        val layers = Layers(this)
        val measure = PathMeasure()
        for ((index, drawn) in art.shapes.withIndex()) {
            if (index == art.lawnBefore) drawLawn(frame, layers, paints)
            if (index == art.rainBefore) drawRain(frame, layers, paints)
            drawShape(drawn, frame, share, layers, measure, paints)
            if (index == art.smokeAfter) drawSmoke(frame, layers, paints)
            if (index == art.arcsAfter) drawArcs(frame, layers, paints)
            if (index == art.hornAfter) drawHorn(frame, layers, paints)
        }
        layers.end()
        drawNotes(frame.scene, paints)
        drawMe(art, frame.rank, share, camera.width, paints)
    }
}

private fun DrawScope.drawShape(
    drawn: DrawnShape, frame: MapFrame, share: Float, layers: Layers, measure: PathMeasure, paints: MapPaints,
) {
    val shape = drawn.shape
    val target = opacity(shape, frame.rank)
    val before = opacity(shape, frame.from)
    var alpha = before + (target - before) * frame.fade
    if (shape.rare != null) {
        val guest = if (shape.rank == frame.guestRank) ease(frame.guest) else 0f
        alpha *= if (shape.rare == true) guest else 1 - guest
    }
    val pose = shape.group?.let { group ->
        val scene = if (shape.rare == true) frame.guestScene.takeIf { shape.rank == frame.guestRank } else frame.scene.takeIf { shape.rank == frame.place }
        scene?.groups?.get(group)
    }
    alpha *= pose?.alpha ?: 1f
    if (alpha <= 0f) return
    layers.enter(alpha, pale = target == PALE)
    if (drawn.isRoad) {
        drawRoad(drawn, frame.rank, share, measure, paints)
        return
    }
    // The newest landmark rises from its foot when it arrives, the animals jump when tapped.
    var pop = 1f
    if (shape.footX != null) {
        if (shape.rank == frame.rank) pop = frame.grow
        if (shape.rank == frame.place && shape.group in ANIMALS) pop *= frame.hop
    }
    withPose(shape, pose, pop) { drawPath(drawn.path, paints[shape.paint], style = drawn.stroke ?: androidx.compose.ui.graphics.drawscope.Fill) }
}

private inline fun DrawScope.withPose(shape: MapShape, pose: Pose?, pop: Float, draw: DrawScope.() -> Unit) {
    if (pose == null && pop == 1f) return draw()
    val footX = shape.footX ?: 0f
    val footY = shape.footY ?: 0f
    withTransform({
        if (pose != null) {
            val x = pose.pivotX ?: footX
            val y = pose.pivotY ?: footY
            translate(x + pose.dx, y + pose.dy)
            rotate(pose.angle, Offset.Zero)
            scale(pose.sx, pose.sy, Offset.Zero)
            translate(-x, -y)
        }
        if (pop != 1f) scale(pop, pop, Offset(footX, footY))
    }, draw)
}

/** The whole road in grey, over it the collected part. */
private fun DrawScope.drawRoad(drawn: DrawnShape, rank: Int, share: Float, measure: PathMeasure, paints: MapPaints) {
    val width = drawn.shape.width ?: return
    drawPath(drawn.path, paints.road, style = drawn.stroke!!)
    val done = RankMap.coloured(drawn.shape.rank!!, drawn.road, drawn.roads, rank, share)
    if (done <= 0f) return
    val part = Path()
    measure.setPath(drawn.path, false)
    measure.getSegment(0f, measure.length * done, part, true)
    drawPath(part, paints.got, style = Stroke(width * 1.15f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawLawn(frame: MapFrame, layers: Layers, paints: MapPaints) {
    val to = frame.guestScene?.mownTo ?: return
    if (frame.guest <= 0f) return
    layers.enter(1f)
    drawRect(paints["mown"], Offset(441f, 590f), Size(maxOf(0f, to - 441), 14f), alpha = ease(frame.guest))
}

private fun DrawScope.drawRain(frame: MapFrame, layers: Layers, paints: MapPaints) {
    val rain = frame.guestScene?.rain.orEmpty()
    if (rain.isEmpty() || frame.guest <= 0f) return
    layers.enter(1f)
    for (drop in rain) withTransform({ translate(drop.x, drop.y); rotate(8f, Offset.Zero) }) {
        drawPath(DropPath, paints["rain"], alpha = drop.alpha * ease(frame.guest))
    }
}

private fun DrawScope.drawSmoke(frame: MapFrame, layers: Layers, paints: MapPaints) {
    if (frame.scene.smoke.isEmpty()) return
    layers.enter(1f)
    for (puff in frame.scene.smoke) drawCircle(paints["rock"], puff.radius, Offset(puff.x, puff.y), alpha = puff.alpha * (1 - ease(frame.guest)))
}

private fun DrawScope.drawArcs(frame: MapFrame, layers: Layers, paints: MapPaints) {
    val arcs = frame.guestScene?.arcs.orEmpty()
    if (arcs.isEmpty() || frame.guest <= 0f) return
    layers.enter(1f)
    val degrees = (180 / PI).toFloat()
    for (arc in arcs) drawArc(
        paints["moon"], startAngle = -2.9f * degrees, sweepAngle = 1.2f * degrees, useCenter = false,
        topLeft = Offset(214 - arc.radius, 440 - arc.radius), size = Size(arc.radius * 2, arc.radius * 2),
        alpha = arc.alpha * ease(frame.guest), style = Stroke(3f, cap = StrokeCap.Round),
    )
}

/** The clouds of the horn move with the ship. */
private fun DrawScope.drawHorn(frame: MapFrame, layers: Layers, paints: MapPaints) {
    if (frame.scene.horn.isEmpty()) return
    val ship = frame.scene.groups["ship"] ?: return
    layers.enter(1f)
    val x = ship.pivotX ?: 0f
    val y = ship.pivotY ?: 0f
    withTransform({ translate(x + ship.dx, y + ship.dy); rotate(ship.angle, Offset.Zero); translate(-x, -y) }) {
        for (puff in frame.scene.horn) {
            val alpha = puff.alpha * (1 - ease(frame.guest))
            drawCircle(paints["snow"], puff.radius, Offset(puff.x, puff.y), alpha = alpha)
            drawCircle(paints["rock"], puff.radius, Offset(puff.x, puff.y), alpha = alpha, style = Stroke(0.6f))
        }
    }
}

private fun DrawScope.drawNotes(scene: Scene, paints: MapPaints) {
    val layers = Layers(this)
    for (note in scene.notes) withTransform({
        translate(note.x, note.y)
        rotate(note.angle, Offset.Zero)
        scale(note.scale, note.scale, Offset.Zero)
        translate(-12f, -17f)
    }) {
        val symbol = NotePaths.getValue(note.eighths)
        // As one piece, or the edge would shine through a pale note.
        layers.enter(note.alpha.coerceIn(0f, 1f))
        drawPath(symbol, paints["card"], style = Stroke(2.5f, join = StrokeJoin.Round))
        drawPath(symbol, paints.got)
        layers.end()
    }
}

/** The dot "me" on the main road of the own rank, as far as it is done. */
private fun DrawScope.drawMe(art: MapArt, rank: Int, share: Float, cameraWidth: Float, paints: MapPaints) {
    val road = art.mainRoads[minOf(5, rank)] ?: return
    val measure = PathMeasure().apply { setPath(road, false) }
    val at = measure.getPosition(measure.length * if (rank > 5) 1f else share.coerceIn(0f, 1f))
    val unit = cameraWidth / 480
    drawCircle(paints.got, 9 * unit, at)
    drawCircle(paints.app, 9 * unit, at, style = Stroke(4 * unit))
}

// The composables.

/**
 * The map alone, square. Plays the arrival when [rank] is above [shown], then calls [onShown]. A tap on a landmark plays its scene again,
 * anywhere else that of the own rank.
 */
@Composable
fun RankMapPicture(rank: Int, share: Float, shown: Int, onShown: (Int) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val motion = rememberMotion()
    val scope = rememberCoroutineScope()
    val report by rememberUpdatedState(onShown)
    val stage = remember { MapStage(context, scope, motion, minOf(rank, shown)) { report(it) } }
    DisposableEffect(stage) { onDispose { stage.release() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { stage.show() }
    LaunchedEffect(rank, shown) {
        if (rank > shown) {
            if (stage.arriving != rank) stage.arrive(rank)
        } else {
            if (stage.frame.rank != rank || stage.arriving != null) stage.show(rank)
            if (rank < shown) report(rank)
        }
    }
    val art by produceState<MapArt?>(null) { value = mapArt(context) }
    val scheme = MaterialTheme.colorScheme
    val named = MapColours.of(isDark(context.app.settings.theme))
    val paints = MapPaints(named, scheme.primary, scheme.outlineVariant, scheme.surface, scheme.onSurface)
    val description = stringResource(R.string.rank_map, stringResource(landmarkName(rank)))
    // A finger finds the earlier landmarks on the map, TalkBack in its list of actions.
    val earlier = (0 until rank).map { place ->
        CustomAccessibilityAction(stringResource(R.string.play_landmark, stringResource(landmarkName(place)))) { stage.play(place); true }
    }
    Canvas(
        modifier
            .aspectRatio(1f)
            .clip(MaterialTheme.shapes.large)
            .background(named.getValue("card"))
            // No ripple: it is a little extra, not a button to look at.
            .clickable(
                remember { MutableInteractionSource() }, indication = null, role = Role.Button,
                onClickLabel = stringResource(R.string.play_sound), onClick = { stage.play() },
            )
            // Before the button above, which does not say where it was touched.
            .pointerInput(stage) { detectTapGestures { stage.tap(it.x / size.width, it.y / size.height, RankSizes.reach.toPx() / size.width) } }
            .semantics {
                contentDescription = description
                customActions = earlier
            },
    ) {
        art?.let { drawMap(it, stage.frame, share, paints) }
    }
}

/** Map, name of the rank, [collected] ("140 km collected"), bar, [missing] and the seven dots. */
@Composable
fun RankView(
    rank: Int, share: Float, collected: String, missing: String?, shown: Int, onShown: (Int) -> Unit, modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        RankMapPicture(rank, share, shown, onShown, Modifier.fillMaxWidth())
        Text(stringResource(rankName(rank)), style = MaterialTheme.typography.headlineSmall)
        Text(collected, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ProgressBar(share, silent = true)
        missing?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        AppCard { RankDots(rank) }
    }
}

/**
 * One dot per rank, ticked when reached; read out as one text. While the app icon shows the rank, each dot has the colour of
 * the icon at that rank, so that the next colour can be seen.
 */
@Composable
private fun RankDots(rank: Int) {
    val count = RankMap.boxes.size
    val description = stringResource(R.string.rank_of, rank + 1, count)
    val iconColours = LocalContext.current.app.settings.rankIcon
    Row(
        Modifier.fillMaxWidth().padding(Spacing.medium).clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        repeat(count) { dot ->
            val reached = dot <= rank
            val own = if (iconColours) colorResource(rankColours[dot]) else null
            Box(
                Modifier.size(RankSizes.dot).then(
                    if (reached) Modifier.background(own ?: MaterialTheme.colorScheme.primary, CircleShape)
                    else Modifier.border(RankSizes.dotEdge, own ?: MaterialTheme.colorScheme.outlineVariant, CircleShape),
                ),
                contentAlignment = Alignment.Center,
            ) {
                if (reached) SymbolIcon(R.drawable.ic_check, null, size = RankSizes.check, tint = if (own != null) Color.White else MaterialTheme.colorScheme.surface)
            }
        }
    }
}
