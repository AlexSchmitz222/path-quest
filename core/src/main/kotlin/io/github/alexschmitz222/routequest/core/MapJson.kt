// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

/** Writes GeoJSON for the map. Coordinates are written as numbers with a point, whatever the language of the device. */
object MapJson {
    const val EMPTY = """{"type":"FeatureCollection","features":[]}"""

    /** Every district with its `id` and its `state` as [state] names it. */
    fun districts(districts: List<District>, state: (District) -> String): String = collection(districts) { district ->
        append("""{"type":"Feature","properties":{"id":""").append(Json.write(district.id))
        append(""","state":""").append(Json.write(state(district)))
        append("""},"geometry":{"type":"MultiPolygon","coordinates":[""")
        district.polygons.forEachIndexed { p, rings ->
            if (p > 0) append(',')
            append('[')
            rings.forEachIndexed { r, ring ->
                if (r > 0) append(',')
                append('[')
                // GeoJSON wants the first point again at the end.
                for (i in 0..ring.lat.size) {
                    if (i > 0) append(',')
                    append('[').append(ring.lon[i % ring.lon.size]).append(',').append(ring.lat[i % ring.lat.size]).append(']')
                }
                append(']')
            }
            append(']')
        }
        append("]}}")
    }

    /** Lines without any properties; what was tapped is looked up in the road file, by place. */
    fun lines(lines: List<List<Int>>): String = collection(lines) { e5 ->
        append("""{"type":"Feature","properties":{},"geometry":{"type":"LineString","coordinates":[""")
        for (i in 0 until e5.size / 2) {
            if (i > 0) append(',')
            append('[').append(e5[2 * i + 1] / RoadFile.E5).append(',').append(e5[2 * i] / RoadFile.E5).append(']')
        }
        append("]}}")
    }

    /** One point, such as where the user is. */
    fun point(lat: Double, lon: Double): String = collection(listOf(Unit)) {
        append("""{"type":"Feature","properties":{},"geometry":{"type":"Point","coordinates":[""")
        append(lon).append(',').append(lat).append("]}}")
    }

    private fun <T> collection(items: List<T>, write: StringBuilder.(T) -> Unit): String = buildString {
        append("""{"type":"FeatureCollection","features":[""")
        items.forEachIndexed { i, item ->
            if (i > 0) append(',')
            write(item)
        }
        append("]}")
    }
}
