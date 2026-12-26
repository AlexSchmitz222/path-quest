// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

/** Small road files for tests: places are metres east and north of 48° N, 11° E. Writes the format of `packformat.py`. */
class RoadFixture(
    private val district: String = "09182", private val municipalities: List<String> = listOf("09182132", "09182120"),
) {
    class Road(val pieces: List<List<Pair<Int, Int>>>, val flags: Int, val municipality: Int, val name: Int, val links: List<List<Int>>)

    val roads = ArrayList<Road>()
    private val names = ArrayList<String>()

    /** A road through [places]; every stretch between two places is one piece. Returns the id of its first piece. */
    fun road(
        vararg places: Pair<Int, Int>, name: String? = null, kind: RoadKind = RoadKind.STREET, oneway: Boolean = false,
        modes: Int = if (kind == RoadKind.RAIL) 0 else 7, links: List<List<Int>>? = null, municipality: Int = 0, major: Boolean = false,
    ): Int {
        val first = roads.sumOf { it.pieces.size }
        val index = if (name == null) 0 else (names.indexOf(name).takeIf { it >= 0 } ?: names.size.also { names += name }) + 1
        val flags = kind.ordinal or (if (oneway) 4 else 0) or (if (links != null) 8 else 0) or (modes shl 4) or (if (major) 128 else 0)
        roads += Road(places.toList().zipWithNext { a, b -> listOf(a, b) }, flags, municipality, index, links.orEmpty())
        return first
    }

    fun bytes(format: Int = 1): ByteArray {
        val out = ByteArrayOutputStream()
        fun number(v: Int) { var n = v; while (n > 127) { out.write(n and 127 or 128); n = n shr 7 }; out.write(n) }
        fun signed(v: Int) = number(if (v >= 0) v * 2 else -v * 2 - 1)
        fun text(s: String) { val b = s.toByteArray(); number(b.size); out.write(b) }
        out.write("RQRD".toByteArray())
        number(format)
        text(district)
        listOf(municipalities, names).forEach { t -> number(t.size); t.forEach(::text) }
        number(roads.size)
        roads.forEach { number(it.flags) }
        roads.forEach { number(it.municipality) }
        roads.forEach { number(it.name) }
        roads.forEach { number(it.pieces.size) }
        roads.forEach { r -> r.pieces.forEach { number(it.size - 1) } }
        var lat = 0
        var lon = 0
        for (r in roads) for (p in listOf(r.pieces.first().first()) + r.pieces.flatMap { it.drop(1) }) {
            val (a, b) = e5(p)
            signed(a - lat)
            signed(b - lon)
            lat = a
            lon = b
        }
        var previous = 0
        for (r in roads) if (r.flags and 8 != 0) r.links.forEach { l ->
            number(l.size)
            l.forEach { signed(it - previous); previous = it }
        }
        return ByteArrayOutputStream().also { z -> GZIPOutputStream(z).use { it.write(out.toByteArray()) } }.toByteArray()
    }

    fun file(): RoadFile = RoadFile.read(bytes().inputStream())

    companion object {
        private const val LON = 1.11195 * 0.6691306 // metres per 1/100 000 degree of longitude at 48° N

        fun e5(p: Pair<Int, Int>): Pair<Int, Int> =
            4_800_000 + Math.round(p.second / 1.11195).toInt() to 1_100_000 + Math.round(p.first / LON).toInt()

        /** Points through [places] every [step] metres, one per [seconds]. */
        fun walk(vararg places: Pair<Int, Int>, step: Double = 10.0, seconds: Int = 7): Segment {
            val out = ArrayList<TrackPoint>()
            fun add(x: Double, y: Double) {
                out += TrackPoint(48 + y / 111_195, 11 + x / (LON * 100_000), out.size * seconds * 1000L, 5f)
            }
            for ((a, b) in places.toList().zipWithNext()) {
                val length = Math.hypot((b.first - a.first).toDouble(), (b.second - a.second).toDouble())
                val n = Math.ceil(length / step).toInt()
                for (i in 0 until n) add(a.first + (b.first - a.first) * i.toDouble() / n, a.second + (b.second - a.second) * i.toDouble() / n)
            }
            add(places.last().first.toDouble(), places.last().second.toDouble())
            return out
        }
    }
}
