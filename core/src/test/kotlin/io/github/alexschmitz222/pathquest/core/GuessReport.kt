// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import java.io.File
import java.time.ZoneOffset
import java.util.Random

/** A part of a journey that was travelled in one way, with a point for every second and the lines it really used. */
private class Part(val movement: Movement, val points: List<TrackPoint>, val truth: Set<Line>)

private class Result(val lines: Set<Line>, val seconds: Map<Movement, Long>)

private class GuessReport(private val files: List<RoadFile>, private val districts: Districts, private val slowestBike: Double) {
    private val networks = Movement.entries.associateWith { RoadNetwork(files, it) }
    private val source = object : RoadSource {
        private val byId = files.associateBy { it.district }
        override fun has(district: String) = district in byId
        override fun file(district: String) = byId[district]
    }

    /** Of [kinds] in order, each beginning about where the one before ended; between them somebody waits for a while. */
    private fun journey(kinds: List<Movement>, reception: Reception, seed: Long): List<Part>? {
        val random = Random(seed)
        val main = kinds.indexOfFirst { it != Movement.WALK }.coerceAtLeast(0)
        fun drive(i: Int, near: TrackPoint?): Pair<List<TrackPoint>, Set<Line>>? {
            val network = networks.getValue(kinds[i])
            val journey = Simulator(network, random.nextLong(), slowestBike).journey(METERS.getValue(kinds[i]), reception, near) ?: return null
            if (journey.everySecond.size < 100) return null
            val truth = Matcher(network).collected(journey.stretches)
                .flatMapTo(HashSet()) { (file, pieces) -> pieces.map(files[file]::line) }
            return journey.everySecond to truth
        }
        val legs = arrayOfNulls<Pair<List<TrackPoint>, Set<Line>>>(kinds.size)
        legs[main] = drive(main, null) ?: return null
        // Backwards from its start, because the simulator cannot aim at a place; only people on foot may do that.
        for (i in main - 1 downTo 0) {
            val (points, truth) = drive(i, legs[i + 1]!!.first.first()) ?: return null
            val end = points.last().millis!!
            legs[i] = points.asReversed().map { it.copy(millis = end - it.millis!!) } to truth
        }
        for (i in main + 1..kinds.lastIndex) legs[i] = drive(i, legs[i - 1]!!.first.last()) ?: return null
        var start = 0L
        return legs.mapIndexed { i, leg ->
            val (points, truth) = leg!!
            val moved = points.map { it.copy(millis = start + it.millis!!) }
            val wait = (1..if (i < kinds.lastIndex) 30 + random.nextInt(240) else 0).map { second ->
                val end = moved.last()
                end.copy(
                    lat = end.lat + random.nextGaussian() * 0.00003, lon = end.lon + random.nextGaussian() * 0.00004,
                    millis = end.millis!! + second * 1000,
                )
            }
            start = (wait.lastOrNull() ?: moved.last()).millis!! + 1000
            Part(kinds[i], moved + wait, truth)
        }
    }

    /** As when the road data is loaded only after the journey: everything waits first. */
    private fun recordWithoutRoads(points: List<TrackPoint>, chosen: Movement?, collectors: Collectors): Set<Line> {
        val none = object : RoadSource {
            override fun has(district: String) = false
            override fun file(district: String): RoadFile? = null
        }
        val lines = HashSet<Line>()
        val empty = Collectors(districts, RoadKind.entries.toSet(), none)
        val guess = MovementGuess(collectors)
        val last = HashMap<String, Leg>()
        record(points, chosen, empty) { leg, found ->
            for ((region, segments) in found.waiting) {
                if (!source.has(region)) continue
                val movement = leg.movement.takeIf { leg.known }
                val waiting = Waiting("w", 1, region, movement, 0, segments.map { it.toWaiting(movement, 0) })
                if (movement != null) {
                    collectors.of(movement).collectWaiting(waiting).lines.values.forEach { lines += it }
                    last[region] = leg
                    continue
                }
                for (late in waiting.track().flatMap { guess.late(it, last[region]) }) {
                    collectors.of(late.movement).collectWaiting(late.segments).lines.values.forEach { lines += it }
                    last[region] = late
                }
            }
        }
        return lines
    }

