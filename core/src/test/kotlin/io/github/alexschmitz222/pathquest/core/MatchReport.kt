// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import java.io.File
import java.util.Random
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

/** How wrong the receiver is. [drift]: slowly wandering error; [echo]: metres of the errors near buildings. */
enum class Reception(val drift: Double, val white: Double, val echo: Double, val echoesPerHour: Double, val lossesPerHour: Double) {
    GOOD(3.0, 0.8, 0.0, 0.0, 0.0),
    NORMAL(5.0, 1.5, 18.0, 6.0, 1.0),
    BAD(9.0, 3.0, 30.0, 20.0, 5.0),
}

/** A simulated journey along the real road network: the truth is known, so mistakes of the matcher can be counted. */
class Journey(val stretches: List<Stretch>, val seconds: Int, val everySecond: List<TrackPoint>)

/** [slowestBike]: metres per second; the fastest one is 3.5 faster. */
class Simulator(private val network: RoadNetwork, seed: Long, private val slowestBike: Double = 3.5) {
    private val random = Random(seed)
    private val edges = (0 until network.edgeCount).filter { network.allows(it) }.toIntArray()

    /** Heads for random destinations the way people do: roughly the short way, but not exactly. */
    fun journey(meters: Double, reception: Reception, near: TrackPoint? = null): Journey? {
        val taste = HashMap<Int, Double>()
        fun taste(edge: Int) = taste.getOrPut(edge) { exp(random.nextGaussian() * 0.35) }
        val first = if (near == null) edges[random.nextInt(edges.size)] else {
            val around = network.near(network.toX(near.lon), network.toY(near.lat), 200.0).ifEmpty { return null }
            around[random.nextInt(minOf(5, around.size))].position.edge
        }
        var node = network.endNode(first)
        val route = arrayListOf(first * 2)
        var total = network.length(first)
        var tries = 0
        while (total < meters) {
            if (++tries > 30) return null
            val leg = walkTo(node, minOf(meters - total, 4000.0).coerceAtLeast(300.0), route.last(), ::taste) ?: continue
            for (exit in leg) {
                route += exit
                total += network.length(exit shr 1)
                node = if (exit and 1 == 0) network.endNode(exit shr 1) else network.startNode(exit shr 1)
            }
        }
        return drive(route, reception)
    }

    private fun walkTo(from: Int, meters: Double, arrivedBy: Int, taste: (Int) -> Double): List<Int>? {
        val cost = hashMapOf(from to 0.0)
        val length = hashMapOf(from to 0.0)
        val by = HashMap<Int, Int>()
        val origin = HashMap<Int, Int>()
        val done = HashSet<Int>()
        val queue = java.util.PriorityQueue<Pair<Double, Int>>(compareBy { it.first })
        queue += 0.0 to from
        val goals = ArrayList<Int>()
        while (queue.isNotEmpty() && goals.size < 40) {
            val (c, node) = queue.poll()
            if (!done.add(node)) continue
            if (length.getValue(node) >= meters * 0.9) { goals += node; continue }
            for (exit in network.exits(node)) {
                val edge = exit shr 1
                if (node == from && edge == arrivedBy shr 1) continue // no turning round on the spot
                if (network.movement == Movement.TRAIN && turnsBack(by[node] ?: arrivedBy, exit)) continue
                val next = if (exit and 1 == 0) network.endNode(edge) else network.startNode(edge)
                val value = c + network.length(edge) * taste(edge)
                if (value < (cost[next] ?: Double.POSITIVE_INFINITY)) {
                    cost[next] = value
                    length[next] = length.getValue(node) + network.length(edge)
                    by[next] = exit
                    origin[next] = node
                    queue += value to next
                }
            }
        }
        if (goals.isEmpty()) return null
        var node = goals[random.nextInt(goals.size)]
        val out = ArrayList<Int>()
        while (node != from) { out += by.getValue(node); node = origin.getValue(node) }
        return out.asReversed()
    }

    /** Trains leave a switch the way they came in, never back along the other branch. */
    private fun turnsBack(arrival: Int, exit: Int): Boolean {
        fun heading(way: Int, atEnd: Boolean): Pair<Double, Double> {
            val length = network.length(way shr 1)
            val step = minOf(10.0, length)
            val along = if (atEnd) length - step to length else 0.0 to step
            val (a, b) = if (way and 1 == 0) along else length - along.first to length - along.second
            val (ax, ay) = network.place(way shr 1, a)
            val (bx, by) = network.place(way shr 1, b)
            return bx - ax to by - ay
        }
        val (ax, ay) = heading(arrival, atEnd = true)
        val (bx, by) = heading(exit, atEnd = false)
        return ax * bx + ay * by < 0
    }

