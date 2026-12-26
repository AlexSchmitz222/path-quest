// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * A point p of the group goes to: pivot + move + rotate(angle) * scale * (p - pivot). [angle] in degrees, clockwise.
 * Without a pivot it is the foot of the shape.
 */
data class Pose(
    val dx: Float = 0f, val dy: Float = 0f, val angle: Float = 0f, val sx: Float = 1f, val sy: Float = 1f,
    val pivotX: Float? = null, val pivotY: Float? = null, val alpha: Float = 1f,
)

/** A round cloud of smoke or of the horn. */
class Puff(val x: Float, val y: Float, val radius: Float, val alpha: Float)

/** One of the arcs of the howling wolf around 214, 440 from -2.9 to -1.7 rad. */
class Arc(val radius: Float, val alpha: Float)

/**
 * A floating music note: [x], [y] is the middle of its head, [angle] in degrees, [scale] per unit of the 24 x 24 symbol,
 * [step] how high it stands above the lowest tone (half note heads), [eighths] the written length: 1, 2 or 4.
 */
class Note(val x: Float, val y: Float, val angle: Float, val scale: Float, val alpha: Float, val step: Int, val eighths: Int)

/** A drop of the thunderstorm, the middle of its round end. */
class Drop(val x: Float, val y: Float, val alpha: Float)

/** Everything on the map that differs from the plain drawing at one moment of a scene. */
class Scene(
    val groups: Map<String, Pose>,
    val notes: List<Note> = emptyList(),
    val rain: List<Drop> = emptyList(),
    val smoke: List<Puff> = emptyList(),
    /** Moves with "ship". */
    val horn: List<Puff> = emptyList(),
    val arcs: List<Arc> = emptyList(),
    /** The lawn is mown from x 441 to here. */
    val mownTo: Float? = null,
)

/**
 * What the landmarks and their rare guests do while their sound plays, carried over from `pose()` of the design
 * (docs/entwurf/vorlage.js). Moments that are also heard come from [PlaceMotion].
 */
object PlacePose {
    private val LENGTH = listOf(4.4f to 5.4f, 2.9f to 3.2f, 4.8f to 6.8f, 4.6f to 5.4f, 6.8f to 4.2f, 8.2f to 6.4f, 6.8f to 6.2f)

    private const val SMOKE_PUFFS = 12
    private const val HORN_PUFFS = 8
    private const val RAIN_DROPS = 36
    private const val SHIP_X = 120f
    private const val SHIP_Y = 96f

    /** How long the scene lasts. */
    fun seconds(rank: Int, rare: Boolean): Float = LENGTH[rank].let { if (rare) it.second else it.first }

    /** [t]: seconds of the sound, below 0 before it, null when nothing happens (then the guests stand still in the middle). */
    fun of(rank: Int, rare: Boolean, t: Float?): Scene {
        // Without a running scene, what is over at the end of the sound has happened.
        val time = t ?: 99f
        return when (rank) {
            0 -> house(rare, t, time)
            1 -> farm(rare, time)
            2 -> village(rare, t, time)
            3 -> forest(rare, t, time)
            4 -> town(rare, t)
            5 -> mountains(rare, t)
            6 -> sea(rare, t)
            else -> throw IllegalArgumentException("no place for rank $rank")
        }
    }

    /** The door bell rings and notes rise from the house, or the neighbour mows the lawn. */
    private fun house(rare: Boolean, t: Float?, time: Float): Scene {
        val shake = if (t != null && !rare) ring(time, PlaceMotion.doorBell.map { it.first }) * 1.5f else 0f
        val home = Pose(angle = shake, pivotX = 488f, pivotY = 556f)
        if (!rare) return Scene(mapOf("home" to home), notes = doorNotes(t))
        val way = ((time - 1.5f) / 3.2f).coerceIn(0f, 1f)
        val x = 446f + way * 48f
        val running = time > PlaceMotion.MOWER_START && time < PlaceMotion.MOWER_END
        val vibration = if (running) sin(time * 90) * 0.5f else 0f
        val pull = if (PlaceMotion.mowerPulls.any { time >= it && time < it + 0.3f }) -1.5f else 0f
        return Scene(mapOf("home" to home, "mower" to Pose(dx = x + pull, dy = vibration)), mownTo = x - 9)
    }

