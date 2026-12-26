// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.ext.DefaultHandler2
import java.io.CharConversionException
import java.io.FilterInputStream
import java.io.InputStream
import java.io.StringReader
import java.io.UnsupportedEncodingException
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.Locale
import javax.xml.parsers.SAXParserFactory

enum class GpxProblem { NOT_XML, NOT_GPX, NO_TRACK }

/** The file cannot be used. The app maps [problem] to a text. */
class GpxException(val problem: GpxProblem, cause: Throwable? = null) : Exception(problem.name, cause)

/** What was in the file but could not be used, so that the app can say so. */
data class GpxNotes(val skippedPoints: Int = 0, val pointsWithoutTime: Int = 0, val routes: Int = 0, val waypoints: Int = 0)

data class GpxTrack(val name: String?, val movement: Movement?, val segments: List<Segment>)

data class GpxFile(val tracks: List<GpxTrack>, val notes: GpxNotes)

/** GPX 1.0 and 1.1 of other devices and apps in, GPX 1.1 out. */
object Gpx {
    /** Throws [GpxException]; an error of the stream itself stays an IOException. Does not close [input]. */
    fun read(input: InputStream): GpxFile {
        val handler = GpxHandler()
        // The parser closes what it reads, but the stream belongs to the caller.
        val open = object : FilterInputStream(input) {
            override fun close() = Unit
        }
        // No cause is passed on: messages of the parser can quote the file.
        try {
            val parser = SAXParserFactory.newInstance().apply { isNamespaceAware = true }.newSAXParser()
            parser.setProperty("http://xml.org/sax/properties/lexical-handler", handler)
            parser.parse(open, handler)
        } catch (e: NotGpx) {
            throw GpxException(GpxProblem.NOT_GPX)
        } catch (e: SAXException) {
            throw GpxException(GpxProblem.NOT_XML)
        } catch (e: CharConversionException) {
            throw GpxException(GpxProblem.NOT_XML)
        } catch (e: UnsupportedEncodingException) {
            throw GpxException(GpxProblem.NOT_XML)
        }
        if (handler.tracks.isEmpty()) throw GpxException(GpxProblem.NO_TRACK)
        return GpxFile(handler.tracks, handler.notes)
    }

    fun write(track: Track): String = buildString {
        appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        appendLine("""<gpx version="1.1" creator="Route Quest" xmlns="http://www.topografix.com/GPX/1/1">""")
        appendLine("<trk>")
        track.name?.let { appendLine("<name>${escape(it)}</name>") }
        appendLine("<type>${track.movement.id}</type>")
        for (segment in track.segments) {
            appendLine("<trkseg>")
            segment.forEach { appendPoint(it) }
            appendLine("</trkseg>")
        }
        appendLine("</trk>")
        appendLine("</gpx>")
    }

    private fun StringBuilder.appendPoint(point: TrackPoint) {
        append("""<trkpt lat="${degrees(point.lat)}" lon="${degrees(point.lon)}">""")
        point.millis?.let { append("<time>${Instant.ofEpochMilli(it)}</time>") }
        appendLine("</trkpt>")
    }

    private fun degrees(value: Double): String = String.format(Locale.ROOT, "%.6f", value)

    private fun escape(text: String): String = buildString {
        // By code point, so that emoji stay whole while halves of them are dropped.
        text.codePoints().filter(::allowedInXml).forEach { appendCodePoint(it) }
    }.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun allowedInXml(code: Int): Boolean =
        code == '\t'.code || code == '\n'.code || code == '\r'.code ||
            code in 0x20..0xD7FF || code in 0xE000..0xFFFD || code >= 0x10000
}

/** Ends the parsing from inside the handler. A SAXException, because the parser wraps everything else in one. */
private class NotGpx : SAXException()

/** Collects the tracks while the parser walks through the file. Elements are known by their local name only. */
private class GpxHandler : DefaultHandler2() {
    val tracks = mutableListOf<GpxTrack>()
    var notes = GpxNotes()
        private set

