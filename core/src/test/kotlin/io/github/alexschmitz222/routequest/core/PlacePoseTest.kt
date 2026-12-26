// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlacePoseTest {
    private fun pose(rank: Int, rare: Boolean, t: Float?, group: String) = PlacePose.of(rank, rare, t).groups.getValue(group)

    private fun assertClose(expected: Float, actual: Float, tolerance: Float = 0.01f) =
        assertTrue(abs(expected - actual) <= tolerance, "expected $expected, was $actual")

    @Test
    fun `the steam engine comes from the left and stands still for the express train`() {
        assertClose(-531f, pose(4, false, 0f, "steam").dx)
        assertClose(0f, pose(4, false, 5.4f, "steam").dx)
        assertClose(0f, pose(4, true, 1f, "steam").dx)
    }

    @Test
    fun `the express train is in the middle when it passes`() {
        assertClose(0f, pose(4, true, 1.7f, "express").dx)
        assertClose(-410f, pose(4, true, 1.2f, "express").dx)
    }

    @Test
    fun `only the steam engine smokes`() {
        assertTrue(PlacePose.of(4, true, 2f).smoke.isEmpty())
        assertTrue(PlacePose.of(4, false, 2f).smoke.size in 1..12)
    }

    @Test
    fun `the aeroplane is overhead at its moment`() {
        val plane = pose(6, true, 2.4f, "plane")
        assertClose(430f, plane.dx)
        assertClose(250f, plane.dy)
        assertClose(-12f, plane.angle)
        assertClose(2.7f, plane.sx)
    }

    @Test
    fun `the ship comes in before it blows its horn`() {
        assertClose(-190f, pose(6, false, -1f, "ship").dx)
        assertClose(0f, pose(6, false, null, "ship").dx)
    }

    @Test
    fun `lightning flashes and is dark in the still picture`() {
        assertEquals(1f, pose(5, true, 0.65f, "bolt").alpha)
        assertEquals(0f, pose(5, true, 0.75f, "bolt").alpha)
        assertEquals(0f, pose(5, true, null, "bolt").alpha)
    }

    @Test
    fun `notes are seen only with the bells and the alphorn, never with a guest`() {
        assertEquals(2, PlacePose.of(0, false, 0.6f).notes.size)
        assertEquals(0, PlacePose.of(0, true, 0.6f).notes.size)
        assertEquals(0, PlacePose.of(0, false, null).notes.size)
        assertEquals(0, PlacePose.of(2, true, 2.3f).notes.size)
        for (rank in listOf(1, 3, 4, 6)) assertEquals(0, PlacePose.of(rank, false, 1f).notes.size, "rank $rank")
    }

    @Test
    fun `the church bell has one long note of the same height per stroke`() {
        assertEquals(1, PlacePose.of(2, false, 0.5f).notes.size)
        val notes = PlacePose.of(2, false, 2.3f).notes
        assertEquals(listOf(0, 0, 0), notes.map { it.step })
        assertEquals(listOf(4, 4, 4), notes.map { it.eighths })
        assertEquals(0, PlacePose.of(2, false, PlacePose.seconds(2, false)).notes.size)
    }

    @Test
    fun `the notes of the door bell show the two pitches and lengths that are heard`() {
        val notes = PlacePose.of(0, false, 2.2f).notes
        assertEquals(listOf(2, 0, 2, 0), notes.map { it.step })
        assertEquals(listOf(2, 4, 2, 4), notes.map { it.eighths })
    }

    @Test
    fun `the alphorn has one note per tone and a pale echo`() {
        assertEquals(2, PlacePose.of(5, false, 0.5f).notes.size)
        val notes = PlacePose.of(5, false, 1.6f).notes
        assertEquals(7, notes.size)
        // The echo stands at the right mountain, and even when fully there it is pale.
        val echo = notes.filter { it.x > 800 }
        assertEquals(3, echo.size)
        assertTrue(echo.all { it.alpha <= 0.55f })
        assertEquals(0, PlacePose.of(5, false, 8.15f).notes.size)
    }

    @Test
    fun `the notes of the alphorn stand as high as their tones`() {
        // The left mountain without the newest tone, which is still rising.
        val y = PlacePose.of(5, false, 1.6f).notes.filter { it.x <= 690 }.dropLast(1).map { it.y }
        assertEquals(3, y.size)
        assertClose(3f / 5, (y[0] - y[1]) / (y[0] - y[2]))
    }

    @Test
    fun `it rains only in the thunderstorm`() {
        for (t in listOf(0f, 6.4f)) assertTrue(PlacePose.of(5, true, t).rain.none { it.alpha > 0 }, "at $t")
        val rain = PlacePose.of(5, true, 3f).rain
        assertEquals(36, rain.size)
        assertTrue(rain.all { it.alpha > 0 && it.y in 438f..710f })
        assertTrue(PlacePose.of(5, true, null).rain.isEmpty())
        assertTrue(PlacePose.of(5, false, 3f).rain.isEmpty())
    }

    @Test
    fun `every scene can be drawn at every moment`() {
        for (rank in 0..6) for (rare in listOf(false, true)) {
            val length = PlacePose.seconds(rank, rare)
            val moments = generateSequence(-1f) { it + 0.05f }.takeWhile { it <= length }.map<Float, Float?> { it } + sequenceOf(null)
            for (t in moments) {
                val scene = PlacePose.of(rank, rare, t)
                val values = scene.groups.values.flatMap { listOf(it.dx, it.dy, it.angle, it.sx, it.sy, it.alpha) } +
                    scene.notes.flatMap { listOf(it.x, it.y, it.angle, it.scale, it.alpha) } +
                    scene.rain.flatMap { listOf(it.x, it.y, it.alpha) } +
                    (scene.smoke + scene.horn).flatMap { listOf(it.x, it.y, it.radius, it.alpha) } +
                    scene.arcs.flatMap { listOf(it.radius, it.alpha) } + listOfNotNull(scene.mownTo)
                assertTrue(values.all(Float::isFinite), "rank $rank $rare at $t")
                val alphas = scene.groups.values.map { it.alpha } + scene.notes.map { it.alpha } + scene.rain.map { it.alpha } +
                    (scene.smoke + scene.horn).flatMap { listOf(it.alpha, it.radius) } + scene.arcs.flatMap { listOf(it.alpha, it.radius) }
                assertTrue(alphas.all { it >= 0 }, "rank $rank $rare at $t")
            }
        }
    }

    @Test
    fun `no sound goes on much longer than its scene`() {
        for (rank in 0..6) for (rare in listOf(false, true)) {
            val sound = Sounds.place(rank, rare).size.toFloat() / Sounds.RATE
            assertTrue(sound <= PlacePose.seconds(rank, rare) + 0.5f, "rank $rank $rare: $sound")
        }
    }
}
