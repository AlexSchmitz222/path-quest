// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Places in metres as in [RoadFixture]. The districts are squares side by side: A up to 2000 m east, B up to 8000 m. */
class RoadBookTest : StorageTest() {
    private fun district(id: String, west: Int, east: Int): District {
        val corners = listOf(west to -9000, east to -9000, east to 9000, west to 9000).map(RoadFixture::e5)
        val ring = Ring(
            DoubleArray(4) { corners[it].first / RoadFile.E5 },
            DoubleArray(4) { corners[it].second / RoadFile.E5 },
        )
        return District(id, id, null, listOf(listOf(ring)))
    }

    private val districts = Districts(listOf(district(A, -8000, 2000), district(B, 2000, 8000)))
    private val server = FakeServer()
    private val library = RoadLibrary(folder(), folder(), FakeServer.ADDRESS, server)
    private var kinds = RoadKind.entries.toSet()
    private var changes = 0
    private val book = RoadBook(store, districts, library, { kinds }, { false }) { changes++ }

    /** A named street of 1 km with a piece every 50 m, and a track of 500 m. [north] moves the street, [length] changes it. */
    private fun west(north: Int = 0, length: Int = 1000) = RoadFixture(A, listOf("09182132", "09182120")).apply {
        road(*(0..length step 50).map { it to north }.toTypedArray(), name = "Hauptstraße")
        road(0 to 500, 500 to 500, kind = RoadKind.TRACK, municipality = 1)
    }

    private val east = RoadFixture(B, listOf("09184112")).apply {
        road(*(2000..3000 step 50).map { it to 0 }.toTypedArray(), name = "Dorfstraße")
    }

    private val file = west().file()
    private val street = lines(file, RoadKind.STREET)
    private val track = lines(file, RoadKind.TRACK)

    private fun lines(file: RoadFile, kind: RoadKind): Set<Line> =
        file.countedPieces().filter { it.kind == kind }.mapTo(LinkedHashSet()) { file.line(it.id) }

    private fun load(district: String) = library.load(district, keep = true, replace = book::replace)

    private fun publishAndLoad() {
        server.publish(west().bytes(), east.bytes())
        load(A)
    }

    private fun record(lines: Set<Line>, recording: Long = 1) =
        store.setPending(pending(recording, lines = mapOf(A to lines)))

    private fun waitFor(recording: Long, from: Int, to: Int) =
        book.wait(recording, Movement.WALK, 20812, 0, mapOf(A to listOf(RoadFixture.walk(from to 0, to to 0))))

    private fun assertNear(expected: Double, actual: Double) =
        assertTrue(kotlin.math.abs(expected - actual) < 3, "$actual instead of $expected")

    @Test fun `adding a whole street brings metres, the street and its sticker`() {
        publishAndLoad()
        val gain = book.add(mapOf(A to street))
        assertNear(1000.0, gain.meters)
        assertEquals(1, gain.streets)
        assertTrue(Sticker(StickerFamily.STREETS, 1) in gain.stickers)
        assertNull(gain.rank)
        assertEquals(street, store.region(A).lines)
        assertEquals(setOf("09182132", "09182120", "09184112"), book.overview().names.keys)
        assertNear(1000.0, store.region(A).done.getValue("09182132").streetMeters)
        assertTrue(gain.stickers.all { it.id in store.state().stickers })
        assertEquals(1, changes)
    }

    @Test fun `adding the same again brings nothing`() {
        publishAndLoad()
        book.add(mapOf(A to street))
        assertTrue(book.add(mapOf(A to street)).empty)
    }

    @Test fun `a district becomes complete`() {
        publishAndLoad()
        assertEquals(listOf(A), book.add(mapOf(A to street + track)).districts)
    }

    private fun open() = book.open(0, 20812)