    private fun farm(rare: Boolean, time: Float): Scene {
        val cock = if (rare) 0f else calls(time, listOf(0.05f to 0.17f, 0.28f to 0.2f, 0.54f to 0.16f, 0.75f to 1.3f))
        val cow = if (rare) calls(time, listOf(PlaceMotion.cowCall)) * 0.6f else 0f
        return Scene(mapOf("cock" to grow(cock), "cow" to grow(cow)))
    }

    /** The church bell swings and its strokes rise as notes, or the wedding march shakes the church while hearts rise. */
    private fun village(rare: Boolean, t: Float?, time: Float): Scene {
        val church = when {
            t == null -> Pose(pivotX = 462f, pivotY = 424f)
            rare -> {
                val struck = PlaceMotion.weddingNotes.lastOrNull { time >= it.first }?.first
                val sway = if (struck == null) 0f else exp(-(time - struck) * 4)
                Pose(sx = 1 + sway * 0.03f, sy = 1 + sway * 0.07f, pivotX = 462f, pivotY = 424f)
            }
            else -> Pose(angle = ring(time, PlaceMotion.churchStrokes) * 1.6f, pivotX = 462f, pivotY = 424f)
        }
        val groups = mutableMapOf("church" to church)
        if (rare) for ((index, beat) in listOf(1, 4, 6).withIndex()) {
            val age = time - (0.05f + beat * 0.52f)
            val up = (age / 2.6f).coerceIn(0f, 1f)
            groups["heart$index"] = Pose(
                dx = sin(up * 3) * 3, dy = 26 - 26 * up * (2 - up),
                alpha = if (age < 0) 0f else minOf(1f, age * 1.6f),
            )
        }
        return Scene(groups, notes = if (rare) emptyList() else churchNotes(t))
    }

    /** The owl puffs itself up, or the wolf howls in the moonlight. */
    private fun forest(rare: Boolean, t: Float?, time: Float): Scene {
        val owl = if (rare) 0f else calls(time, PlaceMotion.owlCalls)
        if (!rare) return Scene(mapOf("owl" to grow(owl)))
        val howl = calls(time, listOf(PlaceMotion.wolfCall))
        val wolf = Pose(angle = -5 * howl + sin(time * 27) * 0.5f * howl, sy = 1 + 0.09f * howl, pivotX = 236f, pivotY = 512f)
        val arcs = List(3) { index ->
            val from = 0.15f + index * 0.45f
            val phase = (time - from).mod(1.35f) / 1.35f
            val seen = t != null && time > from && time < PlaceMotion.wolfCall.second
            Arc(7 + phase * 30, if (seen) sin(PI.toFloat() * phase).coerceAtLeast(0f) else 0f)
        }
        return Scene(mapOf("owl" to grow(owl), "wolf" to wolf), arcs = arcs)
    }

    /** The steam engine rolls into the station, or the express train rushes past it. */
    private fun town(rare: Boolean, t: Float?): Scene {
        val way = if (t != null && !rare) PlaceMotion.steam(t) else 1f
        val x = -531f * (1 - way)
        val groups = mutableMapOf("steam" to Pose(dx = x))
        if (rare) groups["express"] = Pose(dx = if (t != null) (t - PlaceMotion.EXPRESS_PASS) * 820 else 0f)
        return Scene(groups, smoke = if (t != null && !rare) smoke(t, x) else emptyList())
    }

    private fun smoke(t: Float, engineX: Float): List<Puff> {
        val slots = arrayOfNulls<Puff>(SMOKE_PUFFS)
        PlaceMotion.steamPuffs.filter { it <= t && t - it < 1.8f }.takeLast(SMOKE_PUFFS).forEachIndexed { slot, at ->
            val engine = 623 - 531 * (1 - PlaceMotion.steam(at))
            slots[slot] = puff(t - at, engine - (t - at) * 14, 860 - (t - at) * 34, 9f)
        }
        // Standing in the station it lets off steam once more, and it whistles twice before.
        if (t > PlaceMotion.STEAM_STOP) slots[SMOKE_PUFFS - 1] = puff((t - PlaceMotion.STEAM_STOP) * 1.2f, 631f, 892f, 16f)
        if ((t > 0.05f && t < 0.4f) || (t > 0.55f && t < 2f)) slots[0] = puff(0.25f + sin(t * 40) * 0.03f, 599 + engineX, 858f, 14f)
        return slots.filterNotNull()
    }

