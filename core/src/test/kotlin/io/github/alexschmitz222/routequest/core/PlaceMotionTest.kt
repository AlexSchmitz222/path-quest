// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlaceMotionTest {
    private fun loudness(data: ShortArray, from: Float, to: Float): Double {
        val part = (maxOf(0f, from) * Sounds.RATE).toInt() until minOf(data.size, (to * Sounds.RATE).toInt())
        return sqrt(part.sumOf { data[it].toDouble() * data[it] } / part.count())
    }

    private fun loudestMoment(data: ShortArray) = (0 until data.size * 10 / Sounds.RATE - 3).maxBy { loudness(data, it / 10f, it / 10f + 0.3f) } / 10f + 0.15f

    @Test
    fun `the engine starts at the edge, never rolls back and stops at the station`() {
        assertEquals(0f, PlaceMotion.steam(0f))
        assertEquals(1f, PlaceMotion.steam(PlaceMotion.STEAM_STOP), 0.001f)
        assertEquals(1f, PlaceMotion.steam(99f), 0.001f)
        val way = (0..60).map { PlaceMotion.steam(it / 10f) }
        assertTrue(way.zipWithNext().all { (a, b) -> b >= a })
    }

    @Test
    fun `every puff takes the engine the same way, the last ones slowly`() {
        val puffs = PlaceMotion.steamPuffs
        val steps = puffs.zipWithNext { a, b -> PlaceMotion.steam(b) - PlaceMotion.steam(a) }
        assertTrue(steps.all { abs(it - steps.first()) < 0.001f })
        assertTrue(puffs[19] - puffs[18] > 2 * (puffs[1] - puffs[0]))
    }

    @Test
    fun `trains and aeroplanes are loudest when they pass`() {
        assertEquals(PlaceMotion.EXPRESS_PASS, loudestMoment(Sounds.place(4, rare = true)), 0.3f)
        assertEquals(PlaceMotion.AEROPLANE_PASS, loudestMoment(Sounds.place(6, rare = true)), 0.7f)
    }

    @Test
    fun `the notes of the wedding song follow each other without a gap or an overlap`() {
        val notes = PlaceMotion.weddingNotes
        assertTrue(notes.zipWithNext().all { (a, b) -> abs(a.first + a.second - b.first) < 0.001f })
        assertTrue(notes.last().first + notes.last().second < Sounds.place(2, rare = true).size.toFloat() / Sounds.RATE)
    }

    @Test
    fun `the echo of the alphorn never falls on a tone of the melody`() {
        val starts = PlaceMotion.alphornNotes.map { it.start }
        assertTrue(starts.all { tone -> starts.all { abs(tone + PlaceMotion.ALPHORN_ECHO - it) > 0.2f } })
    }

    @Test
    fun `every tone of the alphorn has its written length and the melody fits into the sound`() {
        val tones = PlaceMotion.alphornNotes
        assertTrue(tones.zipWithNext().all { (a, b) -> abs(a.start + PlaceMotion.seconds(a) + 0.01f - b.start) < 0.001f })
        assertTrue(tones.last().start + PlaceMotion.seconds(tones.last()) + PlaceMotion.ALPHORN_ECHO < Sounds.place(5).size.toFloat() / Sounds.RATE)
    }

    @Test
    fun `horn, lightning and bells are heard at their moment`() {
        for ((data, at) in listOf(
            Sounds.place(6) to PlaceMotion.HORN_START, Sounds.place(5, rare = true) to PlaceMotion.LIGHTNING,
            Sounds.place(2) to PlaceMotion.churchStrokes[1], Sounds.place(0) to PlaceMotion.doorBell[2].first,
        )) assertTrue(loudness(data, at, at + 0.3f) > 1.2 * loudness(data, at - 0.3f, at), "at $at")
    }
}
