// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UserDataJsonTest : StorageTest() {
    private fun <T> roundTrip(value: T, write: (T) -> Map<String, Any?>, read: (Any?, String) -> T) =
        assertEquals(value, read(Json.parse(Json.write(write(value))), "test"))

    @Test fun `every type survives a round trip`() {
        val totals = Totals(3, 1234.5, 1000.0, 2, 1, 2, 20812, night = true, border = false)
        roundTrip(State(), UserDataJson::state, UserDataJson::readState)
        roundTrip(State(totals, setOf("recordings-1"), 7), UserDataJson::state, UserDataJson::readState)
        val lines = setOf(line(0), Line(RoadKind.RAIL, listOf(-1, -2, -3, -4)))
        val done = mapOf("09182132" to AreaSum(1.5, 2.0, 3.0, 4.0, 5))
        roundTrip(RegionData("09182", lines, done), UserDataJson::region, UserDataJson::readRegion)
        roundTrip(pending(trackId = null), UserDataJson::pending, UserDataJson::readPending)
        roundTrip(pending(trackId = "t1"), UserDataJson::pending, UserDataJson::readPending)
        roundTrip(pending().copy(stickers = emptySet()), UserDataJson::pending, UserDataJson::readPending)
        val told = pending().copy(stickers = setOf("streets-1", "recordings-1"), done = mapOf("09182" to done))
        roundTrip(told, UserDataJson::pending, UserDataJson::readPending)
        roundTrip(waiting(), UserDataJson::waiting, UserDataJson::readWaiting)
        roundTrip(waiting().copy(movement = null), UserDataJson::waiting, UserDataJson::readWaiting)
        val open = OpenRecording(
            9, Movement.CAR, 20813, 5, 420.5, 300, night = false, inside = true, outside = false, lines = emptyMap(), track = null,
            countedUntil = 0, points = emptyList(), automatic = true, metersBy = mapOf(Movement.WALK to 120.5, Movement.CAR to 300.0),
        )
        roundTrip(open, UserDataJson::openRecording, UserDataJson::readOpenRecording)
        roundTrip(track(), UserDataJson::track, UserDataJson::readTrack)
        roundTrip(track().copy(name = null), UserDataJson::track, UserDataJson::readTrack)
    }

    @Test fun `a stored open recording of version 1 is still read`() {
        file("recording.json").writeText(
            """{"version":1,"recording":9,"movement":"walk","day":20813,"savedMillis":1798362300000,"meters":420.5,""" +
                """"seconds":300,"night":false,"inside":true,"outside":false,""" +
                """"lines":{"09182":{"street":[[4778100,1183400,4778140,1183420]],"track":[],"path":[],"rail":[]}},""" +
                """"track":[[[47.781,11.834,1798362000000,4.8],[47.7814,11.8342,1798362005000,null]]],""" +
                """"countedUntil":1798362300000,"points":[[47.7815,11.8343,1798362290000,5]]}""",
        )
        assertEquals(
            OpenRecording(
                9, Movement.WALK, 20813, 1_798_362_300_000, 420.5, 300, night = false, inside = true, outside = false,
                mapOf("09182" to setOf(Line(RoadKind.STREET, listOf(4778100, 1183400, 4778140, 1183420)))),
                listOf(
                    listOf(
                        TrackPoint(47.781, 11.834, 1_798_362_000_000, 4.8f),
                        TrackPoint(47.7814, 11.8342, 1_798_362_005_000, null),
                    ),
                ),
                1_798_362_300_000, listOf(TrackPoint(47.7815, 11.8343, 1_798_362_290_000, 5f)),
            ),
            store.openRecording(),
        )
        assertEquals(10, store.nextRecording())
    }

    @Test fun `a waiting part with a movement is still read`() {
        file("waiting").mkdirs()
        file("waiting/w1.json").writeText(
            """{"version":1,"id":"w1","recording":8,"region":"09162","movement":"train","day":20812,""" +
                """"segments":[[[4813700,1157500,0,8],[4813740,1157520,12,null]]]}""",
        )
        assertEquals(Movement.TRAIN, store.waiting().single().movement)
        assertTrue(store.unreadable().isEmpty())
    }

    @Test fun `stored files carry no time`() {
        store.addLines("09182", setOf(line(0)))
        store.addWaiting(waiting())
        val region = unpacked("regions/09182.json")
        for (word in listOf("millis", "day", "movement", "recording")) assertFalse(word in region, word)
        assertFalse("millis" in unpacked("waiting/w1.json"))
    }

    @Test fun `the stored format of version 1 is still read`() {
        File(javaClass.getResource("/storage-v1")!!.toURI()).copyRecursively(dir, overwrite = true)

        val totals = Totals(3, 12500.5, 8000.0, 2, 2, 2, 20812, night = true, border = false)
        assertEquals(State(totals, setOf("distance-10", "recordings-1"), 7), store.state())
        assertEquals(listOf("09182"), store.regions())
        assertEquals(
            RegionData(
                "09182",
                setOf(
                    Line(RoadKind.STREET, listOf(4778100, 1183400, 4778140, 1183420)),
                    Line(RoadKind.PATH, listOf(-100, -200, -110, -210)),
                ),
                mapOf("09182132" to AreaSum(450.5, 0.0, 120.0, 0.0, 1)),
            ),
            store.region("09182"),
        )
        assertEquals(
            Pending(
                8, 1_798_300_000_000, RecordingSummary(2300.0, 20813, night = false, border = true),
                mapOf("09182" to setOf(Line(RoadKind.STREET, listOf(4778200, 1183500, 4778240, 1183520)))), null,
            ),
            store.pending(),
        )
        assertEquals(
            listOf(
                Waiting(
                    "wait-1", 8, "09162", Movement.WALK, 20812,
                    listOf(listOf(WaitingPoint(4813700, 1157500, 0, 8), WaitingPoint(4813740, 1157520, 12, null))),
                ),
            ),
            store.waiting(),
        )
        assertEquals(
            listOf(
                Track(
                    "track-1", Movement.BIKE, "Über die Höhe",
                    listOf(listOf(TrackPoint(47.781, 11.834, 1_798_300_000_000, 4.8f), TrackPoint(47.7814, 11.8342, null, null))),
                ),
            ),
            store.tracks(),
        )
    }

    @Test fun `lines without a kind are read`() {
        file("regions").mkdirs()
        file("regions/09182.json").writeText(
            """{"version":1,"region":"09182","lines":{"street":[[1,2,3,4]],"track":[],"path":[]},"done":{}}""",
        )
        assertEquals(setOf(Line(RoadKind.STREET, listOf(1, 2, 3, 4))), store.region("09182").lines)
    }

    @Test fun `unknown fields are ignored`() {
        file("state.json").writeText(
            Json.write(UserDataJson.state(State(lastRecording = 3)) + ("later" to true)),
        )
        assertEquals(3, store.state().lastRecording)
    }

    @Test fun `wrong shapes count as damaged`() {
        for (text in listOf("", "{", "[]", "{}", """{"version":1}""", """{"version":1,"totals":[],"stickers":[],"lastRecording":0}""")) {
            file("state.json").writeText(text)
            assertFalse(assertFailsWith<StorageException>(text) { store.state() }.newer)
        }
    }

    @Test fun `a newer version is told apart`() {
        file("state.json").writeText("""{"version":2}""")
        val error = assertFailsWith<StorageException> { store.state() }
        assertTrue(error.newer)
        assertEquals("state.json", error.file)
        assertFailsWith<StorageException> { store.addStickers(setOf("night-1")) }
        assertEquals("""{"version":2}""", file("state.json").readText())
    }
}