    /** [chosen]: null if the recording has to find out. */
    private fun record(
        points: List<TrackPoint>, chosen: Movement?, collectors: Collectors, each: (Leg, Found) -> Unit = { _, _ -> },
    ): Result {
        val recorder = Recorder(chosen, ZoneOffset.UTC, true, if (chosen == null) MovementGuess(collectors) else null)
        val lines = HashSet<Line>()
        val seconds = HashMap<Movement, Long>()
        fun take(block: Block?) = block?.legs?.forEach { leg ->
            seconds.merge(leg.movement, (leg.points.last().millis!! - leg.points.first().millis!!) / 1000, Long::plus)
            for (segment in leg.segments) {
                val found = collectors.of(leg.movement).collect(segment)
                found.lines.values.forEach { lines += it }
                each(leg, found)
            }
        }
        val pace = Pace(Accuracy.SAVING)
        var next = 0L
        for (point in points) {
            if (point.millis!! < next) continue
            take(recorder.add(point))
            pace.heard(recorder.speed, point.millis)
            next = point.millis + pace.seconds(recorder.movement, charging = false) * 1000
        }
        take(recorder.finish())
        return Result(lines, seconds)
    }

    fun line(kinds: List<Movement>, reception: Reception, seeds: LongRange): String {
        val collectors = Collectors(districts, RoadKind.entries.toSet(), source)
        val found = DoubleArray(3)
        val both = DoubleArray(3)
        var truth = 0.0
        val seconds = HashMap<Movement, Long>()
        fun Set<Line>.meters() = sumOf { it.meters() }
        for (seed in seeds) {
            val parts = journey(kinds, reception, seed) ?: continue
            val real = parts.flatMapTo(HashSet()) { it.truth }
            val hand = parts.flatMapTo(HashSet()) { record(it.points, it.movement, collectors).lines }
            val auto = record(parts.flatMap { it.points }, null, collectors)
            truth += real.meters()
            val later = recordWithoutRoads(parts.flatMap { it.points }, null, collectors)
            for ((i, lines) in listOf(hand, auto.lines, later).withIndex()) {
                found[i] += lines.meters()
                both[i] += lines.intersect(real).meters()
            }
            auto.seconds.forEach { (movement, time) -> seconds.merge(movement, time, Long::plus) }
        }
        if (truth == 0.0) return "${kinds.joinToString("+") { it.id }}: no journeys"
        val share = both.map { 100 * it / truth }
        val wrong = both.indices.map { 100 * (found[it] - both[it]) / found[it] }
        fun verdict(i: Int) = if (share[0] - share[i] <= 3 && wrong[i] - wrong[0] <= 1) "ok    " else "MISSED"
        val all = seconds.values.sum().toDouble()
        val guesses = seconds.entries.sortedByDescending { it.value }.joinToString { "${it.key.id} ${Math.round(100 * it.value / all)} %" }
        return "%-16s %-6s found %5.1f  wrong %4.1f | guessed %5.1f %4.1f %s | roads later %5.1f %4.1f %s | %s".format(
            kinds.joinToString("+") { it.id }, reception.name.lowercase(), share[0], wrong[0], share[1], wrong[1], verdict(1),
            share[2], wrong[2], verdict(2), guesses,
        )
    }

    companion object {
        val METERS = mapOf(Movement.CAR to 12_000.0, Movement.BIKE to 6000.0, Movement.WALK to 1500.0, Movement.TRAIN to 20_000.0)
    }
}

/**
 * Arguments: directory with road files, districts (09162+09184), journeys, optionally the kinds of journeys (walk+train+walk,car),
 * the first random seed and the speed of the slowest bicycle in metres per second (8 for racing bicycles). Prints what is found
 * and wrong with the movement chosen by hand, with the guessed one, and if the road data came only after the journey; then the
 * share of time of every guess.
 */
fun main(args: Array<String>) {
    val files = args[1].split("+").map { id -> File(args[0], "$id.roads.gz").inputStream().use { RoadFile.read(it) } }
    val districts = Districts.parse(File("../app/src/main/assets/districts.json").readText())
    val report = GuessReport(files, districts, args.getOrNull(5)?.toDouble() ?: 3.5)
    val first = args.getOrNull(4)?.toLong() ?: 1
    val seeds = first until first + args[2].toInt()
    val kinds = (args.getOrNull(3)?.split(",") ?: listOf("car", "bike", "walk", "train", "walk+train+walk", "walk+car", "car+walk"))
        .map { kind -> kind.split("+").map { Movement.of(it)!! } }
    val runs = kinds.flatMap { kind -> listOf(Reception.NORMAL, Reception.BAD).map { kind to it } }
    println(runs.parallelStream().map { (kind, reception) -> report.line(kind, reception, seeds) }.toList().joinToString("\n"))
}
