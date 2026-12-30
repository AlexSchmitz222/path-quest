// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import java.io.IOException
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Places in metres as in [RoadFixture]. The districts are squares side by side: A up to 2000 m east, B up to 8000 m. Only A is
 * loaded unless a test loads B.
 */
class RecordingSessionTest : StorageTest() {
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
    private val kinds = RoadKind.entries.toSet()
    private val book = RoadBook(store, districts, library, { kinds }, { false }) {}

    private fun street(district: String, from: Int, to: Int) = RoadFixture(district, listOf("${district}100")).apply {
        road(*(from..to step 50).map { it to 0 }.toTypedArray(), name = "Hauptstraße")
    }

    init {
        server.publish(street(A, 0, 2000).bytes(), street(B, 2000, 4000).bytes())
        load(A)
    }

    private fun load(district: String) = library.load(district, keep = true, replace = book::replace)

    private fun start(saveTrack: Boolean = false): RecordingSession = RecordingSession.start(
        store, book, districts, library, kinds, Movement.WALK, saveTrack, ZoneOffset.UTC, true, NOON, TODAY,
    )

    private fun resume(saveTrack: Boolean = false): RecordingSession? =
        RecordingSession.resume(store, book, districts, library, kinds, saveTrack, ZoneOffset.UTC, true)

    private fun RecordingSession.add(points: List<TrackPoint>): Unit = points.forEach { add(it) }

    /** [RoadFixture.walk] at noon. */
    private fun way(vararg places: Pair<Int, Int>): Segment =
        RoadFixture.walk(*places).map { it.copy(millis = NOON + it.millis!!) }

    /** 1 km along the street of A in 12 minutes. */
    private val walk = way(0 to 0, 1000 to 0)

    /** The index of the point that completes the first block. */
    private val firstBlock = walk.indexOfFirst { it.millis!! >= NOON + 300_000 }

    private fun collected(segment: Segment) = Collector(districts, Movement.WALK, kinds, library)
        .collect(Tracks.clean(listOf(segment), Movement.WALK).single()).lines

    private fun assertNear(expected: Double, actual: Double) =
        assertTrue(kotlin.math.abs(expected - actual) < 5, "$actual instead of $expected")

    @Test fun `a walk leaves a pending recording with the lines of the whole way`() {
        val session = start()
        session.add(walk)
        assertEquals(RecordingResult.PENDING, session.finish(NOW))
        val pending = store.pending()!!
        assertEquals(collected(walk), pending.lines)
        assertNear(1000.0, pending.summary.meters)
        assertEquals(1, pending.recording)
        assertEquals(NOW, pending.savedMillis)
        assertEquals(TODAY, pending.summary.epochDay)
        assertTrue(!pending.summary.border && !pending.summary.night)
        assertNull(store.openRecording())
        assertTrue(!file("recording.json").exists())
    }

    @Test fun `the start of a recording deletes waiting points after 30 days`() {
        store.addWaiting(waiting("w1", epochDay = TODAY - 30))
        store.addWaiting(waiting("w2", epochDay = TODAY - 29))
        start()
        assertEquals(listOf("w2"), store.waiting().map { it.id })
    }

    @Test fun `after a crash it goes on and nothing counts twice`() {
        start().add(walk.take(firstBlock + 1))
        val session = resume()!!
        session.add(walk.drop(firstBlock + 1))
        assertEquals(RecordingResult.PENDING, session.finish(NOW))
        val pending = store.pending()!!
        assertEquals(collected(walk), pending.lines)
        assertNear(1000.0, pending.summary.meters)
        assertEquals(1, pending.recording)
        assertEquals(0, store.state().totals.recordings)
    }

    @Test fun `a crash after the pending recording was written leaves one recording`() {
        val session = start()
        session.add(walk)
        session.save(NOW)
        val open = file("recording.json").readBytes()
        session.finish(NOW)
        file("recording.json").writeBytes(open)
        assertNull(resume())
        assertNull(store.openRecording())
        assertEquals(1, store.pending()!!.recording)
    }

