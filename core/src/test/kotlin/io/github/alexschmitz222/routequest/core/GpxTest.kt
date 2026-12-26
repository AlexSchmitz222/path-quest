// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import java.io.ByteArrayInputStream
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GpxTest {
    private val time = 1_798_192_800_000L // 2026-12-25T10:00:00Z

    private fun read(text: String) = Gpx.read(ByteArrayInputStream(text.toByteArray()))

    private fun problem(text: String) = assertFailsWith<GpxException> { read(text) }.problem

    private fun point(lat: String? = "48.0", lon: String? = "11.0", time: String? = null): String {
        val attributes = listOfNotNull(lat?.let { "lat=\"$it\"" }, lon?.let { "lon=\"$it\"" }).joinToString(" ")
        return "<trkpt $attributes>${time?.let { "<time>$it</time>" } ?: ""}</trkpt>"
    }

    private fun trk(vararg points: String = arrayOf(point(), point("48.001")), head: String = "") =
        "<trk>$head<trkseg>${points.joinToString("")}</trkseg></trk>"

    private fun gpx(body: String) = "<gpx version=\"1.1\" xmlns=\"http://www.topografix.com/GPX/1/1\">$body</gpx>"

    private fun track(name: String?, vararg segments: Segment) = Track("id", Movement.BIKE, name, segments.toList())

    private val segment = listOf(TrackPoint(48.1234567, 11.5, time), TrackPoint(48.2, -11.6, null, 5f))

    @Test fun `written tracks are read back`() {
        val name = "Isar & <Berge> \"ü\" 🚲"
        val original = track(name, segment, listOf(TrackPoint(-33.0, 151.0, null), TrackPoint(-33.1, 151.1, time + 500)))
        val file = read(Gpx.write(original))
        val read = file.tracks.single()
        assertEquals(name, read.name)
        assertEquals(Movement.BIKE, read.movement)
        assertEquals(original.segments.map { it.size }, read.segments.map { it.size })
        for ((expected, actual) in original.segments.flatten().zip(read.segments.flatten())) {
            assertEquals(expected.lat, actual.lat, 0.000001)
            assertEquals(expected.lon, actual.lon, 0.000001)
            assertEquals(expected.millis, actual.millis)
            assertNull(actual.accuracy)
        }
        assertEquals(GpxNotes(pointsWithoutTime = 2), file.notes)
    }

    @Test fun `every movement is read back`() {
        for (movement in Movement.entries) {
            val written = Gpx.write(Track("id", movement, null, listOf(segment)))
            assertEquals(movement, read(written).tracks.single().movement)
        }
    }

    @Test fun `no name writes no name element`() {
        assertFalse("<name>" in Gpx.write(track(null, segment)))
    }

    @Test fun `decimal point also in German`() {
        val before = Locale.getDefault()
        Locale.setDefault(Locale.GERMANY)
        try {
            assertTrue("lat=\"48.123457\" lon=\"11.500000\"" in Gpx.write(track(null, segment)))
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test fun `characters forbidden in XML are removed from the name`() {
        val written = Gpx.write(track("a\u0001b\uFFFEc\uD800d", segment))
        assertEquals("abcd", read(written).tracks.single().name)
    }

    @Test fun `GPX 1_0, without a namespace and with a prefix`() {
        val body = trk()
        val old = "<gpx version=\"1.0\" xmlns=\"http://www.topografix.com/GPX/1/0\">$body</gpx>"
        val bare = "<gpx>$body</gpx>"
        val prefixed = "<g:gpx xmlns:g=\"http://www.topografix.com/GPX/1/1\"><g:trk><g:trkseg>" +
            "<g:trkpt lat=\"48\" lon=\"11\"/><g:trkpt lat=\"48.001\" lon=\"11\"/></g:trkseg></g:trk></g:gpx>"
        for (text in listOf(old, bare, prefixed)) assertEquals(2, read(text).tracks.single().segments.single().size)
    }

    private fun millis(value: String) =
        read(gpx(trk(point(time = value), point(time = value)))).tracks.single().segments.single().first().millis

    @Test fun `a time zone is converted to UTC`() {
        assertEquals(time, millis("2026-12-25T11:00:00+01:00"))
    }

    @Test fun `a time without a zone is UTC, with space around it`() {
        assertEquals(time, millis("\n  2026-12-25T10:00:00 "))
    }

    @Test fun `an unusable time keeps the point`() {
        val file = read(gpx(trk(point(time = "gestern"), point(time = "2026-12-25T10:00:00Z"))))
        assertEquals(listOf(null, time), file.tracks.single().segments.single().map { it.millis })
        assertEquals(1, file.notes.pointsWithoutTime)
        assertNull(millis("+999999999-01-01T00:00:00Z"))
    }

    @Test fun `points without a valid position are skipped`() {
        val file = read(gpx(trk(point(), point(lat = "abc"), point(lat = "91"), point(lat = null), point("48.001"))))
        assertEquals(3, file.notes.skippedPoints)
        assertEquals(listOf(48.0, 48.001), file.tracks.single().segments.single().map { it.lat })
    }

    @Test fun `not finite and missing longitude are skipped, too`() {
        val file = read(gpx(trk(point(), point(lat = "NaN"), point(lon = "Infinity"), point(lon = "181"), point(lon = null), point())))
        assertEquals(4, file.notes.skippedPoints)
    }

    @Test fun `only the name of the track counts`() {
        val head = "<extensions><name>nested</name></extensions><name>  </name>"
        val text = gpx("<metadata><name>File</name></metadata><wpt lat=\"48\" lon=\"11\"><name>Hut</name></wpt>${trk(head = head)}")
        assertNull(read(text).tracks.single().name)
    }

    @Test fun `a name in CDATA and entities is collected whole`() {
        val text = gpx(trk(head = "<name> A &amp; <![CDATA[<B>]]> </name>"))
        assertEquals("A & <B>", read(text).tracks.single().name)
    }

    @Test fun `two tracks are two entries`() {
        assertEquals(listOf("one", "two"), read(gpx(trk(head = "<name>one</name>") + trk(head = "<name>two</name>"))).tracks.map { it.name })
    }

    @Test fun `short segments and empty tracks fall away`() {
        val short = "<trk><trkseg>${point()}</trkseg></trk>"
        assertEquals(1, read(gpx(short + trk())).tracks.size)
        assertEquals(GpxProblem.NO_TRACK, problem(gpx(short)))
    }

    private val route = "<rte><rtept lat=\"48\" lon=\"11\"/></rte>"
    private val waypoint = "<wpt lat=\"48\" lon=\"11\"/>"

    @Test fun `only routes and waypoints is no track`() {
        assertEquals(GpxProblem.NO_TRACK, problem(gpx(route + waypoint)))
    }

    @Test fun `routes and waypoints are counted`() {
        val file = read(gpx(waypoint + waypoint + route + trk()))
        assertEquals(1, file.notes.routes)
        assertEquals(2, file.notes.waypoints)
        assertEquals(1, file.tracks.size)
    }

    @Test fun `no XML`() {
        val cut = gpx(trk()).dropLast(20)
        for (text in listOf("", "kein xml", cut)) assertEquals(GpxProblem.NOT_XML, problem(text))
    }

    @Test fun `broken bytes and an unknown encoding are no XML`() {
        val broken = "<gpx>".toByteArray() + byteArrayOf(0xC3.toByte(), 0x28) + "</gpx>".toByteArray()
        assertEquals(GpxProblem.NOT_XML, assertFailsWith<GpxException> { Gpx.read(ByteArrayInputStream(broken)) }.problem)
        assertEquals(GpxProblem.NOT_XML, problem("<?xml version=\"1.0\" encoding=\"nonsense\"?><gpx/>"))
    }

    @Test fun `another root is no GPX`() {
        assertEquals(GpxProblem.NOT_GPX, problem("<html></html>"))
    }

    @Test fun `a DOCTYPE is refused without reading the entity`() {
        val text = "<?xml version=\"1.0\"?><!DOCTYPE gpx [<!ENTITY host SYSTEM \"file:///etc/hostname\">]>" +
            gpx(trk(head = "<name>&host;</name>"))
        val error = assertFailsWith<GpxException> { read(text) }
        assertEquals(GpxProblem.NOT_GPX, error.problem)
        assertEquals("NOT_GPX", error.message)
        assertNull(error.cause)
    }

    @Test fun `the type preselects the movement`() {
        fun movement(type: String) = read(gpx(trk(head = "<type>$type</type>"))).tracks.single().movement
        assertEquals(Movement.BIKE, movement("Cycling"))
        assertEquals(Movement.TRAIN, movement("Train"))
        assertNull(movement("spaceship"))
    }

    @Test fun `the stream is left open`() {
        var closed = false
        val input = object : ByteArrayInputStream(gpx(trk()).toByteArray()) {
            override fun close() {
                closed = true
            }
        }
        Gpx.read(input)
        assertFalse(closed)
    }
}