    private fun speed(edge: Int): Double {
        val file = network.files[network.fileIndex(edge)]
        val local = network.localEdge(edge)
        val motorway = !file.allows(local, Movement.WALK)
        return when (network.movement) {
            Movement.CAR -> if (motorway) 25 + random.nextDouble() * 14 else if (file.name(local) != null) 8 + random.nextDouble() * 6 else 14 + random.nextDouble() * 12
            Movement.BIKE -> slowestBike + random.nextDouble() * 3.5
            Movement.WALK -> 1.0 + random.nextDouble() * 0.6
            Movement.TRAIN -> if (file.major(local)) 18 + random.nextDouble() * 22 else 6 + random.nextDouble() * 8
        }
    }

    private fun drive(route: List<Int>, reception: Reception): Journey {
        val points = ArrayList<TrackPoint>()
        var ex = random.nextGaussian() * reception.drift / sqrt(2.0)
        var ey = random.nextGaussian() * reception.drift / sqrt(2.0)
        var echoUntil = -1
        var echoX = 0.0
        var echoY = 0.0
        var lostUntil = -1
        val keep = exp(-1.0 / 40) // the drift changes over about 40 seconds
        val kick = reception.drift / sqrt(2.0) * sqrt(1 - keep * keep)
        val side = if (random.nextBoolean()) 1 else -1
        var second = 0
        fun measure(x: Double, y: Double) {
            ex = ex * keep + random.nextGaussian() * kick
            ey = ey * keep + random.nextGaussian() * kick
            if (second > echoUntil && random.nextDouble() < reception.echoesPerHour / 3600) {
                echoUntil = second + 15 + random.nextInt(40)
                val angle = random.nextDouble() * 2 * Math.PI
                echoX = cos(angle) * reception.echo
                echoY = sin(angle) * reception.echo
            }
            if (second > lostUntil && random.nextDouble() < reception.lossesPerHour / 3600) lostUntil = second + 15 + random.nextInt(60)
            val echo = second <= echoUntil
            if (second > lostUntil) {
                val mx = x + ex + random.nextGaussian() * reception.white + if (echo) echoX else 0.0
                val my = y + ey + random.nextGaussian() * reception.white + if (echo) echoY else 0.0
                val claimed = (reception.drift * 1.2 + if (echo) reception.echo * 0.5 else 0.0).toFloat()
                points += TrackPoint(network.toLat(my), network.toLon(mx), second * 1000L, claimed)
            }
            second++
        }
        var rest = 0.0
        for (exit in route) {
            val edge = exit shr 1
            val length = network.length(edge)
            val speed = speed(edge)
            // People walk at the side of a road without a mapped sidewalk, cars and bicycles in their lane.
            val file = network.files[network.fileIndex(edge)]
            val local = network.localEdge(edge)
            val street = file.kind(local) == RoadKind.STREET && !file.oneway(local)
            val offset = when {
                !street -> 0.0 // rails too
                network.movement == Movement.WALK -> 5.0 * side
                else -> 2.0
            }
            var at = rest
            while (at < length) {
                val position = if (exit and 1 == 0) at else length - at
                val (x, y) = network.place(edge, position)
                val (ax, ay) = network.place(edge, (position - 1).coerceAtLeast(0.0))
                val (bx, by) = network.place(edge, (position + 1).coerceAtMost(length))
                val norm = hypot(bx - ax, by - ay).coerceAtLeast(1e-6) * if (exit and 1 == 0) 1 else -1
                measure(x + (by - ay) / norm * offset, y - (bx - ax) / norm * offset)
                at += speed
            }
            rest = at - length
            if (random.nextDouble() < 0.06) { // a traffic light, a look at the phone
                val (x, y) = network.place(edge, if (exit and 1 == 0) length else 0.0)
                repeat(5 + (-ln(1 - random.nextDouble()) * 20).toInt().coerceAtMost(90)) { measure(x, y) }
            }
        }
        return Journey(route.map { Stretch(it shr 1, 0.0, network.length(it shr 1)) }, second, points)
    }
}

/** Counts what the matcher finds of a journey, and what it finds beside it. */
private class Score(private val files: List<RoadFile>) {
    var truth = 0.0
        private set
    var found = 0.0
        private set
    var right = 0.0
        private set

    fun add(real: Map<Int, Set<Int>>, got: Map<Int, Set<Int>>) {
        for ((i, file) in files.withIndex()) {
            val a = real[i].orEmpty()
            val b = got[i].orEmpty()
            truth += a.sumOf(file::meters)
            found += b.sumOf(file::meters)
            right += a.intersect(b).sumOf(file::meters)
        }
    }

    val foundPercent get() = 100 * right / truth
    val wrongPercent get() = 100 * (found - right) / found
}

