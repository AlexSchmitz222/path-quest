// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StickersTest {
    private fun earned(totals: Totals = Totals(), municipalities: List<AreaProgress> = emptyList(), before: Set<String> = emptySet()) =
        Stickers.earned(totals, municipalities, before)

    private fun municipality(done: Double, total: Double?) = AreaProgress(
        "09182132", AreaSum(streetMeters = done), total?.let { AreaSum(streetMeters = it) },
    )

    @Test fun `nothing earns nothing`() {
        assertEquals(emptySet(), earned())
    }

    @Test fun `distance starts at exactly 10 km`() {
        assertTrue("distance-10" !in earned(Totals(meters = 9_999.0)))
        assertTrue("distance-10" in earned(Totals(meters = 10_000.0)))
    }

    @Test fun `a municipality at 95 percent earns all three`() {
        val ids = earned(municipalities = listOf(municipality(9_500.0, 10_000.0)))
        assertTrue(ids.containsAll(listOf("municipality-25", "municipality-50", "municipality-95")))
        assertTrue(earned(municipalities = listOf(municipality(9_500.0, null))).none { it.startsWith("municipality-") })
    }

    @Test fun `every family has its value`() {
        val totals = Totals(
            recordings = 2, meters = 3000.0, longestMeters = 2000.0, activeDays = 4, streak = 1, bestStreak = 3,
            night = true, border = false,
        )
        val municipalities = listOf(
            AreaProgress("a", AreaSum(streetMeters = 500.0, streets = 2), AreaSum(streetMeters = 2000.0)),
            AreaProgress("b", AreaSum(pathMeters = 499.0, streets = 1), null),
        )
        val values = StickerFamily.entries.map { Stickers.value(it, totals, municipalities) }
        assertEquals(listOf(2.0, 3.0, 2.0, 0.999, 3.0, 25.0, 1.0, 3.0, 4.0, 1.0, 0.0), values)
    }

    @Test fun `a sticker is never taken away`() {
        assertEquals(setOf("distance-500"), earned(before = setOf("distance-500")))
    }

    @Test fun `no next sticker without anything started`() {
        assertNull(Stickers.next(Totals(), emptyList(), emptySet()))
    }

    @Test fun `the next sticker is the closest one`() {
        val next = Stickers.next(Totals(recordings = 1, meters = 9_500.0), emptyList(), setOf("recordings-1"))!!
        assertEquals("distance-10", next.first.id)
        assertEquals(0.95, next.second, 1e-9)
    }

    @Test fun `a family with all steps reached is left out`() {
        val all = StickerFamily.RECORDINGS.steps.map { "recordings-$it" }.toSet()
        assertNull(Stickers.next(Totals(recordings = 600), emptyList(), all))
    }

    @Test fun `without the streak the second best is next`() {
        val totals = Totals(recordings = 1, bestStreak = 2)
        val earned = setOf("recordings-1")
        assertEquals("streak-3", Stickers.next(totals, emptyList(), earned)!!.first.id)
        assertEquals("recordings-10", Stickers.next(totals, emptyList(), earned, setOf(StickerFamily.STREAK))!!.first.id)
    }

    @Test fun `of two equally close the earlier one is next`() {
        val totals = Totals(meters = 5_000.0, longestMeters = 5_000.0)
        assertEquals("distance-10", Stickers.next(totals, emptyList(), emptySet())!!.first.id)
    }

    @Test fun `night and border are never next`() {
        assertNull(Stickers.next(Totals(night = true, border = true), emptyList(), emptySet()))
    }

    @Test fun `ids of newer versions are kept`() {
        assertTrue("future-1" in earned(before = setOf("future-1")))
    }

    @Test fun `ids are unique and found again`() {
        assertEquals(Stickers.all.size, Stickers.all.map { it.id }.toSet().size)
        assertTrue(Stickers.all.all { Stickers.of(it.id) == it })
        assertNull(Stickers.of("x"))
    }

    @Test fun `the highest earned sticker of each family, in the order of the families`() {
        val ids = setOf("night-1", "distance-10", "distance-100", "recordings-1", "streak-3", "gone-5")
        assertEquals(listOf("recordings-1", "distance-100", "streak-3", "night-1"), Stickers.highest(ids).map { it.id })
        assertEquals(emptyList(), Stickers.highest(emptySet()))
    }

    @Test fun `stored ids stay`() {
        assertEquals(
            listOf(
                "recordings", "distance", "longest", "network", "streets", "municipality", "visited", "streak", "days", "night",
                "border",
            ),
            StickerFamily.entries.map { it.id },
        )
        assertEquals("recordings-10", Sticker(StickerFamily.RECORDINGS, 10).id)
    }
}