    /** The numbers of a process that starts now. Without [library] it has no road data. */
    private fun nextStart(library: RoadLibrary = RoadLibrary(folder(), folder(), FakeServer.ADDRESS, server)) =
        RoadBook(DataStore(dir), districts, library, { kinds }, { false }) {}

    private fun assertSame(expected: Overview, actual: Overview) {
        assertEquals(expected.done, actual.done)
        assertEquals(expected.totals, actual.totals)
        assertEquals(expected.stickers, actual.stickers)
    }

    @Test fun `a recording counts at once and everywhere`() {
        publishAndLoad()
        record(street)
        val overview = book.overview()
        assertNear(1000.0, overview.meters)
        assertEquals(1, overview.done.getValue("09182132").streets)
        assertEquals(1, overview.totals.recordings)
        assertTrue(overview.stickers.containsAll(setOf("recordings-1", "streets-1")))
        // Apart from the rest, so that it can be discarded.
        assertTrue(store.region(A).lines.isEmpty())
        assertEquals(State(), store.state())
    }

    @Test fun `what a recording brought is told once`() {
        publishAndLoad()
        record(street)
        val told = open()
        assertNear(1000.0, told.meters)
        assertEquals(1, told.streets)
        assertEquals(1, told.recordings)
        assertTrue(Sticker(StickerFamily.RECORDINGS, 1) in told.stickers)
        assertTrue(open().empty)
        assertTrue(book.settle().empty)
        // The page still shows it.
        assertEquals(told, book.last())
        val overview = book.overview()
        assertTrue(book.keep().empty)
        assertNull(book.last())
        assertSame(overview, book.overview())
        assertTrue(told.stickers.all { it.id in store.state().stickers })
        assertEquals(street, store.region(A).lines)
    }

    @Test fun `what nobody was told is told when the recording is kept`() {
        publishAndLoad()
        record(street)
        val kept = book.keep()
        assertNear(1000.0, kept.meters)
        assertEquals(1, kept.recordings)
        assertTrue(Sticker(StickerFamily.STREETS, 1) in kept.stickers)
        assertTrue(open().empty)
    }

    @Test fun `what else is collected before a recording was told does not tell it`() {
        publishAndLoad()
        record(street)
        val marked = book.mark(A, track).gain
        assertNear(500.0, marked.meters)
        assertEquals(0, marked.streets + marked.recordings)
        assertFalse(Sticker(StickerFamily.RECORDINGS, 1) in marked.stickers)
        val told = open()
        assertNear(1000.0, told.meters)
        assertEquals(1, told.streets)
        assertEquals(1, told.recordings)
        assertTrue(Sticker(StickerFamily.RECORDINGS, 1) in told.stickers)
    }

    @Test fun `discarding leaves no trace, also of what was told`() {
        publishAndLoad()
        book.add(mapOf(A to track))
        val before = book.overview()
        val files = contents()
        record(street)
        waitFor(1, 0, 200)
        open()
        assertEquals(1, book.overview().totals.recordings)
        assertTrue("streets-1" in book.overview().stickers)
        book.discard()
        assertNull(book.last())
        assertSame(before, book.overview())
        assertEquals(files, contents())
    }

    @Test fun `a sticker that the rest earns too stays when the recording is discarded`() {
        publishAndLoad()
        record(street)
        open()
        book.mark(A, street)
        book.discard()
        val stickers = book.overview().stickers
        assertTrue("streets-1" in stickers)
        assertFalse("recordings-1" in stickers)
    }

    @Test fun `a sticker that takes the recording and the rest together goes with the recording`() {
        publishAndLoad()
        record(street.take(10).toSet())
        open()
        assertTrue(Sticker(StickerFamily.STREETS, 1) in book.mark(A, street.drop(10).toSet()).gain.stickers)
        assertTrue("streets-1" in book.overview().stickers)
        book.discard()
        assertFalse("streets-1" in book.overview().stickers)
    }

