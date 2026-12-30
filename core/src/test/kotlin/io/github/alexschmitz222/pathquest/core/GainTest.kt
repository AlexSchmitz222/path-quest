// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GainTest {
    private val sticker = Sticker(StickerFamily.RECORDINGS, 1)

    @Test
    fun addsBothAndKeepsTheLaterRank() {
        val first = Gain(100.0, 1, listOf("09182"), listOf(sticker), 1, 1)
        val later = Gain(50.0, 2, listOf("09162"), rank = 2, recordings = 2)
        assertEquals(Gain(150.0, 3, listOf("09182", "09162"), listOf(sticker), 2, 3), first + later)
        assertEquals(1, (first + Gain()).rank)
        assertTrue((Gain() + Gain()).empty)
        assertFalse(Gain(recordings = 1).empty)
    }
}