    /** A puff that is [age] seconds old; null before its birth and once it is gone. */
    private fun puff(age: Float, x: Float, y: Float, growth: Float): Puff? =
        if (age >= 0 && age < 1.8f) Puff(x, y, 5 + age * growth, 0.85f * (1 - age / 1.8f)) else null

    /** The alphorn plays on the mountain, or a thunderstorm with rain and lightning comes over it. */
    private fun mountains(rare: Boolean, t: Float?): Scene {
        if (!rare) return Scene(emptyMap(), notes = hornNotes(t))
        val since = if (t == null) -1f else t - PlaceMotion.LIGHTNING
        val flash = (since >= 0 && since < 0.12f) || (since > 0.2f && since < 0.5f) || (since > 2 && since < 2.15f)
        return Scene(mapOf("bolt" to Pose(alpha = if (flash) 1f else 0f)), rain = rain(t))
    }

    /** Only the drops that left the cloud after the rain began are seen. */
    private fun rain(t: Float?): List<Drop> {
        if (t == null || t < 0) return emptyList()
        val wet = minOf(1f, t / PlaceMotion.RAIN_IN, (PlaceMotion.RAIN - t) / PlaceMotion.RAIN_OUT).coerceAtLeast(0f)
        return (0 until RAIN_DROPS).mapNotNull { index ->
            val lasts = 0.6f + 0.25f * part(index * 0.37f)
            val fallen = part(t / lasts + part(index * 0.56984f))
            val alpha = minOf(1f, (1 - fallen) * 7) * wet * 0.9f
            if (t - fallen * lasts < 0 || alpha <= 0) return@mapNotNull null
            val ground = 590 + 120 * part(index * 0.31f)
            Drop(722 + 146 * part(index * 0.754877f) - 24 * fallen, 438 + (ground - 438) * fallen.pow(1.25f), alpha)
        }
    }

    /** The ship comes in and blows its horn, or an aeroplane flies over the whole map. */
    private fun sea(rare: Boolean, t: Float?): Scene {
        val way = if (t != null) ((t + 0.9f) / 3).coerceIn(0f, 1f) else 1f
        val eased = 1 - (1 - way) * (1 - way)
        val blowing = t != null && !rare && t > PlaceMotion.HORN_START && t < PlaceMotion.HORN_END
        val swell = if (t != null) exp(-(t - 1.3f).pow(2) * 2) + exp(-(t - 3.8f).pow(2) * 2) else 0f
        val ship = Pose(
            dx = -190 * (1 - eased) + if (blowing) sin(t!! * 70) * 0.7f else 0f, dy = 40 * (1 - eased) - swell * 7,
            angle = swell * 2.5f, pivotX = SHIP_X, pivotY = SHIP_Y,
        )
        val groups = mutableMapOf("ship" to ship)
        if (rare) {
            val d = (t ?: PlaceMotion.AEROPLANE_PASS) - PlaceMotion.AEROPLANE_PASS
            val size = 1.2f + 1.5f / (1 + d * d * 1.4f)
            groups["plane"] = Pose(dx = 430 + d * 330, dy = 250 - d * 70, angle = -12f, sx = size, sy = size, pivotX = 0f, pivotY = 0f)
        }
        val horn = if (t == null || rare) emptyList() else (0 until HORN_PUFFS).mapNotNull { index ->
            val age = t - PlaceMotion.HORN_START - index * 0.33f
            puff(age, SHIP_X - 10 - age * 10, SHIP_Y - 56 - age * 26, 13f)
        }
        return Scene(groups, horn = horn)
    }

    /** A struck tone as it is heard (when, how high in steps, written length in eighths) and how far its note drifts sideways. */
    private class Stroke(val start: Float, val step: Int, val eighths: Int, val drift: Float)

    /** Somebody rings twice at the door: a short high tone and a longer low one. */
    private fun doorNotes(t: Float?): List<Note> {
        val lowest = PlaceMotion.doorBell.minOf { it.second }
        // The later a stroke, the farther right its note goes.
        val strokes = PlaceMotion.doorBell.mapIndexed { index, (start, pitch) ->
            Stroke(start, step(pitch, lowest), eighths = if (index % 2 == 1) 4 else 2, drift = start * 24 - 22)
        }
        return bellNotes(t, strokes, RankMap.boxes[0].width, 488f, 531f)
    }