    @Test fun `the numbers of the last recording are stored, so that no start has to read road data for them`() {
        publishAndLoad()
        book.add(mapOf(A to track))
        record(street)
        open()
        val next = nextStart()
        assertSame(book.overview(), next.overview())
        assertTrue(next.needed().isEmpty())
    }

    @Test fun `a last recording of an older version counts and is told at the next start`() {
        publishAndLoad()
        // It stored neither the stickers nor the numbers.
        record(street)
        val next = nextStart(library)
        assertNear(1000.0, next.overview().meters)
        assertEquals(1, next.open(0, 20812).recordings)
    }

    @Test fun `new road data is also counted for the last recording`() {
        publishAndLoad()
        record(street)
        open()
        // The street goes on, so it is no longer finished, but as much of it is collected as before.
        server.publish(west(length = 2000).bytes())
        load(A)
        val overview = book.overview()
        assertNear(1000.0, overview.meters)
        assertEquals(0, overview.done.getValue("09182132").streets)
        book.settle()
        assertSame(overview, nextStart().overview())
    }

    @Test fun `new road data moves the lines of the last recording`() {
        publishAndLoad()
        record(street)
        open()
        server.publish(west(north = 3).bytes())
        load(A)
        assertNear(1000.0, book.overview().meters)
        assertEquals(1, book.overview().done.getValue("09182132").streets)
        assertEquals(lines(west(north = 3).file(), RoadKind.STREET), book.lines(A).pending)
        assertTrue(store.region(A).lines.isEmpty())
    }

    @Test fun `numbers that were shown do not shrink when the recording is kept without road data`() {
        publishAndLoad()
        record(street)
        open()
        val before = book.overview()
        library.delete(A)
        // A day later.
        assertTrue(book.open(25 * 60 * 60 * 1000L, 20813).empty)
        assertNull(store.pending())
        assertSame(before, book.overview())
        assertTrue(book.needed().isEmpty())
    }

    @Test fun `what changes in a district also changes its numbers with the last recording`() {
        publishAndLoad()
        record(street)
        open()
        book.add(mapOf(A to track))
        assertNear(1500.0, book.overview().meters)
        book.remove(A, street.take(10).toSet())
        assertNear(1000.0, book.overview().meters)
        assertEquals(0, book.overview().done.getValue("09182132").streets)
        book.removeKind(RoadKind.TRACK)
        assertNear(500.0, book.overview().meters)
        assertSame(book.overview(), nextStart(library).overview())
    }

    @Test fun `waiting points of the pending recording become pending lines`() {
        record(emptySet())
        waitFor(1, 0, 1000)
        server.publish(west().bytes())
        assertEquals(setOf(A), book.needed())
        load(A)
        book.settle()
        assertEquals(street, book.lines(A).pending)
        assertTrue(store.region(A).lines.isEmpty())
        assertTrue(store.waiting().isEmpty())
        assertTrue(book.needed().isEmpty())
        assertEquals(setOf(A), book.regions())
    }

    @Test fun `imported waiting points are stored at once`() {
        record(emptySet())
        waitFor(0, 0, 1000)
        publishAndLoad()
        val gain = book.settle()
        assertNear(1000.0, gain.meters)
        assertEquals(1, gain.streets)
        assertEquals(street, store.region(A).lines)
    }

    @Test fun `waiting points that reach into another district wait for that one too`() {
        waitFor(0, 0, 3000)
        publishAndLoad()
        book.settle()
        assertEquals(setOf(B), book.needed())
        load(B)
        book.settle()
        assertTrue(store.waiting().isEmpty())
        assertTrue(book.needed().isEmpty())
        assertEquals(setOf(A, B), book.regions())
        assertEquals(20, store.region(B).lines.size)
    }

