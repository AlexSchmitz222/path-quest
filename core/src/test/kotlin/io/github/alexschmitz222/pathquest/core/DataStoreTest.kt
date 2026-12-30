// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DataStoreTest : StorageTest() {
    private val hour = 60 * 60 * 1000L

    @Test fun `an empty folder gives empty values`() {
        assertEquals(State(), store.state())
        assertEquals(RegionData("09182", emptySet(), emptyMap()), store.region("09182"))
        assertEquals(emptyList(), store.regions())
        assertNull(store.pending())
        assertEquals(emptyList(), store.waiting())
        assertEquals(emptyList(), store.tracks())
        assertEquals(1, store.nextRecording())
        store.keepPending()
        store.discardPending()
        store.applyDeadlines(0, 0)
        assertEquals(emptyMap(), contents())
    }

    @Test fun `an open recording is seen without reading it`() {
        assertFalse(store.hasOpenRecording())
        store.saveOpenRecording(open(null))
        assertTrue(store.hasOpenRecording())
        store.deleteOpenRecording()
        assertFalse(store.hasOpenRecording())
    }

    @Test fun `the order of adding does not show in the file`() {
        val lines = listOf(line(2), line(1), line(0, RoadKind.PATH), Line(RoadKind.STREET, listOf(4778101, 1, 2, 3)))
        lines.forEach { store.addLines("09182", setOf(it)) }
        val first = file("regions/09182.json").readBytes()
        file("regions/09182.json").delete()
        lines.reversed().forEach { store.addLines("09182", setOf(it)) }
        assertContentEquals(first, file("regions/09182.json").readBytes())
    }

    @Test fun `removing a line leaves the rest`() {
        store.setPending(pending(lines = mapOf("09182" to setOf(line(1), line(2)))))
        store.keepPending()
        val state = store.state()
        store.removeLines("09182", setOf(line(1)))
        assertEquals(setOf(line(2)), store.region("09182").lines)
        assertEquals(state, store.state())
    }

    @Test fun `the same coordinates as street and rail are two lines`() {
        store.addLines("09182", setOf(line(1), line(1, RoadKind.RAIL)))
        assertEquals(2, store.region("09182").lines.size)
        store.removeLines("09182", setOf(line(1)))
        assertEquals(setOf(line(1, RoadKind.RAIL)), store.region("09182").lines)
    }

    @Test fun `removing a kind clears lines, sums and pending`() {
        store.addLines("09182", setOf(line(1), line(2, RoadKind.PATH)))
        store.setDone("09182", mapOf("09182132" to AreaSum(1.0, 2.0, 3.0, 4.0, 5)))
        store.setPending(pending(lines = mapOf("09182" to setOf(line(3), line(4, RoadKind.PATH)))))
        store.removeKind(RoadKind.PATH)
        assertEquals(setOf(line(1)), store.region("09182").lines)
        assertEquals(AreaSum(1.0, 2.0, 0.0, 4.0, 5), store.region("09182").done["09182132"])
        assertEquals(setOf(line(3)), store.pending()!!.lines["09182"])
    }

    @Test fun `removing a kind also takes it out of the open recording`() {
        val path = line(2, RoadKind.PATH)
        val open = open(track().segments).copy(lines = mapOf("09182" to setOf(line(1), path), "09162" to setOf(path)))
        store.saveOpenRecording(open)
        store.removeKind(RoadKind.PATH)
        assertEquals(open.copy(lines = mapOf("09182" to setOf(line(1)))), store.openRecording())
    }

    @Test fun `new road data replaces a region`() {
        store.addLines("09182", setOf(line(1)))
        val data = RegionData("09182", setOf(line(2)), mapOf("09182132" to AreaSum(streets = 1)))
        store.replaceRegion(data)
        assertEquals(data, store.region("09182"))
    }

    @Test fun `regions of other countries are stored`() {
        store.addLines("AT-704", setOf(line(1)))
        assertEquals(listOf("AT-704"), store.regions())
        assertEquals(setOf(line(1)), store.region("AT-704").lines)
    }

    @Test fun `ids that could leave the folder are refused`() {
        for (id in listOf("../x", "at-704", "AT-", "0918")) {
            assertFailsWith<IllegalArgumentException>(id) { store.addLines(id, setOf(line(1))) }
        }
        assertFailsWith<IllegalArgumentException> { store.saveTrack(track("../x")) }
        assertFailsWith<IllegalArgumentException> { store.addWaiting(waiting("a/b")) }
        assertFailsWith<IllegalArgumentException> { store.deleteTrack("..") }
        assertFailsWith<IllegalArgumentException> { store.setPending(pending(trackId = "../x")) }
        assertEquals(emptyMap(), contents())
    }

    @Test fun `a damaged state keeps everything as it is`() {
        store.setPending(pending())
        file("state.json").writeText("{")
        assertFailsWith<StorageException> { store.keepPending() }
        assertEquals("{", file("state.json").readText())
        assertTrue(file("pending.json").exists())
    }

    @Test fun `a damaged file is not overwritten`() {
        for (name in listOf("regions/09182.json", "waiting/w1.json", "tracks/t1.json")) {
            file(name).parentFile.mkdirs()
            file(name).writeText("")
        }
        assertFailsWith<StorageException> { store.addLines("09182", setOf(line(1))) }
        assertFailsWith<StorageException> { store.replaceRegion(RegionData("09182", emptySet(), emptyMap())) }
        assertFailsWith<StorageException> { store.removeKind(RoadKind.STREET) }
        assertFailsWith<StorageException> { store.addWaiting(waiting()) }
        assertFailsWith<StorageException> { store.saveTrack(track()) }
        for (name in contents().keys) assertEquals("", file(name).readText(), name)
    }

    @Test fun `everything is stored packed`() {
        store.addLines("09182", (0 until 1000).mapTo(mutableSetOf()) { line(it) })
        store.addStickers(setOf("night-1"))
        store.addWaiting(waiting())
        store.saveTrack(track())
        store.setPending(pending())
        for (name in listOf("state.json", "pending.json", "regions/09182.json", "waiting/w1.json", "tracks/t1.json")) {
            assertTrue(unpacked(name).startsWith("{"), name)
        }
        assertTrue(file("regions/09182.json").length() * 3 < unpacked("regions/09182.json").length)
    }

    @Test fun `a plain file is packed with the next change`() {
        file("regions").mkdirs()
        file("regions/09182.json").writeText(Json.write(UserDataJson.region(RegionData("09182", setOf(line(1)), emptyMap()))))
        store.addLines("09182", setOf(line(2)))
        assertTrue(unpacked("regions/09182.json").startsWith("{"))
        assertEquals(setOf(line(1), line(2)), store.region("09182").lines)
    }

    @Test fun `a cut off or changed packed file is damaged and stays`() {
        store.addLines("09182", setOf(line(1)))
        val whole = file("regions/09182.json").readBytes()
        val changed = whole.copyOf().also { it[it.size - 6] = (it[it.size - 6] + 1).toByte() } // in the checksum
        for (bytes in listOf(whole.copyOf(2), whole.copyOf(whole.size / 2), whole.copyOf(whole.size - 1), changed)) {
            file("regions/09182.json").writeBytes(bytes)
            assertFalse(assertFailsWith<StorageException> { store.region("09182") }.newer)
            assertFailsWith<StorageException> { store.addLines("09182", setOf(line(2))) }
            assertContentEquals(bytes, file("regions/09182.json").readBytes())
        }
    }

    @Test fun `adding to the pending recording joins the lines`() {
        store.addPending(mapOf("09182" to setOf(line(1))))
        assertEquals(emptyMap(), contents())
        store.setPending(pending(lines = mapOf("09182" to setOf(line(1)))))
        val summary = store.pending()!!.summary
        store.addPending(mapOf("09182" to setOf(line(1), line(2)), "09162" to setOf(line(3))))
        assertEquals(mapOf("09182" to setOf(line(1), line(2)), "09162" to setOf(line(3))), store.pending()!!.lines)
        assertEquals(summary, store.pending()!!.summary)
    }

    @Test fun `removing lines takes them out of the pending recording too`() {
        store.addLines("09182", setOf(line(1), line(2)))
        store.setPending(pending(lines = mapOf("09182" to setOf(line(1), line(3)))))
        store.removeLines("09182", setOf(line(1)))
        assertEquals(setOf(line(2)), store.region("09182").lines)
        assertEquals(setOf(line(3)), store.pending()!!.lines["09182"])
    }

    @Test fun `a damaged track is left out and named`() {
        store.saveTrack(track("t1"))
        file("tracks/t2.json").writeText("{")
        assertEquals(listOf("t1"), store.tracks().map { it.id })
        assertEquals(listOf(Unreadable("tracks/t2.json", newer = false)), store.unreadable())
        assertEquals("{", file("tracks/t2.json").readText())
        store.removeUnreadable("tracks/t2.json")
        assertEquals(setOf("tracks/t1.json"), contents().keys)
    }

    @Test fun `tracks can be read one after the other`() {
        store.saveTrack(track("t2"))
        store.saveTrack(track("t1"))
        file("tracks/t3.json").writeText("{")
        assertEquals(listOf("t1", "t2", "t3"), store.trackIds())
        assertEquals(track("t1"), store.track("t1"))
        assertNull(store.track("t3"))
        assertNull(store.track("t4"))
    }

    @Test fun `what a list shows of a track is remembered until the track changes`() {
        store.saveTrack(track("t1"))
        store.saveTrack(track("t2"))
        assertEquals(TrackInfo(track("t1")), store.trackInfo("t1"))
        // Not read again, or this would be noticed.
        file("tracks/t1.json").writeText("{")
        assertEquals(TrackInfo(track("t1")), store.trackInfo("t1"))

        store.saveTrack(track("t2").copy(name = "other"))
        assertEquals("other", store.trackInfo("t2")!!.name)
        store.deleteTrack("t2")
        assertNull(store.trackInfo("t2"))
        store.deleteAllTracks()
        assertNull(store.trackInfo("t1"))
    }

    @Test fun `tracks and waiting points that cannot be read are named apart`() {
        store.saveTrack(track("t1"))
        file("tracks/t2.json").writeText("{")
        file("waiting").mkdirs()
        file("waiting/w1.json").writeText("{")
        assertNull(store.trackInfo("t2"))
        assertEquals(listOf("tracks/t2.json"), store.unreadableTracks().map { it.file })
        assertEquals(listOf("waiting/w1.json"), store.unreadableWaiting().map { it.file })
        assertEquals(listOf("tracks/t2.json", "waiting/w1.json"), store.unreadable().map { it.file })
    }

    @Test fun `a waiting file of a newer app does not block recording`() {
        store.addWaiting(waiting("w1"))
        file("waiting/w2.json").writeText("""{"version":99}""")
        assertEquals(listOf("w1"), store.waiting().map { it.id })
        assertEquals(listOf(Unreadable("waiting/w2.json", newer = true)), store.unreadable())
        assertEquals(2, store.nextRecording())
    }

    @Test fun `an unreadable waiting file is deleted 30 days after its date`() {
        val day = 24 * hour
        val now = 1000 * day
        file("waiting").mkdirs()
        file("tracks").mkdirs()
        for ((name, age) in listOf("waiting/old.json" to 31, "waiting/new.json" to 1, "tracks/old.json" to 31)) {
            file(name).writeText("{")
            assertTrue(file(name).setLastModified(now - age * day))
        }
        store.applyDeadlines(now, 20812)
        assertEquals(setOf("waiting/new.json", "tracks/old.json"), contents().keys)
    }

    @Test fun `only unreadable files can be removed that way`() {
        store.setPending(pending())
        store.keepPending()
        store.saveTrack(track("t1"))
        val before = contents()
        store.removeUnreadable("state.json")
        store.removeUnreadable("../x")
        store.removeUnreadable("tracks/t1.json")
        assertEquals(before, contents())
    }

    @Test fun `the date of a region file says nothing`() {
        store.addLines("09182", setOf(line(1)))
        assertEquals(0, file("regions/09182.json").lastModified())
    }

    @Test fun `the date of waiting points names only their day`() {
        store.addWaiting(waiting(epochDay = 20812))
        assertEquals(20812 * 24 * hour, file("waiting/w1.json").lastModified())
    }

    @Test fun `the folders of regions and waiting points carry no date`() {
        store.addLines("09182", setOf(line(1)))
        store.addWaiting(waiting("w1"))
        store.addWaiting(waiting("w2"))
        for (folder in listOf("regions", "waiting")) assertEquals(0, file(folder).lastModified(), folder)
        store.removeWaiting("w1")
        assertEquals(0, file("waiting").lastModified())
    }

    @Test fun `a damaged recording that was set aside is deleted after 30 days`() {
        val day = 24 * hour
        val now = 1000 * day
        file("recording.json").writeText("{")
        file("recording.json").setLastModified(now - 29 * day)
        store.setAside("recording.json")
        store.applyDeadlines(now, 20812)
        assertEquals(setOf("recording.json.damaged"), contents().keys)
        store.applyDeadlines(now + day, 20812)
        assertTrue(contents().isEmpty())
    }

    @Test fun `deleting all tracks also deletes a damaged recording that was set aside`() {
        file("recording.json").writeText("{")
        store.setAside("recording.json")
        store.deleteAllTracks()
        assertTrue(contents().isEmpty())
    }

    @Test fun `keeping twice counts once`() {
        store.setPending(pending())
        store.keepPending()
        store.keepPending()
        assertEquals(1, store.state().totals.recordings)
        assertEquals(1000.0, store.state().totals.meters)
        assertEquals(1, store.state().lastRecording)
        assertEquals(setOf(line(1)), store.region("09182").lines)
        assertNull(store.pending())
    }

    @Test fun `the stickers and numbers of the pending recording are kept with it`() {
        store.addStickers(setOf("streets-1"))
        val done = mapOf("09182132" to AreaSum(streets = 1))
        store.setPending(pending().copy(stickers = setOf("recordings-1"), done = mapOf("09182" to done)))
        assertEquals(setOf("streets-1"), store.state().stickers)
        assertEquals(emptyMap(), store.region("09182").done)
        store.keepPending()
        assertEquals(setOf("streets-1", "recordings-1"), store.state().stickers)
        assertEquals(done, store.region("09182").done)
    }

    @Test fun `keeping a recording without numbers leaves those of the district`() {
        val done = mapOf("09182132" to AreaSum(streets = 1))
        store.setDone("09182", done)
        store.setPending(pending())
        store.keepPending()
        assertEquals(done, store.region("09182").done)
    }

    @Test fun `a crash before deleting the pending file counts once`() {
        store.setPending(pending())
        val saved = file("pending.json").readBytes()
        store.keepPending()
        file("pending.json").writeBytes(saved)
        store.keepPending()
        assertEquals(1, store.state().totals.recordings)
        assertNull(store.pending())
    }

    @Test fun `discarding removes only what belongs to the recording`() {
        store.addWaiting(waiting("w7", recording = 7))
        store.addWaiting(waiting("w8", recording = 8))
        store.saveTrack(track("t8"))
        store.saveTrack(track("other"))
        store.setPending(pending(recording = 8, trackId = "t8"))
        val state = store.state()
        store.discardPending()
        assertEquals(listOf("w7"), store.waiting().map { it.id })
        assertEquals(listOf("other"), store.tracks().map { it.id })
        assertNull(store.pending())
        assertEquals(state, store.state())
        assertEquals(emptyList(), store.regions())
    }

    @Test fun `a new pending recording keeps the old one`() {
        store.setPending(pending(recording = 1))
        store.setPending(pending(recording = 2))
        assertEquals(1, store.state().totals.recordings)
        assertEquals(setOf(line(1)), store.region("09182").lines)
        assertEquals(2, store.pending()!!.recording)
    }

    @Test fun `the next recording follows every number in use`() {
        store.addWaiting(waiting(recording = 9))
        assertEquals(10, store.nextRecording())
        store.setPending(pending(recording = 11))
        assertEquals(12, store.nextRecording())
        store.keepPending()
        assertEquals(12, store.nextRecording())
    }

    @Test fun `a pending recording is kept after 24 hours`() {
        val saved = 100 * 24 * hour
        store.setPending(pending(savedMillis = saved))
        store.applyDeadlines(saved + 24 * hour - 60_000, 20812)
        store.applyDeadlines(saved - 24 * hour, 20812)
        assertTrue(store.pending() != null)
        store.applyDeadlines(saved + 24 * hour, 20812)
        assertNull(store.pending())
        assertEquals(1, store.state().totals.recordings)
    }

    @Test fun `a pending recording from the far future is kept`() {
        store.setPending(pending(savedMillis = 100 * hour))
        store.applyDeadlines(0, 20812)
        assertNull(store.pending())
    }

    @Test fun `waiting points are deleted after 30 days`() {
        store.addWaiting(waiting("old", epochDay = 20812))
        store.addWaiting(waiting("future", epochDay = 20812 + 31))
        store.addWaiting(waiting("tomorrow", epochDay = 20812 + 30))
        store.applyDeadlines(0, 20812 + 29)
        assertEquals(listOf("old", "tomorrow"), store.waiting().map { it.id })
        store.applyDeadlines(0, 20812 + 30)
        assertEquals(listOf("tomorrow"), store.waiting().map { it.id })
    }

    @Test fun `deleting all tracks leaves the collection`() {
        store.addLines("09182", setOf(line(1)))
        store.saveTrack(track())
        file("tracks/write-1.tmp").writeText("x")
        store.deleteAllTracks()
        assertEquals(emptyList(), file("tracks").list()!!.toList())
        assertEquals(setOf(line(1)), store.region("09182").lines)
    }

    @Test fun `left over temporary files are ignored and removed with the deadlines`() {
        store.addLines("09182", setOf(line(1)))
        file("regions/x.tmp").writeText("{")
        file("regions/write-1.tmp").writeText("{")
        assertEquals(listOf("09182"), store.regions())
        store.applyDeadlines(0, 0)
        assertEquals(setOf("regions/09182.json", "regions/x.tmp"), contents().keys)
    }

    @Test fun `a failed write is reported and leaves the old content`() {
        store.addStickers(setOf("night-1"))
        val before = contents()
        dir.setWritable(false)
        try {
            val error = assertFailsWith<StorageException> { store.addStickers(setOf("night-2")) }
            assertTrue(error.failedWrite)
            assertEquals("state.json could not be written", error.message)
            assertEquals(StorageProblem.DENIED, error.problem)
            assertEquals("Permission denied", error.systemMessage)
        } finally {
            dir.setWritable(true)
        }
        assertEquals(before, contents())
    }

    @Test fun `a folder that cannot be created is a failed write`() {
        file("tracks").writeText("")
        assertTrue(assertFailsWith<StorageException> { store.saveTrack(track()) }.failedWrite)
    }

    @Test fun `a failed delete is reported`() {
        file("tracks/t1.json/inside").mkdirs()
        assertTrue(assertFailsWith<StorageException> { store.deleteTrack("t1") }.failedWrite)
        assertTrue(assertFailsWith<StorageException> { store.deleteAllTracks() }.failedWrite)
    }

    @Test fun `a file that cannot be opened is neither damaged nor overwritten`() {
        // A folder in its place.
        for (name in listOf("state.json", "recording.json", "tracks/t2.json", "waiting/w2.json")) file("$name/inside").mkdirs()
        store.saveTrack(track("t1"))
        for (read in listOf({ store.state() }, { store.openRecording() }, { store.saveOpenRecording(open(null)) })) {
            val error = assertFailsWith<StorageException> { read() }
            assertTrue(error.failedRead && !error.failedWrite && !error.newer)
            assertEquals("Is a directory", error.systemMessage)
        }
        assertTrue(file("recording.json").isDirectory)
        // The lists go on without it, and it is named.
        assertEquals(listOf("t1"), store.tracks().map { it.id })
        assertTrue(store.waiting().isEmpty())
        assertEquals(listOf("tracks/t2.json", "waiting/w2.json"), store.unreadable().map { it.file })
    }

    private fun open(track: List<Segment>?) = OpenRecording(
        3, Movement.BIKE, 20812, 0, 10.0, 5, night = false, inside = true, outside = false, lines = emptyMap(), track = track,
        countedUntil = 0, points = emptyList(),
    )

    @Test fun `without tracks the open recording keeps none either`() {
        store.saveOpenRecording(open(track().segments))
        store.dropOpenTrack()
        assertEquals(open(null), store.openRecording())
        store.saveOpenRecording(open(track().segments))
        store.saveTrack(track())
        store.deleteAllTracks()
        assertEquals(open(null), store.openRecording())
        assertTrue(store.trackIds().isEmpty())
    }

    @Test fun `a damaged open recording does not stop the deleting of tracks`() {
        store.saveTrack(track())
        file("recording.json").writeText("{")
        store.deleteAllTracks()
        assertTrue(store.trackIds().isEmpty())
        assertTrue(file("recording.json").exists())
    }
}