    /** The church bell strikes the same long tone three times. */
    private fun churchNotes(t: Float?): List<Note> =
        bellNotes(
            t, PlaceMotion.churchStrokes.mapIndexed { index, start -> Stroke(start, step = 0, eighths = 4, drift = (index - 1) * 22f) },
            RankMap.boxes[2].width, 452f, 372f,
        )

    /** One note per stroke: they fan out from [fromX], [fromY] and rise, sized for a camera [width] wide. */
    private fun bellNotes(t: Float?, strokes: List<Stroke>, width: Float, fromX: Float, fromY: Float): List<Note> {
        if (t == null) return emptyList()
        return strokes.mapNotNull { stroke ->
            val end = stroke.start + 2.4f
            if (t < stroke.start || t >= end) return@mapNotNull null
            val age = t - stroke.start
            val rise = rise(age, 0.7f)
            val size = width * 0.0034f
            val lift = width * 0.012f * t
            Note(
                x = fromX + stroke.drift * rise,
                y = fromY - (size * (8 + 4 * stroke.step) + lift) * rise,
                angle = sin(t * 3) * 5, scale = size * (0.5f + 0.5f * minOf(1f, age / 0.35f)),
                alpha = minOf(1f, age / 0.12f, (end - t) / 0.6f), step = stroke.step, eighths = stroke.eighths,
            )
        }
    }

    /** One melody that drifts away to the left of its mountain; the echo follows from the other one, smaller and paler. */
    private fun hornNotes(t: Float?): List<Note> {
        if (t == null) return emptyList()
        val lowest = PlaceMotion.alphornNotes.minOf { it.overtone }.toFloat()
        val width = RankMap.boxes[5].width
        return listOf(false, true).flatMap { echo ->
            PlaceMotion.alphornNotes.mapNotNull { tone ->
                val start = tone.start + if (echo) PlaceMotion.ALPHORN_ECHO else 0f
                val end = minOf(start + 1.9f, 8.1f)
                if (t < start || t >= end) return@mapNotNull null
                val age = t - start
                val rise = rise(age, 0.35f)
                val strong = if (echo) 0.55f else 1f
                val size = width * 0.0034f * if (echo) 0.7f else 1f
                val step = step(tone.overtone.toFloat(), lowest)
                val lift = width * 0.004f * sin(t * 2.2f)
                Note(
                    x = (if (echo) 930f else 690f) - (if (echo) 85f else 118f) * age,
                    y = (if (echo) 402f else 468f) - (size * (8 + 4 * step) + lift) * rise,
                    angle = sin(t * 3) * 5, scale = size * (0.5f + 0.5f * minOf(1f, age / 0.2f)),
                    alpha = minOf(1f, age / 0.12f, (end - t) / 0.6f) * strong, step = step, eighths = tone.eighths,
                )
            }
        }
    }

    /** As on a staff: seven steps to the octave. */
    private fun step(pitch: Float, lowest: Float): Int = (7 * ln(pitch / lowest) / ln(2f)).roundToInt()

    private fun rise(age: Float, seconds: Float): Float = 1 - (1 - minOf(1f, age / seconds)).pow(3)

    /** Taller and a little wider, from the foot. */
    private fun grow(k: Float) = Pose(sx = 1 + k * 0.07f, sy = 1 + k * 0.16f)

    /** How far a call (start and length in seconds) has puffed somebody up at [t]. */
    private fun calls(t: Float, calls: List<Pair<Float, Float>>): Float {
        val (start, length) = calls.firstOrNull { (start, length) -> t >= start && t < start + length } ?: return 0f
        return abs(sin(PI.toFloat() * minOf(1f, (t - start) / length))).pow(0.4f)
    }

    /** The swinging after a stroke, dying away. */
    private fun ring(t: Float, strokes: List<Float>): Float =
        strokes.filter { t >= it }.fold(0f) { sum, at -> sum + exp(-(t - at) * 2.6f) * sin((t - at) * 13) }

    private fun part(x: Float): Float = x - floor(x)
}