    @Test fun `a waiting part without a movement gets one from the roads`() {
        val beside = RoadFixture(A, listOf("09182132")).apply {
            road(*(-6000..1000 step 50).map { it to 0 }.toTypedArray())
            road(*(-6000..1000 step 50).map { it to 25 }.toTypedArray(), kind = RoadKind.RAIL)
        }
        server.publish(beside.bytes())
        val file = beside.file()
        fun ride(north: Int) = RoadFixture.walk(-6000 to north, 1000 to north, step = 150.0, seconds = 10)
        for ((recording, north, kind) in listOf(Triple(0L, 25, RoadKind.RAIL), Triple(1L, 0, RoadKind.STREET))) {
            record(emptySet(), recording = recording + 1)
            library.delete(A)
            book.wait(recording + 1, null, 20812, 0, mapOf(A to listOf(ride(north))))
            assertNull(store.waiting().single().movement)
            load(A)
            book.settle()
            assertTrue(store.waiting().isEmpty())
            assertEquals(lines(file, kind), book.lines(A).pending)
            book.discard()
        }
    }

    @Test fun `the part before helps with the movement of the next one`() {
        // Only the first part can be told from the street; the second one lies on both.
        val tram = RoadFixture(A, listOf("09182132")).apply {
            road(*(-6000..-2000 step 50).map { it to 300 }.toTypedArray(), kind = RoadKind.RAIL)
            road(-2000 to 300, -1950 to 0, kind = RoadKind.RAIL)
            road(*(-1950..1000 step 50).map { it to 0 }.toTypedArray(), kind = RoadKind.RAIL)
            road(*(-6000..1000 step 50).map { it to 0 }.toTypedArray())
        }
        server.publish(tram.bytes())
        record(emptySet())
        // The tenth file would come before the second one if the names were sorted.
        repeat(8) { waitFor(1, 0, 10) }
        fun ride(vararg places: Pair<Int, Int>) = RoadFixture.walk(*places, step = 60.0, seconds = 10)
        book.wait(1, null, 20812, 0, mapOf(A to listOf(ride(-6000 to 300, -2500 to 300))))
        book.wait(1, null, 20812, 0, mapOf(A to listOf(ride(-1500 to 0, 1000 to 0))))
        load(A)
        book.settle()
        assertTrue(book.lines(A).pending.all { it.kind == RoadKind.RAIL }, "${book.lines(A).pending.groupingBy { it.kind }.eachCount()}")
    }

    @Test fun `waiting files are numbered, also past a damaged one`() {
        file("waiting").mkdirs()
        file("waiting/1-$A-1.json").writeText("nonsense")
        waitFor(1, 0, 100)
        waitFor(1, 0, 100)
        assertEquals(listOf("1-$A-2", "1-$A-3"), store.waiting().map { it.id })
    }

    @Test fun `without the road file metres count first and the rest later`() {
        server.publish(west().bytes())
        record(street)
        assertEquals(setOf(A), book.needed())
        val kept = book.keep()
        assertNear(1000.0, kept.meters)
        assertEquals(0, kept.streets)
        assertTrue(book.overview().done.isEmpty())
        assertEquals(setOf(A), book.needed())
        load(A)
        val later = book.settle()
        assertEquals(0.0, later.meters)
        assertTrue(Sticker(StickerFamily.STREETS, 1) in later.stickers)
        assertNear(1000.0, book.overview().meters)
        assertTrue(book.needed().isEmpty())
    }

    @Test fun `collected roads without road data are found, except in other countries`() {
        publishAndLoad()
        book.add(mapOf(A to street))
        store.addLines("AT-70416", street)
        assertEquals(emptySet(), book.unloaded())
        library.delete(A)
        assertEquals(setOf(A), book.unloaded())
        kinds = setOf(RoadKind.RAIL)
        assertEquals(emptySet(), book.unloaded())
        kinds = RoadKind.entries.toSet()
        // Waiting points ask for it more urgently, and only once.
        waitFor(1, 0, 400)
        assertEquals(setOf(A), book.needed())
        assertEquals(emptySet(), book.unloaded())
        load(A)
        assertEquals(emptySet(), book.unloaded())
    }