    @Test fun `when the end cannot be written nothing is lost`() {
        // A file where the folder of the tracks belongs.
        file("tracks").writeText("")
        val session = start(saveTrack = true)
        session.add(walk.take(20))
        assertFailsWith<StorageException> { session.finish(NOW) }
        assertTrue(file("tracks").delete())
        assertEquals(RecordingResult.PENDING, resume(saveTrack = true)!!.finish(NOW))
        assertEquals(collected(walk.take(20)), store.pending()!!.lines)
        assertEquals(listOf(walk.take(20)), store.tracks().single().segments)
    }

    @Test fun `a pending recording that cannot be written leaves no track behind`() {
        val session = start(saveTrack = true)
        session.add(walk.take(20))
        // It is read before it is written, so a damaged one stops the writing.
        file("pending.json").writeText("broken")
        assertFailsWith<StorageException> { session.finish(NOW) }
        assertTrue(store.trackIds().isEmpty())
        assertEquals(20, store.openRecording()!!.track!!.single().size)
    }

    @Test fun `what lies in a district without road data waits with the number of the recording`() {
        val session = start()
        session.add(way(1000 to 0, 3000 to 0))
        session.finish(NOW)
        val waiting = store.waiting()
        assertTrue(waiting.isNotEmpty())
        assertTrue(waiting.all { it.recording == 1L && it.region == B && it.epochDay == TODAY })
        book.discard()
        assertTrue(store.waiting().isEmpty())
    }

    @Test fun `road data loaded during a recording is matched only after it, into the pending one`() {
        val session = start()
        session.add(way(1000 to 0, 3000 to 0))
        assertTrue(store.waiting().isNotEmpty())
        load(B)
        book.settle()
        assertTrue(store.waiting().isNotEmpty())
        assertTrue(store.region(B).lines.isEmpty())
        session.finish(NOW)
        book.settle()
        assertTrue(store.waiting().isEmpty())
        assertTrue(store.pending()!!.lines.getValue(B).isNotEmpty())
        assertTrue(store.region(B).lines.isEmpty())
    }

    @Test fun `forty metres off the road are no recording`() {
        val session = start(saveTrack = true)
        session.add(way(0 to 500, 40 to 500))
        assertEquals(RecordingResult.TOO_SHORT, session.finish(NOW))
        assertEquals(emptyMap(), contents())
    }

    /** At a place in B, which is not loaded, for a minute; the position trembles by [meters]. */
    private fun standing(meters: Int): Segment =
        (0..6).map { RoadFixture.walk(3000 + it % 2 * meters to 0, 3500 to 0).first().copy(millis = NOON + it * 10_000) }

    @Test fun `standing still without road data is no recording`() {
        for (meters in listOf(0, 12)) {
            val session = start(saveTrack = true)
            session.add(standing(meters))
            assertEquals(RecordingResult.TOO_SHORT, session.finish(NOW))
            assertEquals(emptyMap(), contents())
        }
    }

    @Test fun `a short way without road data waits for it`() {
        val session = start()
        session.add(way(3000 to 0, 3060 to 0))
        assertEquals(RecordingResult.PENDING, session.finish(NOW))
        assertEquals(listOf(B), store.waiting().map { it.region })
    }

    @Test fun `inside and outside in different blocks are a border`() {
        val session = start()
        session.add(way(7000 to 0, 9500 to 0))
        session.finish(NOW)
        assertTrue(store.pending()!!.summary.border)
    }

    /** Half of it matched, half of it waiting for the road data of B, and points that are neither yet. */
    private fun halfway(): RecordingSession = start(saveTrack = true).also { it.add(way(1000 to 0, 3000 to 0)) }

    @Test fun `discarding leaves nothing of a running recording, but what was there before`() {
        start().apply { add(walk) }.finish(NOW)
        book.keep()
        val before = contents()
        val session = halfway()
        assertTrue(store.openRecording()!!.lines.isNotEmpty())
        assertTrue(store.waiting().isNotEmpty())
        session.discard()
        assertEquals(before, contents())
        load(B)
        assertTrue(book.settle().empty)
        assertNull(resume())
    }

