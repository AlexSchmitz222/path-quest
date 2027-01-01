// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RankMapTest {
    private val shapes = RankMap.parse(File("../app/src/main/assets/rank_map.tsv").readText())

    private val groups = setOf(
        "home", "mower", "cock", "cow", "church", "heart0", "heart1", "heart2", "owl", "wolf", "steam", "express", "bolt", "ship", "plane",
    )

    /** The names of the colour table, and those taken from the theme. */
    private val paints = setOf(
        "card", "fold", "water", "shore", "field", "field2", "tree", "tree2", "wall", "wall2", "roof", "roof2", "rock", "rock2",
        "snow", "moon", "glow", "rain", "mown", "got", "road", "app", "ink",
    )

    @Test
    fun `the drawing is read completely`() {
        assertEquals(473, shapes.size)
        assertTrue(shapes.all { it.path.startsWith("M") })
        assertEquals(groups, shapes.mapNotNull { it.group }.toSet())
    }

    @Test
    fun `every paint of the drawing is known`() {
        val unknown = shapes.map { it.paint }.filterNot { it in paints || Regex("#[0-9a-f]{6}").matches(it) }
        assertEquals(emptyList<String>(), unknown.distinct())
    }

    @Test
    fun `every rank but the last one has one main road`() {
        val mains = shapes.filter { it.part == MapPart.MAIN }.groupingBy { it.rank!! }.eachCount()
        assertEquals((0..5).associateWith { 1 }, mains)
    }

    @Test
    fun `roads of earlier ranks are coloured, those of later ranks are not`() {
        assertEquals(1f, RankMap.coloured(1, 0, 4, 2, 0.5f))
        assertEquals(0f, RankMap.coloured(3, 0, 4, 2, 0.5f))
    }

    @Test
    fun `the side roads of the own rank fill one after the other, the main road with the share`() {
        assertEquals(listOf(1f, 1f, 0f, 0.5f), List(4) { RankMap.coloured(2, it, 4, 2, 0.5f) })
    }

    @Test
    fun `a tap on a landmark means its rank`() {
        val named = setOf("home", "cock", "church", "owl", "steam", "ship")
        val drawn = shapes.filter { it.group in named }
        assertEquals(setOf(0, 1, 2, 3, 4, 6), drawn.map { it.rank!! }.toSet())
        for (shape in drawn) {
            // Every path begins with "M" and a point of the landmark.
            val (x, y) = Regex("[0-9.]+").findAll(shape.path).map { it.value.toFloat() }.take(2).toList()
            assertEquals(shape.rank, RankMap.place(x, y, reach = 5f, rank = 6), shape.path)
        }
        // The mountains have no group.
        assertEquals(5, RankMap.place(800f, 500f, reach = 0f, rank = 6))
    }

    @Test
    fun `a tap beside a landmark means the nearest one within reach`() {
        assertEquals(1, RankMap.place(660f, 500f, reach = 20f, rank = 4))
        assertEquals(0, RankMap.place(470f, 500f, reach = 70f, rank = 6))
        assertEquals(2, RankMap.place(470f, 480f, reach = 70f, rank = 6))
    }

    @Test
    fun `a tap anywhere else, and on what is still to come, means the own rank`() {
        assertEquals(4, RankMap.place(660f, 500f, reach = 5f, rank = 4))
        assertEquals(2, RankMap.place(260f, 450f, reach = 20f, rank = 2))
        assertEquals(0, RankMap.place(600f, 480f, reach = 20f, rank = 0))
    }

    @Test
    fun `the rare guest comes every fourth time and never twice in a row`() {
        assertFalse(RankMap.rare(true, 0f))
        assertTrue(RankMap.rare(false, 0.24f))
        assertFalse(RankMap.rare(false, 0.25f))
    }
}
