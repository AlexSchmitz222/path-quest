// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.measureTime

class GlowTest {
    private val near = Glow.NEAR_METRES

    /** A straight road from [x], [y] of [length] metres to the east, in pieces of 100 m. */
    private fun road(x: Float, y: Float, length: Float) = FloatArray((length / 100).toInt() * 2 + 2) { i -> if (i % 2 == 0) x + i / 2 * 100f else y }

    private fun GlowNet.pieces() = rings.map { ring -> ring.toList().chunked(4).toSet() }

    @Test
    fun `metres go east and south from the middle`() {
        val (line) = Glow.metres(listOf(Line(RoadKind.STREET, listOf(4_800_000, 1_100_000, 4_801_000, 1_100_000))))
        assertTrue(abs((line[1] - line[3]) - 1112f) < 2f, "was ${line[1] - line[3]}")
        assertEquals(0f, line[0], 0.01f)
    }

    @Test
    fun `no roads give no net`() {
        assertNull(Glow.net(emptyList(), near))
        assertNull(Glow.net(listOf(floatArrayOf(1f, 1f)), near))
    }

    @Test
    fun `the middle lies where most road is`() {
        val net = assertNotNull(Glow.net(listOf(road(0f, 0f, 20_000f), road(100_000f, 0f, 5_000f)), near))
        assertTrue(net.midX < 20_000f, "was ${net.midX}")
    }

    @Test
    fun `the order and direction of the lines do not matter`() {
        val random = Random(1)
        val lines = List(200) { road(random.nextInt(60_000).toFloat(), random.nextInt(60_000).toFloat(), 500f) }
        val turned = lines.shuffled(random).map { line -> FloatArray(line.size) { i -> line[(line.size / 2 - 1 - i / 2) * 2 + i % 2] } }
        val a = assertNotNull(Glow.net(lines, near))
        val b = assertNotNull(Glow.net(turned, near))
        assertEquals(a.midX to a.midY, b.midX to b.midY)
        assertEquals(a.pieces(), b.pieces())
    }

    @Test
    fun `the same piece twice is drawn once`() {
        val net = assertNotNull(Glow.net(listOf(floatArrayOf(0f, 0f, 100f, 0f), floatArrayOf(100f, 0f, 0f, 0f)), near))
        assertEquals(1, net.rings.sumOf { it.size / 4 })
    }

    @Test
    fun `every ring starts where it says`() {
        for (n in 0..200) assertEquals(n, Glow.ring(Glow.distance(n, near) * 1.00001f + 0.01f, near))
    }

    @Test
    fun `a huge net is thinned quickly`() {
        val random = Random(3)
        val lines = List(100_000) {
            val x = random.nextFloat() * 500_000f
            val y = random.nextFloat() * 500_000f
            floatArrayOf(x, y, x + random.nextFloat() * 100f, y + random.nextFloat() * 100f)
        }
        lateinit var net: GlowNet
        val time = measureTime { net = assertNotNull(Glow.net(lines, near)) }
        assertTrue(net.rings.sumOf { it.size / 4 } <= 12_000, "was ${net.rings.sumOf { it.size / 4 }}")
        assertTrue(time.inWholeMilliseconds < 2000, "took $time")
    }

    @Test
    fun `a margin sets how wide the great glow ends`() {
        val net = assertNotNull(Glow.net(listOf(road(0f, 0f, 1_000f)), 526f, margin = 1.5f))
        val frame = assertNotNull(Glow.frame(net, true, 4.7f, 1f))
        assertEquals(1500f, frame.width, 1f)
        assertEquals(500f, frame.x, 1f)
        assertEquals(0f, frame.y, 1f)
    }

    @Test
    fun `a very dense net gets a coarser fine grid too`() {
        val lines = (0 until 201).flatMap { road ->
            val across = road * 60f
            listOf(
                FloatArray(402) { i -> if (i % 2 == 0) i / 2 * 60f else across },
                FloatArray(402) { i -> if (i % 2 == 0) across else i / 2 * 60f },
            )
        }
        val net = assertNotNull(Glow.net(lines, near))
        val pieces = net.rings.sumOf { it.size / 4 }
        assertTrue(pieces <= 25_000, "was $pieces")
    }

    @Test
    fun `a small net keeps the fine grid`() {
        val net = assertNotNull(Glow.net(listOf(floatArrayOf(0f, 0f, 52f, 0f, 52f, 68f)), near))
        assertEquals(
            setOf(listOf(0f, 0f, 45f, 0f), listOf(45f, 0f, 45f, 75f)),
            net.pieces().flatten().toSet(),
        )
    }

    @Test
    fun `one wave comes in the dark and ends`() {
        val net = assertNotNull(Glow.net(listOf(road(0f, 0f, 5_000f)), near))
        assertEquals(0f, assertNotNull(Glow.frame(net, false, 0f, 2f)).dark)
        assertEquals(1f, assertNotNull(Glow.frame(net, false, 1f, 2f)).dark)
        assertNull(Glow.frame(net, false, 3.3f, 2f))
    }

    @Test
    fun `the great glow zooms out without ever going back`() {
        val net = assertNotNull(Glow.net(listOf(road(0f, 0f, 20_000f), road(490_000f, 0f, 10_000f)), near))
        val frames = generateSequence(0f) { it + 0.05f }.takeWhile { it < Glow.GREAT_SECONDS }.mapNotNull { Glow.frame(net, true, it, 2f) }.toList()
        assertEquals(near, frames.first().width, 1f)
        assertEquals(550_000f, frames.last().width, 100f)
        assertTrue(frames.zipWithNext().all { (a, b) -> b.width >= a.width && b.fronts.single() >= a.fronts.single() })
    }

    @Test
    fun `the great glow of a single area sends three waves`() {
        val net = assertNotNull(Glow.net(listOf(road(0f, 0f, 3_000f)), near))
        assertEquals(3, assertNotNull(Glow.frame(net, true, 2f, 2f)).fronts.size)
    }

    @Test
    fun `light follows the wave and stays behind it`() {
        val wave = GlowFrame(1f, 0f, 0f, near, listOf(1000f), 100f, 0f)
        assertEquals(0f, Glow.light(wave, 2000f))
        assertEquals(0.28f, Glow.light(wave, 0f))
        assertEquals(1f, Glow.light(GlowFrame(1f, 0f, 0f, near, listOf(1000f), 100f, 1f), 2000f))
    }
}
