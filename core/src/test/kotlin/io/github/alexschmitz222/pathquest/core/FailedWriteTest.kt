// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import java.io.IOException
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Changes of several steps on a storage that fails at one of them: a second try and the next start of the app must leave the same
 * as if nothing had happened. Places in metres as in [RoadFixture]; the district A reaches up to 2000 m east, B up to 8000 m.
 */
class FailedWriteTest : StorageTest() {
    private fun district(id: String, west: Int, east: Int): District {
        val corners = listOf(west to -9000, east to -9000, east to 9000, west to 9000).map(RoadFixture::e5)
        val ring = Ring(
            DoubleArray(4) { corners[it].first / RoadFile.E5 },
            DoubleArray(4) { corners[it].second / RoadFile.E5 },
        )
        return District(id, id, null, listOf(listOf(ring)))
    }

    private val districts = Districts(listOf(district(A, -8000, 2000), district(B, 2000, 8000)))

    private val west = RoadFixture(A, listOf("09182132", "09182120")).apply {
        road(*(0..2000 step 50).map { it to 0 }.toTypedArray(), name = "Hauptstraße")
        road(0 to 500, 500 to 500, kind = RoadKind.TRACK, municipality = 1)
    }
    private val east = RoadFixture(B, listOf("09184112")).apply {
        road(*(2000..4000 step 50).map { it to 0 }.toTypedArray(), name = "Dorfstraße")
    }
    private val street = lines(west, RoadKind.STREET)
    private val track = lines(west, RoadKind.TRACK)
    private val village = lines(east, RoadKind.STREET)

    private fun lines(roads: RoadFixture, kind: RoadKind): Set<Line> {
        val file = roads.file()
        return file.countedPieces().filter { it.kind == kind }.mapTo(HashSet()) { file.line(it.id) }
    }

    /** An app of its own; A is loaded. */
    private inner class World {
        val store = DataStore(folder())
        val library = RoadLibrary(
            folder(), folder(), FakeServer.ADDRESS, FakeServer().also { it.publish(west.bytes(), east.bytes()) },
        )
        val kinds = RoadKind.entries.toSet()
        val book = RoadBook(store, districts, library, { kinds }, { false }) {}

        init {
            load(A)
        }

        fun load(district: String) = library.load(district, keep = true, replace = book::replace)

        fun walk(from: Int, to: Int): Segment = RoadFixture.walk(from to 0, to to 0).map { it.copy(millis = NOON + it.millis!!) }

        fun start() = RecordingSession.start(
            store, book, districts, library, kinds, Movement.WALK, true, ZoneOffset.UTC, true, NOON, TODAY,
        )

        fun resume() = RecordingSession.resume(store, book, districts, library, kinds, true, ZoneOffset.UTC, true)

        /** Everything stored after the next start, once all road data is there: a part that waits twice brings the same lines. */
        fun content(): List<Any?> {
            load(B)
            book.open(NOON, TODAY)
            assertTrue(store.waiting().isEmpty())
            return listOf(
                store.state(), store.regions().map(store::region), store.pending(), store.openRecording(), store.tracks(),
            )
        }
    }

    /** Lets every single write of [change] fail once, followed by [again]. */
    private fun check(prepare: World.() -> Unit, again: World.() -> Unit, change: World.() -> Unit) {
        val expected = World().apply(prepare).apply(change).content()
        var step = 0
        while (true) {
            val world = World().apply(prepare)
            var writes = 0
            var failed: String? = null
            world.store.beforeWrite = {
                if (writes++ == step) {
                    failed = it
                    throw IOException("full")
                }
            }
            try {
                world.change()
            } catch (e: StorageException) {
                assertTrue(e.failedWrite)
            }
            world.store.beforeWrite = {}
            if (failed == null) break
            world.again()
            assertEquals(expected, world.content(), "write $step, $failed")
            step++
        }
        assertTrue(step > 1, "only $step writes")
    }

    private fun check(prepare: World.() -> Unit, change: World.() -> Unit) = check(prepare, change, change)

    private fun World.record(recording: Long = 1) =
        store.setPending(pending(recording, savedMillis = NOON, lines = mapOf(A to street, B to village)))

    @Test fun keeping() = check({ record() }) { book.keep() }

    @Test fun `opening after a recording`() = check({
        // Not counted yet, as after an interrupted import.
        store.addLines(A, track)
        record()
    }) { book.open(NOON, TODAY) }

    @Test fun `keeping what was told`() = check({
        record()
        book.open(NOON, TODAY)
    }) { book.keep() }

    @Test fun `discarding what was told`() = check({
        store.saveTrack(track("t1"))
        store.setPending(pending(savedMillis = NOON, trackId = "t1", lines = mapOf(A to street)))
        book.open(NOON, TODAY)
    }) { book.discard() }

    @Test fun discarding() = check({
        store.saveTrack(track("t1"))
        store.setPending(pending(savedMillis = NOON, trackId = "t1", lines = mapOf(A to street)))
        book.wait(1, Movement.WALK, TODAY, NOON, mapOf(B to listOf(walk(2500, 3000))))
    }) { book.discard() }

    @Test fun removing() = check({
        book.add(mapOf(A to street + track))
        record()
    }) { book.remove(A, street) }

    @Test fun `removing a kind`() = check({
        book.add(mapOf(A to street + track, B to village))
        record()
        store.saveOpenRecording(
            OpenRecording(
                2, Movement.WALK, TODAY, NOON, 10.0, 5, night = false, inside = true, outside = false, lines = mapOf(A to street + track),
                track = null, countedUntil = 0, points = emptyList(),
            ),
        )
    }) { book.removeKind(RoadKind.STREET) }

    @Test fun `matching what waited`() = check({
        record()
        book.wait(1, Movement.WALK, TODAY, NOON, mapOf(B to listOf(walk(2500, 3000))))
        book.wait(0, Movement.WALK, TODAY, NOON, mapOf(B to listOf(walk(3000, 3500))))
    }) {
        load(B)
        book.settle()
    }

    @Test fun `importing a track`() =
        check({}) { book.importTrack(listOf(walk(500, 3000)), Movement.WALK, TODAY) }

    @Test fun `importing the data of another device`() {
        val other = World().apply {
            book.add(mapOf(A to street, B to village))
            store.saveTrack(track("t1"))
            record()
        }
        val text = DataBundle.export(other.store, includeTracks = true)
        check({ book.add(mapOf(A to track)) }) { book.import(text, includeTracks = true) }
    }

    @Test fun `ending a recording`() {
        val sessions = HashMap<World, RecordingSession>()
        check(
            prepare = {
                val session = start()
                walk(500, 3000).forEach(session::add)
                sessions[this] = session
            },
            again = { resume()?.finish(NOON) },
        ) { sessions.getValue(this).finish(NOON) }
    }

    private companion object {
        const val A = "09182"
        const val B = "09184"
        const val TODAY = 20812L
        const val NOON = TODAY * 86_400_000 + 43_200_000
    }
}