    @Test fun `new road data moves the collected lines`() {
        publishAndLoad()
        val half = street.take(10).toSet()
        book.add(mapOf(A to half))
        val before = book.overview()
        server.publish(west(north = 3).bytes())
        load(A)
        val moved = lines(west(north = 3).file(), RoadKind.STREET).take(10).toSet()
        assertTrue(moved.intersect(street).isEmpty())
        assertEquals(moved, store.region(A).lines)
        assertNear(before.meters, book.overview().meters)
    }

    @Test fun `removing and undoing`() {
        publishAndLoad()
        val (first, second) = street.toList()
        book.add(mapOf(A to setOf(first)))
        record(setOf(second))
        val collected = book.overview().meters
        val removed = book.remove(A, setOf(first, second))
        assertTrue(book.lines(A).all.isEmpty())
        assertEquals(0.0, book.overview().meters)
        book.undo(removed)
        assertEquals(setOf(first), store.region(A).lines)
        assertEquals(setOf(second), book.lines(A).pending)
        assertEquals(collected, book.overview().meters)
    }

    @Test fun `a road added by hand counts, but not as a recording, and can be taken back`() {
        publishAndLoad()
        val (recorded, missed) = street.toList()
        record(setOf(recorded))
        val before = book.overview()
        book.add(mapOf(A to setOf(missed)))
        assertEquals(setOf(recorded, missed), book.lines(A).all)
        assertTrue(book.overview().meters > before.meters)
        assertEquals(before.totals, book.overview().totals)
        // Discarding the recording does not take it along.
        book.remove(A, setOf(missed))
        assertEquals(setOf(recorded), book.lines(A).pending)
        assertEquals(before.meters, book.overview().meters)
        book.add(mapOf(A to setOf(missed)))
        book.discard()
        assertEquals(setOf(missed), book.lines(A).all)
    }

    @Test fun `undoing a removal after the recording was kept`() {
        publishAndLoad()
        val (removedOne, other) = street.toList()
        record(setOf(removedOne, other))
        val removed = book.remove(A, setOf(removedOne))
        book.keep()
        book.undo(removed)
        assertEquals(setOf(removedOne, other), store.region(A).lines)
    }

    @Test fun `undoing a removal after the next recording ended`() {
        publishAndLoad()
        val (removedOne, other) = street.toList()
        record(setOf(removedOne))
        val removed = book.remove(A, setOf(removedOne))
        // Keeps the first one.
        record(setOf(other), recording = 2)
        book.undo(removed)
        assertEquals(setOf(removedOne), store.region(A).lines)
        assertEquals(setOf(other), book.lines(A).pending)
    }

    @Test fun `undoing a removal does not bring back a discarded recording`() {
        publishAndLoad()
        val (stored, recorded) = street.toList()
        book.add(mapOf(A to setOf(stored)))
        record(setOf(recorded))
        val removed = book.remove(A, setOf(stored, recorded))
        book.discard()
        book.undo(removed)
        assertEquals(setOf(stored), book.lines(A).all)
    }

    @Test fun `undoing a mark leaves what was there before`() {
        publishAndLoad()
        val (collected, missed) = street.toList()
        book.add(mapOf(A to setOf(collected)))
        val before = book.overview().meters
        val marked = book.mark(A, setOf(collected, missed))
        assertTrue(marked.gain.meters > 0)
        assertEquals(setOf(collected, missed), store.region(A).lines)
        book.undo(marked)
        assertEquals(setOf(collected), store.region(A).lines)
        assertNear(before, book.overview().meters)
    }

    @Test fun `undoing a mark leaves what a recording collected meanwhile`() {
        publishAndLoad()
        val (both, onlyMarked) = street.toList()
        val waiting = book.mark(A, setOf(both, onlyMarked))
        record(setOf(both))
        book.undo(waiting)
        assertTrue(store.region(A).lines.isEmpty())
        assertEquals(setOf(both), book.lines(A).pending)

        val kept = book.mark(A, setOf(both, onlyMarked))
        book.keep()
        book.undo(kept)
        assertEquals(setOf(both), store.region(A).lines)
    }