/** The interval in seconds between two positions at the most saving level. */
private fun saving(movement: Movement) = when (movement) { Movement.CAR -> 10; Movement.BIKE -> 6; else -> 5 }

/** Long enough for everybody; the matcher only sorts out what is too fast. */
private const val WAY_MILLIS = 300_000L

/** What it brings and costs to put the place where the phone rested in front of a recording that began later. */
private fun beginnings(files: List<RoadFile>, movement: Movement, journeys: Int, seed: Long): String {
    val network = RoadNetwork(files, movement)
    val matcher = Matcher(network)
    val simulator = Simulator(network, seed)
    val random = Random(seed)
    val meters = when (movement) { Movement.CAR -> 12000.0; Movement.BIKE -> 6000.0; else -> 3000.0 }
    val runs = (1..journeys).mapNotNull { simulator.journey(meters, Reception.NORMAL) }
    return listOf(100, 150, 200, 250, 300, 400, 500, 600, 750, 1000).joinToString("\n") { missing ->
        val without = Score(files)
        val filled = Score(files)
        for (run in runs) {
            val home = run.everySecond.first()
            val from = run.everySecond.indexOfFirst { Geo.distance(home, it) >= missing }
            if (from < 0) continue
            val seen = run.everySecond.drop(from)
            val points = seen.filter { (it.millis!! - seen.first().millis!!) / 1000 % saving(movement) == 0L }
            if (points.size < 2) continue
            // The phone rested in a house beside the road.
            val place = home.copy(
                lat = home.lat + random.nextGaussian() * 15 / 111_195, lon = home.lon + random.nextGaussian() * 15 / 74_000,
                accuracy = 15f,
            )
            val truth = matcher.collected(run.stretches)
            without.add(truth, matcher.collect(points))
            filled.add(truth, matcher.collect(listOf(place.copy(millis = points.first().millis!! - WAY_MILLIS)) + points))
        }
        val added = filled.found - without.found
        "%-5s first %4d m missing: found %5.1f -> %5.1f %%, wrong %4.1f -> %4.1f %%, of the added %4.1f %% right".format(
            movement.id, missing, without.foundPercent, filled.foundPercent, without.wrongPercent, filled.wrongPercent,
            100 * (filled.right - without.right) / added)
    }
}

/**
 * Arguments: directory with road files, districts (09162+09184), journeys, movements (walk+bike, or all), seed. Prints one line per
 * movement, reception and interval. "beginning" as the sixth one: journeys whose first metres are missing.
 */
fun main(args: Array<String>) {
    val files = args[1].split("+").map { id -> File(args[0], "$id.roads.gz").inputStream().use { RoadFile.read(it) } }
    val journeys = args[2].toInt()
    val movements = args.getOrNull(3)?.takeIf { it != "all" }?.split("+")?.mapNotNull { Movement.of(it) } ?: Movement.entries
    val seed = args.getOrNull(4)?.toLong() ?: 42L
    if (args.getOrNull(5) == "beginning") {
        println(movements.parallelStream().map { beginnings(files, it, journeys, seed) }.toList().joinToString("\n"))
        return
    }
    val intervals = mapOf(Movement.CAR to listOf(2, 5, 10), Movement.BIKE to listOf(1, 3, 6), Movement.WALK to listOf(1, 3, 5),
        Movement.TRAIN to listOf(2, 5, 10))
    val lines = movements.parallelStream().map { movement ->
        val network = RoadNetwork(files, movement)
        val matcher = Matcher(network)
        val meters = when (movement) { Movement.CAR -> 12000.0; Movement.BIKE -> 6000.0; Movement.WALK -> 3000.0; Movement.TRAIN -> 25000.0 }
        Reception.entries.joinToString("\n") { reception ->
            val simulator = Simulator(network, seed)
            val runs = (1..journeys).mapNotNull { simulator.journey(meters, reception) }
            intervals.getValue(movement).joinToString("\n") { interval ->
                val score = Score(files)
                var points = 0
                val started = System.nanoTime()
                for (run in runs) {
                    val segment = run.everySecond.filter { it.millis!! / 1000 % interval == 0L }
                    points += segment.size
                    score.add(matcher.collected(run.stretches), matcher.collect(segment))
                }
                val micros = (System.nanoTime() - started) / 1000 / points.coerceAtLeast(1)
                "%-5s %-7s %2d s: found %5.1f %%, wrong %4.1f %%  (%d journeys, %.0f km, %d us per point)".format(
                    movement.id, reception.name.lowercase(), interval, score.foundPercent, score.wrongPercent, runs.size, score.truth / 1000, micros)
            }
        }
    }.toList()
    println(lines.joinToString("\n"))
}