    private val path = ArrayList<String>()
    private val text = StringBuilder()
    private var name: String? = null
    private var movement: Movement? = null
    private var segments = mutableListOf<Segment>()
    private var points = mutableListOf<TrackPoint>()
    private var position: Pair<Double, Double>? = null
    private var millis: Long? = null

    // A DOCTYPE can declare entities that read local files or blow up in memory, and GPX needs none.
    override fun startDTD(name: String?, publicId: String?, systemId: String?): Unit =
        throw NotGpx()

    override fun resolveEntity(name: String?, publicId: String?, baseURI: String?, systemId: String?) =
        InputSource(StringReader(""))

    override fun startElement(uri: String, localName: String, qName: String, attributes: Attributes) {
        val parent = path.lastOrNull()
        if (parent == null && localName != "gpx") throw NotGpx()
        path.add(localName)
        text.setLength(0)
        when {
            localName == "trk" && parent == "gpx" -> {
                name = null
                movement = null
                segments = mutableListOf()
            }
            localName == "trkseg" && parent == "trk" -> points = mutableListOf()
            localName == "trkpt" && parent == "trkseg" -> {
                position = position(attributes)
                millis = null
            }
            localName == "rte" && parent == "gpx" -> notes = notes.copy(routes = notes.routes + 1)
            localName == "wpt" && parent == "gpx" -> notes = notes.copy(waypoints = notes.waypoints + 1)
        }
    }

    override fun characters(ch: CharArray, start: Int, length: Int) {
        text.appendRange(ch, start, start + length)
    }

    override fun endElement(uri: String, localName: String, qName: String) {
        path.removeAt(path.lastIndex)
        val parent = path.lastOrNull()
        val value = text.toString().trim()
        text.setLength(0)
        when {
            localName == "name" && parent == "trk" -> name = value.ifEmpty { null }
            localName == "type" && parent == "trk" -> movement = movementOf(value)
            localName == "time" && parent == "trkpt" -> millis = millisOf(value)
            localName == "trkpt" && parent == "trkseg" -> endPoint()
            localName == "trkseg" && parent == "trk" -> if (points.size >= 2) segments.add(points)
            localName == "trk" && parent == "gpx" -> if (segments.isNotEmpty()) tracks.add(GpxTrack(name, movement, segments))
        }
    }

    private fun endPoint() {
        val (lat, lon) = position ?: run {
            notes = notes.copy(skippedPoints = notes.skippedPoints + 1)
            return
        }
        if (millis == null) notes = notes.copy(pointsWithoutTime = notes.pointsWithoutTime + 1)
        points.add(TrackPoint(lat, lon, millis))
    }

    // NaN and infinity fail the range checks, too.
    private fun position(attributes: Attributes): Pair<Double, Double>? {
        val lat = attributes.getValue("lat")?.toDoubleOrNull()?.takeIf { it in -90.0..90.0 } ?: return null
        val lon = attributes.getValue("lon")?.toDoubleOrNull()?.takeIf { it in -180.0..180.0 } ?: return null
        return lat to lon
    }

    private fun millisOf(value: String): Long? = try {
        val instant = try {
            OffsetDateTime.parse(value).toInstant()
        } catch (e: DateTimeException) {
            LocalDateTime.parse(value).toInstant(ZoneOffset.UTC)
        }
        instant.toEpochMilli()
    } catch (e: DateTimeException) {
        null
    } catch (e: ArithmeticException) {
        // A year too far away for milliseconds.
        null
    }

    private fun movementOf(type: String): Movement? = when (type.lowercase(Locale.ROOT)) {
        "car", "driving" -> Movement.CAR
        "bike", "biking", "cycling" -> Movement.BIKE
        "walk", "walking", "hiking", "running" -> Movement.WALK
        "train", "rail", "tram" -> Movement.TRAIN
        else -> null
    }
}