    /** Finishing first would fail with a full storage, and the recording would be kept later by itself. */
    @Test fun `discarding only deletes, also after finishing failed`() {
        val session = halfway()
        file("tracks").writeText("")
        assertFailsWith<StorageException> { session.finish(NOW) }
        val touched = ArrayList<String>()
        store.beforeWrite = touched::add
        session.discard()
        store.beforeWrite = {}
        assertTrue(touched.size > 1 && touched.none { file(it).exists() }, "$touched")
        assertNull(store.openRecording())
        assertNull(store.pending())
        assertTrue(store.waiting().isEmpty())
    }

    @Test fun `if discarding fails half way nothing of it is collected, and a second try works`() {
        val session = halfway()
        load(B)
        store.beforeWrite = { if (it == "recording.json") throw IOException("busy") }
        assertFailsWith<StorageException> { session.discard() }
        store.beforeWrite = {}
        book.settle()
        assertTrue(store.region(B).lines.isEmpty())
        session.discard()
        assertNull(store.openRecording())
    }

    @Test fun `without saving tracks no point stays`() {
        val session = start(saveTrack = false)
        session.add(walk)
        session.save(NOW)
        assertNull(store.openRecording()!!.track)
        session.finish(NOW)
        assertNull(store.pending()!!.trackId)
        assertTrue(store.trackIds().isEmpty())
    }

    @Test fun `a saved track has every point once, also across a crash`() {
        start(saveTrack = true).add(walk.take(firstBlock + 1))
        val session = resume(saveTrack = true)!!
        session.add(walk.drop(firstBlock + 1))
        session.finish(NOW)
        val track = store.tracks().single()
        assertEquals(store.pending()!!.trackId, track.id)
        assertEquals(Movement.WALK, track.movement)
        assertNull(track.name)
        assertEquals(listOf(walk), track.segments)
    }

    @Test fun `switching tracks off drops what was stored of one`() {
        start(saveTrack = true).add(walk.take(firstBlock + 1))
        val session = resume(saveTrack = false)!!
        session.save(NOW)
        assertNull(store.openRecording()!!.track)
    }

    @Test fun `switching tracks off during a recording drops the points at once`() {
        val session = start(saveTrack = true)
        session.add(walk.take(firstBlock + 1))
        assertTrue(store.openRecording()!!.track!!.isNotEmpty())
        session.dropTrack(NOW)
        assertNull(store.openRecording()!!.track)
        session.add(walk.drop(firstBlock + 1))
        assertEquals(RecordingResult.PENDING, session.finish(NOW))
        assertEquals(collected(walk), store.pending()!!.lines)
        assertNull(store.pending()!!.trackId)
        assertTrue(store.trackIds().isEmpty())
    }

    @Test fun `a kind that is removed during a recording does not come back`() {
        val session = start()
        session.add(walk.take(firstBlock + 1))
        assertTrue(store.openRecording()!!.lines.isNotEmpty())
        // As the app does it: the running recording first, then what is stored.
        session.dropKind(RoadKind.STREET, NOW)
        store.removeKind(RoadKind.STREET)
        assertTrue(store.openRecording()!!.lines.isEmpty())
        session.add(walk.drop(firstBlock + 1))
        session.finish(NOW)
        assertTrue(store.pending()!!.lines.isEmpty())
        assertNear(1000.0, store.pending()!!.summary.meters)
    }

    @Test fun `removing another kind leaves the recording as it is`() {
        val session = start()
        session.add(walk.take(firstBlock + 1))
        session.dropKind(RoadKind.PATH, NOW)
        session.add(walk.drop(firstBlock + 1))
        session.finish(NOW)
        assertEquals(collected(walk), store.pending()!!.lines)
    }

