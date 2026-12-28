// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SetAsideTest : StorageTest() {
    private fun damage(name: String) = file(name).writeText("{")

    @Test fun `a damaged district is renamed and then empty`() {
        store.addLines("09182", setOf(line(1)))
        file("regions/09182.json.damaged").writeText("older")
        damage("regions/09182.json")
        store.setAside("regions/09182.json")
        assertFalse(file("regions/09182.json").exists())
        assertEquals("{", file("regions/09182.json.damaged").readText())
        assertEquals(emptySet(), store.region("09182").lines)
        assertEquals(emptyList(), store.regions())
    }

    @Test fun `the single files are renamed too`() {
        for (name in listOf("state.json", "pending.json", "recording.json")) {
            damage(name)
            store.setAside(name)
            assertFalse(file(name).exists(), name)
            assertTrue(file("$name.damaged").exists(), name)
        }
        assertEquals(State(), store.state())
    }

    @Test fun `other names do nothing`() {
        store.saveTrack(track())
        store.addWaiting(waiting())
        file("../x-${dir.name}").writeText("outside")
        val before = contents()
        for (name in listOf("../x-${dir.name}", "tracks/t1.json", "waiting/w1.json", "regions/../state.json", "regions/09182", "09182.json")) {
            store.setAside(name)
        }
        assertEquals(before, contents())
        assertTrue(file("../x-${dir.name}").delete())
    }

    @Test fun `a missing file does nothing`() {
        store.setAside("regions/09182.json")
        assertEquals(emptyMap(), contents())
    }
}
