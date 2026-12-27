// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import java.io.File

/** So that a written journey has a date of the present; the simulator counts from zero. */
private const val START = 1_798_362_000_000L

/** Arguments: directory with road files, districts (09162+09184), movement, metres, seconds between points, GPX file. */
fun main(args: Array<String>) {
    val (folder, ids, kind, meters, interval) = args
    val movement = requireNotNull(Movement.of(kind)) { "unknown movement" }
    val files = ids.split("+").map { id -> File(folder, "$id.roads.gz").inputStream().use { RoadFile.read(it) } }
    val simulator = Simulator(RoadNetwork(files, movement), 42L)
    // A journey fails now and then, for example at the end of a dead end.
    val journey = requireNotNull((1..20).firstNotNullOfOrNull { simulator.journey(meters.toDouble(), Reception.NORMAL) })
    val segment = journey.everySecond.filter { it.millis!! / 1000 % interval.toInt() == 0L }
        .map { it.copy(millis = START + it.millis!!) }
    val track = Track("journey", movement, null, listOf(segment))
    File(args[5]).writeText(Gpx.write(track))
    val clean = Tracks.clean(track.segments, movement)
    println("${Math.round(Tracks.length(clean))} m, ${Measures.duration(Tracks.duration(clean) ?: 0)}, ${segment.size} points")
}
