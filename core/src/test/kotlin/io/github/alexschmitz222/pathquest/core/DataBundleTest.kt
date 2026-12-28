// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DataBundleTest : StorageTest() {
    private val targetDir = folder()
    private val target = DataStore(targetDir)

    private fun fill() {
        store.setPending(pending())
        store.addLines("AT-704", setOf(line(5, RoadKind.RAIL)))
        store.setDone("09182", mapOf("09182132" to AreaSum(streetMeters = 40.0)))
        store.addStickers(setOf("recordings-1"))
        store.saveTrack(track())
        store.addWaiting(waiting())
    }

    @Test fun `an import into an empty folder gives the same data`() {
        fill()
        val text = DataBundle.export(store, includeTracks = true)
        assertNull(store.pending())
        DataBundle.import(target, text, includeTracks = true)
        assertEquals(store.state().copy(lastRecording = 0), target.state())
        assertEquals(store.regions(), target.regions())
        for (id in store.regions()) assertEquals(store.region(id), target.region(id))
        assertEquals(store.tracks(), target.tracks())
        assertEquals(emptyList(), target.waiting())
    }

    @Test fun `a second import changes nothing`() {
        fill()
        val text = DataBundle.export(store, includeTracks = true)
        DataBundle.import(target, text, includeTracks = true)
        val first = contents(targetDir)
        DataBundle.import(target, text, includeTracks = true)
        assertEquals(first, contents(targetDir))
    }

    @Test fun `merging takes the larger values and keeps own tracks`() {
        fill()
        target.writeState(State(Totals(recordings = 5, meters = 10.0, streak = 4, bestStreak = 4, lastActiveDay = 20800), setOf("night-1"), 9))
        target.addLines("09182", setOf(line(9)))
        target.setDone("09182", mapOf("09182132" to AreaSum(streetMeters = 90.0)))
        target.saveTrack(track().copy(name = "own"))
        DataBundle.import(target, DataBundle.export(store, includeTracks = true), includeTracks = true)
        val state = target.state()
        assertEquals(Totals(5, 1000.0, 1000.0, 1, 1, 4, 20812, night = false, border = true), state.totals)
        assertEquals(setOf("night-1", "recordings-1"), state.stickers)
        assertEquals(9, state.lastRecording)
        assertEquals(setOf(line(1), line(9)), target.region("09182").lines)
        assertEquals(90.0, target.region("09182").done.getValue("09182132").streetMeters)
        assertEquals("own", target.tracks().single().name)
    }

    @Test fun `tracks are left out unless asked for`() {
        fill()
        val text = DataBundle.export(store, includeTracks = false)
        assertFalse("Höhe" in text)
        assertTrue("\"tracks\":[]" in text)
    }

    @Test fun `an import without tracks brings everything else`() {
        fill()
        val text = DataBundle.export(store, includeTracks = true)
        DataBundle.import(target, text, includeTracks = false)
        assertEquals(emptyList(), target.tracks())
        assertEquals(store.regions(), target.regions())
        assertEquals(store.state().totals, target.state().totals)
        // Asked again, they can still come.
        DataBundle.import(target, text, includeTracks = true)
        assertEquals(store.tracks(), target.tracks())
    }

    @Test fun `an import without tracks keeps the own ones`() {
        fill()
        target.saveTrack(track("own"))
        DataBundle.import(target, DataBundle.export(store, includeTracks = true), includeTracks = false)
        assertEquals("own", target.tracks().single().id)
    }

    @Test fun `the number of tracks is known before the import`() {
        fill()
        store.saveTrack(track("t2"))
        assertEquals(2, DataBundle.trackCount(DataBundle.export(store, includeTracks = true)))
        assertEquals(0, DataBundle.trackCount(DataBundle.export(store, includeTracks = false)))
        assertFailsWith<JsonException> { DataBundle.trackCount("[") }
        assertTrue(assertFailsWith<StorageException> { DataBundle.trackCount("""{"format":"path-quest-data","version":2}""") }.newer)
    }

    @Test fun `a damaged third region changes nothing`() {
        fill()
        store.addLines("09162", setOf(line(2)))
        val text = DataBundle.export(store, includeTracks = true).replace("\"region\":\"AT-704\"", "\"region\":7")
        target.addLines("09182", setOf(line(9)))
        val before = contents(targetDir)
        assertFailsWith<JsonException> { DataBundle.import(target, text, includeTracks = true) }
        assertEquals(before, contents(targetDir))
    }

    @Test fun `foreign ids are refused and nothing is written`() {
        fill()
        val text = DataBundle.export(store, includeTracks = true)
        val bad = listOf("../x", "at-704", "AT-").map { text.replace("\"region\":\"AT-704\"", "\"region\":\"$it\"") } +
            text.replace("\"id\":\"t1\"", "\"id\":\"../x\"")
        for (changed in bad) {
            assertTrue(changed != text)
            assertFailsWith<JsonException> { DataBundle.import(target, changed, includeTracks = true) }
        }
        assertEquals(emptyMap(), contents(targetDir))
    }

    @Test fun `another format or a newer version is refused`() {
        assertFailsWith<JsonException> { DataBundle.import(target, """{"format":"plate-quest-data","version":1}""", includeTracks = true) }
        assertFailsWith<JsonException> { DataBundle.import(target, "[", includeTracks = true) }
        val newer = assertFailsWith<StorageException> {
            DataBundle.import(target, """{"format":"path-quest-data","version":2}""", includeTracks = true)
        }
        assertTrue(newer.newer)
        assertEquals(emptyMap(), contents(targetDir))
    }

    @Test fun `a damaged local file stops the import before the first write`() {
        fill()
        val text = DataBundle.export(store, includeTracks = true)
        targetDir.resolve("regions").mkdirs()
        targetDir.resolve("regions/AT-704.json").writeText("{")
        val before = contents(targetDir)
        assertFailsWith<StorageException> { DataBundle.import(target, text, includeTracks = true) }
        assertEquals(before, contents(targetDir))
    }

    @Test fun `the order of the parts does not matter, and a district may come twice`() {
        fill()
        val map = Json.parse(DataBundle.export(store, includeTracks = true)) as Map<*, *>
        val twice = mapOf("version" to 1, "region" to "AT-704", "lines" to mapOf("rail" to listOf(line(8).e5)), "done" to emptyMap<String, Any>())
        val turned = map.entries.reversed().associate { (key, value) ->
            key to if (key == "regions") value as List<*> + twice else value
        }
        DataBundle.import(target, Json.write(turned), includeTracks = true)
        assertEquals(setOf(line(5, RoadKind.RAIL), line(8, RoadKind.RAIL)), target.region("AT-704").lines)
        assertEquals(store.region("09182"), target.region("09182"))
        assertEquals(store.tracks(), target.tracks())
    }

    @Test fun `a newer version is named as such, whatever its lists hold`() {
        val newer = assertFailsWith<StorageException> {
            val text = """{"tracks":[7],"regions":[{"version":1}],"format":"path-quest-data","version":2}"""
            DataBundle.import(target, text, includeTracks = true)
        }
        assertTrue(newer.newer)
        assertEquals(DataBundle.NAME, newer.file)
    }

    @Test fun `a missing list is refused`() {
        fill()
        val text = DataBundle.export(store, includeTracks = false)
        for (bad in listOf(text.replace(",\"tracks\":[]", ""), text.replace("\"tracks\":[]", "\"tracks\":{}"))) {
            assertTrue(bad != text)
            assertFailsWith<JsonException> { DataBundle.import(target, bad, includeTracks = true) }
        }
        assertEquals(emptyMap(), contents(targetDir))
    }

    @Test fun `a damaged track at the end changes nothing`() {
        fill()
        store.saveTrack(track("t2"))
        val text = DataBundle.export(store, includeTracks = true)
        val bad = text.replace("\"id\":\"t2\"", "\"id\":2")
        assertTrue(bad != text)
        assertFailsWith<JsonException> { DataBundle.import(target, bad, includeTracks = true) }
        assertEquals(emptyMap(), contents(targetDir))
    }
}
