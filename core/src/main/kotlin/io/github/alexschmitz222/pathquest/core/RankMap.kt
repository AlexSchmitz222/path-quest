// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.math.hypot

/** The layers of the growing map, in the order of the words in rank_map.tsv. */
enum class MapPart { FOLD, GROUND, SIDE, MAIN, STAND, TOP }

/** One line of rank_map.tsv. [width] null means filled, otherwise the path is a line. */
class MapShape(
    val part: MapPart,
    val rank: Int?,
    /** Drawn only with (true) or only without (false) the rare guest. */
    val rare: Boolean?,
    /** Moves with this group of [PlacePose]. */
    val group: String?,
    /** Missing in the pale preview. */
    val landmark: Boolean,
    /** Where it stands: it grows from here. */
    val footX: Float?,
    val footY: Float?,
    val paint: String,
    val width: Float?,
    val round: Boolean,
    val dash: List<Float>,
    val path: String,
)

/** The square the camera shows: middle and width. */
class MapBox(val x: Float, val y: Float, val width: Float)

/** Where a landmark stands, as a rectangle. */
private class LandmarkArea(private val left: Float, private val top: Float, private val right: Float, private val bottom: Float) {
    /** 0 inside. */
    fun distance(x: Float, y: Float): Float = hypot(x - x.coerceIn(left, right), y - y.coerceIn(top, bottom))
}

/** The invented map that grows with every rank: what is drawn where and how far the roads are coloured. */
object RankMap {
    const val SIZE = 1000f

    /** The camera of every rank. */
    val boxes: List<MapBox> = listOf(
        MapBox(522f, 528f, 170f), MapBox(515f, 492f, 250f), MapBox(446f, 480f, 390f), MapBox(430f, 570f, 500f),
        MapBox(566f, 622f, 755f), MapBox(500f, 500f, 1000f), MapBox(500f, 500f, 1000f),
    )

    /** The landmark of every rank with what belongs to it. They do not overlap, and the house has room around it: it is the smallest. */
    private val areas = listOf(
        LandmarkArea(440f, 535f, 505f, 600f), LandmarkArea(568f, 441f, 650f, 528f), LandmarkArea(415f, 372f, 555f, 440f),
        LandmarkArea(193f, 370f, 330f, 525f), LandmarkArea(285f, 650f, 658f, 907f), LandmarkArea(680f, 415f, 1000f, 800f),
        LandmarkArea(60f, 44f, 180f, 116f),
    )

    private const val COLUMNS = 11

    fun parse(text: String): List<MapShape> = text.lineSequence()
        .filter { it.isNotBlank() && !it.startsWith("#") }
        .map(::shape)
        .toList()

    private fun shape(line: String): MapShape {
        val columns = line.split('\t')
        require(columns.size == COLUMNS) { "a map line has $COLUMNS columns, not ${columns.size}" }
        fun value(index: Int) = columns[index].takeIf { it != "-" }
        val foot = value(5)?.split(',')
        return MapShape(
            part = MapPart.valueOf(columns[0].uppercase()),
            rank = value(1)?.toInt(),
            rare = value(2)?.let { it == "1" },
            group = value(3),
            landmark = columns[4] == "1",
            footX = foot?.get(0)?.toFloat(),
            footY = foot?.get(1)?.toFloat(),
            paint = columns[6],
            width = value(7)?.toFloat(),
            round = columns[8] == "round",
            dash = value(9)?.split(',')?.map(String::toFloat).orEmpty(),
            path = columns[10],
        )
    }

    /** How far (0 to 1) road [index] of [count] of the roads of rank [road] is coloured. The main road is the last. */
    fun coloured(road: Int, index: Int, count: Int, rank: Int, share: Float): Float {
        val done = when {
            road < rank -> 1f
            road == rank -> share.coerceIn(0f, 1f)
            else -> 0f
        }
        // The side roads fill one after the other, the main road with the share itself.
        return if (index == count - 1) done else (done * count - index).coerceIn(0f, 1f)
    }

    /** Whose landmark a tap at [x], [y] means on the map of [rank]: the nearest one that is at most [reach] away, otherwise the own one. */
    fun place(x: Float, y: Float, reach: Float, rank: Int): Int =
        (0..rank).minBy { areas[it].distance(x, y) }.takeIf { areas[it].distance(x, y) <= reach } ?: rank

    /** Every fourth tap brings the rare guest, never twice in a row. [roll] is 0 to 1. */
    fun rare(last: Boolean, roll: Float): Boolean = !last && roll < 0.25f
}