    @Test fun `switching tracks on counts from the next recording`() {
        start(saveTrack = false).add(walk.take(firstBlock + 1))
        val session = resume(saveTrack = true)!!
        session.add(walk.drop(firstBlock + 1))
        session.finish(NOW)
        assertTrue(store.trackIds().isEmpty())
    }

    @Test fun `a crash between the track and the pending recording leaves one track`() {
        val session = start(saveTrack = true)
        session.add(walk)
        session.save(NOW)
        val open = file("recording.json").readBytes()
        session.finish(NOW)
        file("pending.json").delete()
        file("recording.json").writeBytes(open)
        resume(saveTrack = true)!!.finish(NOW)
        assertEquals(listOf(store.pending()!!.trackId), store.trackIds())
        assertEquals(listOf(walk), store.tracks().single().segments)
    }

    /** Into B, which is not loaded; the first waiting part meets a storage that cannot be written. */
    private fun RecordingSession.addWithFailure(way: Segment): Int {
        file("waiting").writeText("")
        var failed = 0
        for (point in way) {
            try {
                add(point)
            } catch (e: StorageException) {
                failed++
                break
            }
        }
        assertTrue(file("waiting").delete())
        return failed
    }

    private fun linesOfB(): Set<Line> {
        load(B)
        book.settle()
        return store.pending()!!.lines.getValue(B)
    }

    private val intoB = way(1900 to 0, 3500 to 0)

    /** What a recording without a failure finds in B. */
    private fun expectedInB(): Set<Line> {
        val fresh = RoadLibrary(folder(), folder(), FakeServer.ADDRESS, server)
        listOf(A, B).forEach { fresh.load(it, keep = true) }
        return Collector(districts, Movement.WALK, kinds, fresh).collect(intoB).lines.getValue(B)
    }

    @Test fun `waiting points that could not be written are written later`() {
        val session = start()
        assertEquals(1, session.addWithFailure(intoB))
        val done = intoB.indexOfFirst { it.millis!! >= intoB.first().millis!! + 300_000 }
        session.add(intoB.drop(done + 1))
        session.finish(NOW)
        assertEquals(expectedInB(), linesOfB())
    }

    @Test fun `waiting points that could not be written survive a crash`() {
        val session = start()
        assertEquals(1, session.addWithFailure(intoB))
        val done = intoB.indexOfFirst { it.millis!! >= intoB.first().millis!! + 300_000 }
        session.save(NOW)
        val meters = session.recorder.meters
        val resumed = resume()!!
        assertNear(meters, resumed.recorder.meters)
        resumed.add(intoB.drop(done + 1))
        resumed.finish(NOW)
        assertNear(1600.0, store.pending()!!.summary.meters)
        assertEquals(expectedInB(), linesOfB())
    }

    @Test fun `standing still saves what was recorded`() {
        val session = start()
        session.add(walk.take(20))
        val here = walk[19]
        for (i in 1..13) session.add(here.copy(millis = here.millis!! + i * 10_000))
        assertEquals(RecordingPhase.RESTING, session.recorder.phase)
        assertTrue(store.openRecording()!!.points.size >= 20)
    }

    @Test fun `starting keeps a pending recording`() {
        store.setPending(pending(recording = 1))
        start()
        assertNull(store.pending())
        assertEquals(1, store.state().totals.recordings)
        assertEquals(2, store.openRecording()!!.number)
        assertEquals(3, store.nextRecording())
    }

    /** The street of A is 2 km long and leads on through B. Fast enough for a car, one point every 5 seconds. */
    private fun drive(from: Int, to: Int, after: Segment): Segment =
        RoadFixture.walk(from to 0, to to 0, step = 60.0, seconds = 5).map { it.copy(millis = after.last().millis!! + 5000 + it.millis!!) }

    private fun automatic(points: List<TrackPoint>, saveTrack: Boolean = false): RecordingSession = RecordingSession.start(
        store, book, districts, library, kinds, null, saveTrack, ZoneOffset.UTC, true, NOON, TODAY, points,
    )

