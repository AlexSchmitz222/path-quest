// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import java.io.IOException
import java.io.InputStream
import java.util.zip.GZIPInputStream

/** The file is damaged, or ([newer]) written in a format this version of the app does not know. */
class RoadFileException(message: String, val newer: Boolean = false, cause: Throwable? = null) : Exception(message, cause)

/**
 * The road network of one district as written by `tools/roads/packformat.py`; `docs/data-format.md` describes the format.
 *
 * Edges run from junction to junction and are cut into pieces of at most 50 m, numbered through the whole file.
 * Everything is kept in flat arrays: a city has some hundred thousand pieces.
 */
class RoadFile private constructor(
    val district: String,
    /** Keys (8 digits) of the municipalities that edges refer to. */
    val municipalities: List<String>,
    private val names: List<String>,
    private val flags: ByteArray,
    private val municipalityOf: IntArray,
    private val nameOf: IntArray,
    /** Edge -> its first piece, with one more entry at the end. */
    private val firstPiece: IntArray,
    private val edgeOfPiece: IntArray,
    /** Piece -> index of its first point; it shares its last point with the next piece of the edge. */
    private val firstPoint: IntArray,
    private val lastPoint: IntArray,
    /** Coordinates of all points in 1/100 000 degree. */
    val latE5: IntArray,
    val lonE5: IntArray,
    private val firstLink: IntArray,
    private val linked: IntArray,
) {
    val edgeCount: Int get() = flags.size
    val pieceCount: Int get() = edgeOfPiece.size

    fun kind(edge: Int): RoadKind = RoadKind.entries[flags[edge].toInt() and KIND]

    /** Cars may only drive from the first to the last point. */
    fun oneway(edge: Int): Boolean = flags[edge].toInt() and ONEWAY != 0

    /** The edge only accompanies a street or railway (second carriageway, sidewalk, second track): it is matched, but never counted or drawn. */
    fun beside(edge: Int): Boolean = flags[edge].toInt() and BESIDE != 0

    /** From motorway to tertiary road, and railways except trams: drawn first when the map is zoomed out. */
    fun major(edge: Int): Boolean = flags[edge].toInt() and MAJOR != 0

    fun allows(edge: Int, movement: Movement): Boolean {
        val bit = when (movement) {
            Movement.CAR -> 1
            Movement.BIKE -> 2
            Movement.WALK -> 4
            Movement.TRAIN -> return kind(edge) == RoadKind.RAIL
        }
        return (flags[edge].toInt() shr MODES_SHIFT) and bit != 0
    }

    fun municipality(edge: Int): String = municipalities[municipalityOf[edge]]
    fun name(edge: Int): String? = nameOf[edge].let { if (it == 0) null else names[it - 1] }
    fun pieces(edge: Int): IntRange = firstPiece[edge] until firstPiece[edge + 1]
    fun edge(piece: Int): Int = edgeOfPiece[piece]
    /** Indices into [latE5] and [lonE5]. */
    fun points(piece: Int): IntRange = firstPoint[piece]..lastPoint[piece]

    /** The counted pieces that [piece] stands for: itself, or what it accompanies (possibly nothing). */
    fun counted(piece: Int): IntArray =
        if (beside(edgeOfPiece[piece])) linked.copyOfRange(firstLink[piece], firstLink[piece + 1]) else intArrayOf(piece)

    /** What is stored of a piece when it is collected. */
    fun line(piece: Int): Line = Line(kind(edgeOfPiece[piece]), points(piece).flatMap { listOf(latE5[it], lonE5[it]) })

    /** The counted pieces whose line is one of the stored [lines]; lines from other road data are not found. */
    fun piecesOf(lines: Set<Line>): Set<Int> {
        // Compared by their first point, because a city has too many pieces to turn all of them into lines.
        val starts = lines.groupBy { place(it.e5[0], it.e5[1]) }
        return (0 until pieceCount).filterTo(HashSet()) { piece ->
            val first = firstPoint[piece]
            starts[place(latE5[first], lonE5[first])]?.contains(line(piece)) == true && !beside(edgeOfPiece[piece])
        }
    }

    private fun place(lat: Int, lon: Int) = lat.toLong() shl 32 or (lon.toLong() and 0xffffffffL)

    fun meters(piece: Int): Double {
        var sum = 0.0
        for (i in firstPoint[piece] until lastPoint[piece]) {
            sum += Geo.distance(latE5[i] / E5, lonE5[i] / E5, latE5[i + 1] / E5, lonE5[i + 1] / E5)
        }
        return sum
    }

    /** Everything that can be collected, for counting. */
    fun countedPieces(): List<RoadPiece> = (0 until pieceCount).filter { !beside(edgeOfPiece[it]) }.map {
        val e = edgeOfPiece[it]
        RoadPiece(it, kind(e), meters(it), municipality(e), name(e))
    }

    companion object {
        const val FORMAT = 1
        const val E5 = 100_000.0
        private const val KIND = 3
        private const val ONEWAY = 4
        private const val BESIDE = 8
        private const val MODES_SHIFT = 4
        private const val MAJOR = 128

        /** Reads a compressed road file; the stream is not closed. */
        fun read(input: InputStream): RoadFile = try {
            Reader(GZIPInputStream(input).readBytes()).file()
        } catch (e: IOException) {
            throw RoadFileException("damaged road file", cause = e)
        } catch (e: IndexOutOfBoundsException) {
            throw RoadFileException("damaged road file", cause = e)
        }
    }

    private class Reader(private val data: ByteArray) {
        private var at = 0

        fun number(): Int {
            var value = 0
            var shift = 0
            while (true) {
                val b = data[at++].toInt()
                value = value or ((b and 127) shl shift)
                if (b >= 0) return value
                shift += 7
                if (shift > 28) throw RoadFileException("number too large")
            }
        }

        fun signed(): Int = number().let { if (it and 1 == 0) it ushr 1 else -(it ushr 1) - 1 }

        /** Everything that is counted takes at least one byte, so a larger number is damage (and must not allocate memory). */
        fun count(): Int = limited(number())
        fun limited(n: Int): Int = n.also { if (it !in 0..data.size) throw RoadFileException("implausible count") }

        fun text(): String {
            val size = count()
            return String(data, at, size, Charsets.UTF_8).also { at += size }
        }

        fun file(): RoadFile {
            if (data.size < 5 || String(data, 0, 4, Charsets.ISO_8859_1) != "RQRD") throw RoadFileException("not a road file")
            at = 4
            val format = number()
            if (format != FORMAT) throw RoadFileException("format $format", newer = format > FORMAT)
            val district = text()
            val municipalities = List(count()) { text() }
            val names = List(count()) { text() }
            val edges = count()
            val flags = ByteArray(edges) {
                number().also { f -> if (f > 255) throw RoadFileException("unknown flags") }.toByte()
            }
            val municipalityOf = IntArray(edges) { number().also { m -> municipalities[m] } }
            val nameOf = IntArray(edges) { number().also { n -> if (n > names.size) throw RoadFileException("unknown name") } }
            val firstPiece = IntArray(edges + 1)
            for (e in 0 until edges) firstPiece[e + 1] = firstPiece[e] + count()
            val pieces = limited(firstPiece[edges])
            val edgeOfPiece = IntArray(pieces)
            val firstPoint = IntArray(pieces)
            val lastPoint = IntArray(pieces)
            var point = 0
            for (e in 0 until edges) {
                for (p in firstPiece[e] until firstPiece[e + 1]) {
                    edgeOfPiece[p] = e
                    firstPoint[p] = point
                    point += count()
                    lastPoint[p] = point
                }
                point++ // the last point of an edge is not shared with the next edge
            }
            val latE5 = IntArray(limited(point))
            val lonE5 = IntArray(point)
            var lat = 0
            var lon = 0
            for (i in 0 until point) {
                lat += signed()
                lon += signed()
                latE5[i] = lat
                lonE5[i] = lon
            }
            val firstLink = IntArray(pieces + 1)
            var linked = IntArray(pieces)
            var links = 0
            var previous = 0
            for (p in 0 until pieces) {
                if (flags[edgeOfPiece[p]].toInt() and BESIDE != 0) {
                    repeat(count()) {
                        previous += signed()
                        if (previous !in 0 until pieces) throw RoadFileException("link to an unknown piece")
                        if (links == linked.size) linked = linked.copyOf(links * 2 + 16)
                        linked[links++] = previous
                    }
                }
                firstLink[p + 1] = links
            }
            if (at != data.size) throw RoadFileException("unexpected data at the end")
            return RoadFile(
                district, municipalities, names, flags, municipalityOf, nameOf, firstPiece, edgeOfPiece, firstPoint, lastPoint,
                latE5, lonE5, firstLink, linked.copyOf(links),
            )
        }
    }
}
