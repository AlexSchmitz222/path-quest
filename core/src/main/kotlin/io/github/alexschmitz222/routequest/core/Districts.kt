// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import kotlin.math.cos
import kotlin.math.hypot

/** Tells apart the two districts of the same name, such as the city and the county of Munich. */
enum class DistrictType { CITY, COUNTY }

/** A closed ring in degrees. */
class Ring(val lat: DoubleArray, val lon: DoubleArray)

/** [type] is only set where two districts share the [name]. Every polygon is an outer ring followed by its holes. */
class District(val id: String, val name: String, val type: DistrictType?, val polygons: List<List<Ring>>) {
    private val outer = polygons.map { it.first() }
    private val minLat = outer.minOf { it.lat.min() }
    private val maxLat = outer.maxOf { it.lat.max() }
    private val minLon = outer.minOf { it.lon.min() }
    private val maxLon = outer.maxOf { it.lon.max() }

    /** True inside the outline or at most [margin] metres away from it. */
    fun near(lat: Double, lon: Double, margin: Double): Boolean {
        val marginLat = margin / METERS_PER_DEGREE
        val marginLon = marginLat / cos(Math.toRadians(lat))
        if (lat !in minLat - marginLat..maxLat + marginLat || lon !in minLon - marginLon..maxLon + marginLon) return false
        return contains(lat, lon) || polygons.any { rings -> rings.any { distance(it, lat, lon) <= margin } }
    }

    /** Even-odd rule over all rings, so that holes are outside. */
    private fun contains(lat: Double, lon: Double): Boolean {
        var inside = false
        for (ring in polygons.flatten()) {
            var j = ring.lat.lastIndex
            for (i in ring.lat.indices) {
                if ((ring.lat[i] > lat) != (ring.lat[j] > lat) &&
                    lon < (ring.lon[j] - ring.lon[i]) * (lat - ring.lat[i]) / (ring.lat[j] - ring.lat[i]) + ring.lon[i]
                ) {
                    inside = !inside
                }
                j = i
            }
        }
        return inside
    }

    private fun distance(ring: Ring, lat: Double, lon: Double): Double {
        val shrink = cos(Math.toRadians(lat))
        var best = Double.POSITIVE_INFINITY
        var j = ring.lat.lastIndex
        for (i in ring.lat.indices) {
            val ax = (ring.lon[j] - lon) * shrink
            val ay = ring.lat[j] - lat
            val dx = (ring.lon[i] - ring.lon[j]) * shrink
            val dy = ring.lat[i] - ring.lat[j]
            val square = dx * dx + dy * dy
            val t = if (square > 0) (-(ax * dx + ay * dy) / square).coerceIn(0.0, 1.0) else 0.0
            best = minOf(best, hypot(ax + dx * t, ay + dy * t))
            j = i
        }
        return best * METERS_PER_DEGREE
    }

    private companion object {
        const val METERS_PER_DEGREE = Geo.EARTH_RADIUS * Math.PI / 180
    }
}

/**
 * The outlines of all German districts (`assets/districts.json`). They are simplified by up to about 440 m: good enough to
 * draw and to offer regions, never to decide which district a road belongs to.
 */
class Districts(val attribution: String, val all: List<District>) {
    private val byId = all.associateBy { it.id }

    fun of(id: String): District? = byId[id]

    /** Districts whose road data may be needed at this place. Empty outside Germany. */
    fun near(lat: Double, lon: Double, margin: Double = MARGIN): List<District> = all.filter { it.near(lat, lon, margin) }

    /** The districts that show up in [area], found from 9 × 9 places in it. */
    fun within(area: MapArea): List<District> {
        val south = area.south / RoadFile.E5
        val west = area.west / RoadFile.E5
        val latStep = (area.north - area.south) / RoadFile.E5 / (PROBES - 1)
        val lonStep = (area.east - area.west) / RoadFile.E5 / (PROBES - 1)
        val spacing = maxOf(latStep, lonStep * cos(Math.toRadians(south))) * Geo.EARTH_RADIUS * Math.PI / 180
        // Between two places there may be a corner of a district.
        val margin = maxOf(MIN_MARGIN, PROBE_MARGIN * spacing)
        return all.filter { district ->
            (0 until PROBES).any { i ->
                (0 until PROBES).any { j -> district.near(south + i * latStep, west + j * lonStep, margin) }
            }
        }
    }

    companion object {
        private const val PROBES = 9
        private const val PROBE_MARGIN = 0.75
        private const val MIN_MARGIN = 500.0

        /** Metres; more than the error of the outlines. */
        const val MARGIN = 1000.0

        fun parse(text: String): Districts {
            val root = Json.parse(text) as? Map<*, *> ?: throw JsonException("districts must be an object")
            if ((root["version"] as? Double)?.toInt() != 1) throw JsonException("unsupported version of the districts")
            val scale = root["scale"] as? Double ?: throw JsonException("missing scale")
            val all = (root["districts"] as? List<*> ?: throw JsonException("missing districts")).map { entry ->
                val d = entry as? Map<*, *> ?: throw JsonException("district must be an object")
                District(
                    d["id"] as? String ?: throw JsonException("missing id"),
                    d["name"] as? String ?: throw JsonException("missing name"),
                    (d["type"] as? String)?.let { type -> DistrictType.entries.first { it.name.lowercase() == type } },
                    (d["polygons"] as? List<*> ?: throw JsonException("missing polygons")).map { polygon ->
                        (polygon as List<*>).map { ring(it as List<*>, scale) }
                    },
                )
            }
            return Districts(root["attribution"] as? String ?: "", all)
        }

        /** Pairs of longitude and latitude, each as the difference to the pair before. */
        private fun ring(flat: List<*>, scale: Double): Ring {
            val lat = DoubleArray(flat.size / 2)
            val lon = DoubleArray(flat.size / 2)
            var x = 0.0
            var y = 0.0
            for (i in lat.indices) {
                x += flat[2 * i] as Double
                y += flat[2 * i + 1] as Double
                lon[i] = x / scale
                lat[i] = y / scale
            }
            return Ring(lat, lon)
        }
    }
}