    /** What [AutoStart] gives after the motion sensor, and what comes after it. */
    private fun search(way: Segment): Pair<Segment, Segment> {
        val start = AutoStart()
        start.moved(way.first().millis!!)
        val speed = Geo.distance(way[0], way[1]) * 1000 / (way[1].millis!! - way[0].millis!!)
        val found = way.firstNotNullOf { start.add(it, speed.toFloat()) }
        return found to way.filter { it.millis!! > found.last().millis!! }
    }

    @Test fun `an automatic recording begins with the points of the search, and no metre counts twice`() {
        for ((way, movement) in listOf(walk to Movement.WALK, drive(0, 1980, walk) to Movement.CAR)) {
            val (found, rest) = search(way)
            assertTrue(found.size > 1 && rest.size > 3)
            val session = automatic(found, saveTrack = true)
            session.add(rest)
            assertEquals(RecordingResult.PENDING, session.finish(NOW))
            val pending = store.pending()!!
            assertNear(way.zipWithNext(Geo::distance).sum(), pending.summary.meters)
            val track = store.track(pending.trackId!!)!!
            assertEquals(listOf(way), track.segments)
            assertEquals(movement, track.movement)
        }
    }

    @Test fun `walking to the car and driving off collects both parts`() {
        val toCar = way(0 to 0, 500 to 0)
        val way = toCar + drive(560, 3980, toCar)
        load(B)
        val session = automatic(emptyList(), saveTrack = true)
        session.add(way)
        assertEquals(Movement.CAR, session.recorder.movement)
        session.finish(NOW)
        val pending = store.pending()!!
        // The piece on which somebody got in may be missing, as between two recordings by hand.
        assertTrue(pending.lines.getValue(A).size >= 39)
        assertTrue(pending.lines.getValue(B).size >= 39)
        assertNear(3980.0, pending.summary.meters)
        // The movement that went farthest, and one track without a gap.
        assertEquals(Movement.CAR, store.tracks().single().movement)
        assertEquals(listOf(way), store.tracks().single().segments)
    }

    @Test fun `an automatic recording stays automatic after a crash and counts nothing twice`() {
        val far = way(0 to 0, 500 to 0).let { it + drive(560, 1980, it) }
        automatic(emptyList()).apply { add(far) }.finish(NOW)
        val whole = store.pending()!!
        automatic(emptyList(), saveTrack = true).add(far.take(firstBlock + 3))
        val open = store.openRecording()!!
        assertTrue(open.automatic)
        assertEquals(setOf(Movement.WALK), open.metersBy.keys)
        val session = resume(saveTrack = true)!!
        assertTrue(session.recorder.automatic)
        // From what was saved: the last points before the crash are gone.
        session.add(far.drop(firstBlock + 1))
        session.finish(NOW)
        assertNear(whole.summary.meters, store.pending()!!.summary.meters)
        assertNear(1980.0, whole.summary.meters)
        assertEquals(whole.lines, store.pending()!!.lines)
        assertEquals(listOf(far), store.tracks().single().segments)
    }

    @Test fun `a recording by hand is not automatic`() {
        start().save(NOW)
        assertTrue(!store.openRecording()!!.automatic)
        assertTrue(!resume()!!.recorder.automatic)
    }

    @Test fun `without road data the movement of a fast part stays open until it is there`() {
        val session = automatic(emptyList())
        session.add(drive(2100, 3900, way(0 to 0, 10 to 0)))
        session.finish(NOW)
        assertEquals(listOf(null), store.waiting().map { it.movement })
        assertEquals(36, linesOfB().size)
        assertTrue(store.waiting().isEmpty())
    }

    @Test fun `nothing to go on with`() {
        assertNull(resume())
    }

    private companion object {
        const val A = "09182"
        const val B = "09184"
        const val TODAY = 20812L
        const val NOON = TODAY * 86_400_000 + 43_200_000
        const val NOW = NOON + 900_000
    }
}
