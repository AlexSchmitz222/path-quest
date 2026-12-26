// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SoundsTest {
    private val all = mapOf("glow" to Sounds.glow(), "great glow" to Sounds.greatGlow()) + (0..6).associate { "place $it" to Sounds.place(it) } +
        (0..6).associate { "place $it, rare" to Sounds.place(it, rare = true) }

    @Test
    fun `every sound is loud enough, does not clip and neither starts nor ends with a click`() {
        for ((name, data) in all) {
            val peak = data.maxOf { abs(it.toInt()) } / 32767f
            assertTrue(peak in 0.45f..0.8f, "$name peak $peak")
            val loudness = sqrt(data.sumOf { it.toDouble() * it } / data.size) / 32767
            assertTrue(loudness > 0.02, "$name loudness $loudness")
            assertTrue(abs(data.first().toInt()) < 700 && abs(data.last().toInt()) < 100, "$name ends")
        }
    }

    @Test
    fun `no sound goes on for long`() {
        assertTrue(all.filterKeys { it.startsWith("place") }.values.all { it.size <= 10 * Sounds.RATE })
        assertEquals(((Sounds.GLOW_SECONDS + 1.2f) * Sounds.RATE).toInt(), all.getValue("glow").size)
    }

    @Test
    fun `the glow rises`() {
        val data = all.getValue("glow")
        fun crossings(from: Float, to: Float) = ((from * Sounds.RATE).toInt() until (to * Sounds.RATE).toInt()).count { (data[it] < 0) != (data[it + 1] < 0) }
        assertTrue(crossings(1.6f, 2.1f) > 1.5 * crossings(0f, 0.5f))
    }

    @Test
    fun `the church bell strikes three times alike`() {
        val data = Sounds.place(2)
        fun loudest(stroke: Int) = (0 until Sounds.RATE / 10).maxOf { abs(data[((0.02f + stroke * 1.1f) * Sounds.RATE).toInt() + it].toInt()) }
        assertTrue(loudest(1) in (loudest(0) * 0.9).toInt()..(loudest(0) * 1.3).toInt())
        assertTrue(loudest(2) in (loudest(1) * 0.9).toInt()..(loudest(1) * 1.1).toInt())
    }

    @Test
    fun `a sound is the same every time`() = assertContentEquals(Sounds.place(6), Sounds.place(6))

    @Test
    fun `there are seven places`() { assertFailsWith<IllegalArgumentException> { Sounds.place(7) } }
}