    @Test fun `undoing a mark leaves what an import collected meanwhile`() {
        publishAndLoad()
        val marked = book.mark(A, street)
        assertEquals(street, store.region(A).lines)
        import(alongStreet)
        book.undo(marked)
        assertEquals(street, store.region(A).lines)
        assertNear(1000.0, book.overview().meters)
    }

    @Test fun `undoing a mark without the road file also empties the numbers`() {
        publishAndLoad()
        val marked = book.mark(A, street)
        library.delete(A)
        book.undo(marked)
        assertTrue(store.region(A).lines.isEmpty())
        assertTrue(book.overview().done.isEmpty())
    }

    @Test fun `removing without the road file also empties the numbers`() {
        publishAndLoad()
        book.add(mapOf(A to street))
        library.delete(A)
        book.remove(A, street)
        assertTrue(book.overview().done.isEmpty())
        assertTrue(book.needed().isEmpty())
    }

    @Test fun `removing a kind`() {
        publishAndLoad()
        book.add(mapOf(A to street + track))
        book.removeKind(RoadKind.TRACK)
        assertEquals(street, store.region(A).lines)
        assertNear(1000.0, book.overview().meters)
    }

    @Test fun `kinds that are not collected are kept but not shown`() {
        // 12 km of tracks: enough for the second rank.
        val long = RoadFixture(A, listOf("09182132")).apply {
            road(-4000 to 1000, 2000 to 1000, kind = RoadKind.TRACK)
            road(-4000 to 1100, 2000 to 1100, kind = RoadKind.TRACK)
        }
        server.publish(long.bytes())
        load(A)
        val tracks = lines(long.file(), RoadKind.TRACK)
        assertEquals(1, book.add(mapOf(A to tracks)).rank)
        kinds = setOf(RoadKind.STREET)
        val overview = book.overview()
        assertTrue(overview.done.isEmpty())
        assertEquals(0.0, overview.total!!.getValue("09182132").meters)
        assertEquals(0, overview.rank)
        assertTrue(book.lines(A).all.isEmpty())
        assertTrue(book.regions().isEmpty())
        assertEquals(tracks, store.region(A).lines)
    }

    @Test fun `opening a day later keeps the recording and tells what it brought`() {
        publishAndLoad()
        record(street)
        val gain = book.open(25 * 60 * 60 * 1000L, 20813)
        assertNull(store.pending())
        assertNear(1000.0, gain.meters)
        assertEquals(1, gain.streets)
        assertTrue(Sticker(StickerFamily.RECORDINGS, 1) in gain.stickers)
        assertEquals(1, changes)
    }

    @Test fun `what another class writes is seen`() {
        publishAndLoad()
        book.add(mapOf(A to track))
        assertNear(500.0, book.overview().meters)
        store.addLines(A, street)
        book.settle()
        assertNear(1500.0, book.overview().meters)
    }

    @Test fun `an export from another class counts nothing twice`() {
        publishAndLoad()
        record(street)
        open()
        val before = book.overview()
        DataBundle.export(store, includeTracks = false)
        assertNull(store.pending())
        assertTrue(book.settle().empty)
        assertSame(before, book.overview())
    }

    @Test fun `an import is counted`() {
        publishAndLoad()
        book.add(mapOf(A to street))
        val export = DataBundle.export(store, includeTracks = false)
        book.remove(A, street)
        val gain = book.import(export, includeTracks = true)
        assertNear(1000.0, gain.meters)
        assertEquals(1, gain.streets)
    }

    private fun import(segment: Segment) = book.importTrack(listOf(segment), Movement.WALK, 20812)

    private val alongStreet = RoadFixture.walk(0 to 0, 1000 to 0)

    @Test fun `an imported track collects its roads and leaves the totals alone`() {
        publishAndLoad()
        val before = book.overview().totals
        val result = import(alongStreet)
        assertNear(1000.0, result.gain.meters)
        assertNear(1000.0, result.meters)
        assertEquals(1, result.gain.streets)
        assertEquals(street, store.region(A).lines)
        assertEquals(before, book.overview().totals)
        assertEquals(0, book.overview().totals.recordings)
        assertTrue(result.waiting.isEmpty())
    }

    @Test fun `importing a track again brings nothing`() {
        publishAndLoad()
        val first = import(alongStreet)
        val second = import(alongStreet)
        assertTrue(second.gain.empty)
        assertEquals(first.meters, second.meters)
    }

    @Test fun `a track without times is collected like one with times`() {
        publishAndLoad()
        import(alongStreet.map { it.copy(millis = null) })
        assertEquals(street, store.region(A).lines)
    }

    @Test fun `an imported track into a district without roads waits, without a time of day`() {
        server.publish(west().bytes(), east.bytes())
        load(A)
        val morning = 1_798_300_000_000
        val result = import(RoadFixture.walk(0 to 0, 3000 to 0).map { it.copy(millis = it.millis!! + morning) })
        assertEquals(setOf(B), result.waiting)
        val part = store.waiting().single()
        assertEquals(B, part.region)
        assertEquals(0L, part.recording)
        assertEquals(20812L, part.epochDay)
        assertTrue(part.segments.all { segment -> segment.all { it.seconds in 0..10_000 } })
    }

    @Test fun `a track outside of all districts or of a single point stores nothing`() {
        publishAndLoad()
        val outside = import(RoadFixture.walk(20_000 to 0, 21_000 to 0))
        assertTrue(outside.outside)
        assertTrue(outside.gain.empty)
        val point = import(alongStreet.take(1))
        assertEquals(0.0, point.meters)
        assertTrue(store.regions().isEmpty())
        assertTrue(store.waiting().isEmpty())
    }

    @Test fun `regions of other countries`() {
        val austria = RoadFixture("AT-704", listOf("AT-70416")).apply { road(*(0..1000 step 50).map { it to 0 }.toTypedArray()) }
        val abroad = Districts(listOf(district("AT-704", -8000, 8000)))
        val book = RoadBook(store, abroad, library, { kinds }, { false }) {}
        book.wait(0, Movement.WALK, 20812, 0, mapOf("AT-704" to listOf(RoadFixture.walk(0 to 0, 1000 to 0))))
        server.publish(austria.bytes())
        library.load("AT-704", keep = true, replace = book::replace)
        assertNear(1000.0, book.settle().meters)
        assertEquals(setOf("AT-70416"), book.overview().done.keys)
    }

    private companion object {
        const val A = "09182"
        const val B = "09184"
    }

    @Test fun `an export keeps the pending recording and leaves tracks out when asked`() {
        publishAndLoad()
        store.saveTrack(track())
        record(street)
        val text = book.export(includeTracks = false)
        assertNull(store.pending())
        val target = DataStore(folder())
        DataBundle.import(target, text, includeTracks = true)
        assertEquals(street, target.region(A).lines)
        assertEquals(1, target.state().totals.recordings)
        assertEquals(emptyList(), target.tracks())
    }

    @Test fun `an export imported into an empty folder has the same numbers, into the same one brings nothing`() {
        publishAndLoad()
        record(street)
        val text = book.export(includeTracks = true)
        assertTrue(book.import(text, includeTracks = true).empty)
        val target = DataStore(folder())
        val other = RoadBook(target, districts, library, { kinds }, { false }) {}
        other.import(text, includeTracks = true)
        assertEquals(book.overview().totals, other.overview().totals)
        assertEquals(book.overview().stickers, other.overview().stickers)
        assertEquals(book.overview().meters, other.overview().meters)
    }
}
