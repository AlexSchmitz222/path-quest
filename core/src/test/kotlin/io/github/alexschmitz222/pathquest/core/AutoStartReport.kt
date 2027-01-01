// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import java.util.Random
import kotlin.math.abs
import kotlin.math.ln

/** How much somebody moves before leaving; [still] and [moving] are seconds. */
enum class Day(private val still: (Random) -> Int, private val moving: IntRange) {
    QUIET({ it.pause(900) + 10 }, 4..35),
    BUSY({ it.pause(150) + 10 }, 4..35),
    CHORES({ it.pause(900) + 60 }, 180..720),

    /** Shopping, or work in a hall. */
    ALWAYS({ it.from(5..40) }, 10..90),
    ASLEEP({ Int.MAX_VALUE / 2 }, 1..1),
    ;

    /** For every second whether the phone moves. */
    fun moves(random: Random, seconds: Int): BooleanArray {
        val moves = BooleanArray(seconds)
        var at = still(random)
        while (at < seconds) {
            val until = minOf(at + random.from(moving), seconds)
            moves.fill(true, at, until)
            at = until + still(random)
        }
        return moves
    }
}

/** By car from the door or from a place in the street, or on foot. */
enum class Leaving(val walk: ClosedFloatingPointRange<Double>) { DOOR(5.0..20.0), STREET(15.0..120.0), FOOT(0.0..0.0) }

/** REPEATS: tells again while a movement lasts. SILENT: not a word once somebody leaves. */
enum class MotionSensor { REPEATS, ONCE, SILENT }

/** What a case came to. [seconds] until the starts and [meters] missing at their beginning, sorted; one that was missed counts as [MISSED]. */
class Starts(
    val seconds: List<Int>, val meters: List<Int>, val falseStarts: Double, val receiverMinutes: Double, val searches: Double,
) {
    val missed: Double get() = seconds.count { it == MISSED }.toDouble() / seconds.size.coerceAtLeast(1)

    /** For [share] of the recordings it was at most that. */
    fun List<Int>.within(share: Double): Int = this[minOf(size - 1, (share * size).toInt())]

    companion object {
        const val MISSED = 9999
    }
}

/**
 * What a case may come to: seconds until 9 of 10 recordings have begun, minutes per hour the receiver runs before (as long as with the
 * rule up to 0.1.3 at the most saving level, if that is possible), and the share that is missed.
 */
class Limit(val seconds: Int, val receiverMinutes: Double, val missed: Double = 0.005)

/**
 * Many simulated departures: a stay at one place with small movements, then off by car or on foot. Every number here is assumed, not
 * measured; docs/steps/16a-start-rule.md lists them. It shows which rule is better, not how good it is on a real phone.
 *
 * [hours]: the length of the stay, 0 for 30 to 60 minutes. [indoors]: there is reception inside; null leaves it to chance.
 * [ownWifi]: the car has a network of its own. [audio]: the phone connects with the car before it drives off. [slow]: the first position
 * takes long. [rough]: positions and speeds inside are much worse than they claim. [measuresSpeed]: the receiver tells it. [drops]:
 * seconds from the end of one connection to the next loss.
 */
class Departures(
    val name: String,
    val limit: Limit,
    private val leaving: Leaving = Leaving.STREET,
    private val day: Day = Day.BUSY,
    private val hours: Int = 0,
    private val indoors: Boolean? = null,
    private val wifi: Boolean = false,
    private val ownWifi: Boolean = false,
    private val audio: Boolean = false,
    private val sensor: MotionSensor = MotionSensor.REPEATS,
    private val slow: Boolean = false,
    private val rough: Boolean = false,
    private val measuresSpeed: Boolean = true,
    private val drops: IntRange? = null,
    private val placeKnown: Boolean = true,
) {
    fun measure(runs: Int, seed: Long): Starts {
        val all = (0 until runs).map { Run(Random(seed * 1_000_003 + it)).apply { go() } }
        val started = all.filter { !it.tooEarly }
        return Starts(
            started.map { it.seconds }.sorted(), started.map { it.meters }.sorted(), all.count { it.tooEarly }.toDouble() / runs,
            all.map { it.receiverMinutes }.average(), all.map { it.searches }.average(),
        )
    }

    /** One departure. Times are seconds, places metres east and north of 48° N, 11° E. */
    private inner class Run(private val random: Random) {
        private var receiverMillis = 0L
        private var told = 0
        private val rule = AutoStart(searched = { receiverMillis += it; told++ })
        private val stay = if (hours > 0) hours * 3600 else random.from(1800..3600)
        private val moves = day.moves(random, stay)
        private val reception = !slow && (indoors ?: (random.nextDouble() < if (day == Day.ALWAYS) 0.2 else 0.6))

        // On the way out: 20 seconds inside, the walk to the car, sitting in it, driving off.
        private val walk = random.from(leaving.walk)
        private val walking = (walk / 1.3).toInt() + random.from(20..50)
        private val sitting = random.from(15..45)
        private val leaves = stay + if (leaving == Leaving.FOOT) INSIDE else walking + sitting
        private val pace = random.from(1.1..1.6)
        private var speed = 0.0
        private var stops = 0
        private var x = 0.0

        /** Metres to where the network of the flat ends, and when that is noticed. */
        private val wifiReaches = random.from(40.0..80.0)
        private val wifiTakes = random.from(12..25)
        private var wifiEnds: Int? = null
        private val carConnects = if (ownWifi) leaves + random.from(-12..30) else null
        private val connected = HashMap<Int, Boolean>()

        private var alarm = Int.MAX_VALUE
        private var ordered = Long.MAX_VALUE
        private var heardAt: Int? = null
        private var lastHeard = -HOT_SECONDS
        private var driftX = random.nextGaussian() * 12
        private var driftY = random.nextGaussian() * 12
        private var jump = 0.0

        var tooEarly = false
            private set
        var seconds = Starts.MISSED
            private set
        var meters = Starts.MISSED
            private set
        var receiverMinutes = 0.0
            private set
        var searches = 0.0
            private set

        fun go() {
            rule.wifi(wifi, 0)
            if (placeKnown) rule.rested(point(random.nextGaussian() * 8, random.nextGaussian() * 8, 0, 15f))
            drops?.let(::planDrops)
            var movedFor = 0
            var tells = random.from(4..10)
            var toldOnce = false
            for (now in 0 until leaves + PATIENCE) {
                if (now == stay) sum(stay)
                val moving = move(now)
                x += speed
                network(now)
                if (audio && now == stay + walking + sitting / 2) rule.sign(LeavingSign.AUDIO, now * 1000L)
                movedFor = if (moving) movedFor + 1 else 0
                if (!moving) toldOnce = false
                if (movedFor >= tells) {
                    movedFor = 0
                    tells = if (now < leaves || leaving == Leaving.FOOT) random.from(5..20) else random.from(8..40)
                    val silent = sensor == MotionSensor.SILENT && now >= stay || sensor == MotionSensor.ONCE && toldOnce
                    if (!silent) rule.moved(now * 1000L)
                    toldOnce = true
                }
                order(now)
                if (now >= alarm) {
                    rule.check(now * 1000L)
                    order(now)
                }
                val found = listen(now)
                if (found != null) {
                    if (now < stay) {
                        tooEarly = true
                        sum(now.coerceAtLeast(1))
                    } else {
                        seconds = now - leaves
                        // The first position is a few metres wrong.
                        meters = Geo.distance(point(0.0, 0.0, 0, 0f), found.first()).toInt()
                    }
                    return
                }
            }
        }

        private fun sum(until: Int) {
            receiverMinutes = receiverMillis / 60_000.0 / (until / 3600.0)
            searches = told / (until / 3600.0)
        }

        /** Whether the phone moves; sets [speed]. */
        private fun move(now: Int): Boolean {
            speed = when {
                now < stay || now < stay + INSIDE -> 0.0
                leaving == Leaving.FOOT -> pace
                now < stay + walking -> walk / (walking - INSIDE)
                now < leaves -> 0.0
                stops > 0 -> {
                    stops--
                    maxOf(0.0, speed - 3)
                }
                else -> {
                    if (random.nextDouble() < 0.012) stops = random.from(8..40)
                    minOf(speed + 1.5, if (now < leaves + 60) 9.0 else 13.0)
                }
            }
            return if (now < stay) moves[now] else now < stay + INSIDE || speed > 0.5 || (now < stay + walking && speed > 0)
        }

        private fun planDrops(between: IntRange) {
            var at = 60
            while (at < stay - 60) {
                connected[at] = false
                at += random.from(20..90)
                connected[at] = true
                at += random.from(between)
            }
        }

        private fun network(now: Int) {
            if (now == carConnects) {
                rule.wifi(true, now * 1000L)
                // The phone changed over: nothing is lost any more.
                if (wifiEnds.let { it == null || it > now }) wifiEnds = -1
            }
            if (wifi && wifiEnds == null && x > wifiReaches) wifiEnds = now + wifiTakes
            val change = connected[now] ?: if (wifiEnds == now) false else return
            rule.wifi(change, now * 1000L)
            if (!change) rule.sign(LeavingSign.WIFI_LOST, now * 1000L)
        }

        /** A search ends on time, because the phone is kept awake for it; any other alarm comes up to 75 % late. */
        private fun order(now: Int) {
            val next = rule.nextCheck()
            if (next == ordered && now < alarm) return
            ordered = next
            alarm = when {
                next == Long.MAX_VALUE -> Int.MAX_VALUE
                rule.phase == StandbyPhase.PROBING -> ((next + 999) / 1000).toInt()
                else -> (next / 1000).toInt() + (random.nextDouble() * 0.75 * maxOf(0L, next / 1000 - now)).toInt()
            }
        }

        /** The receiver, while there is a search; what a recording begins with, once it does. */
        private fun listen(now: Int): List<TrackPoint>? {
            if (rule.phase != StandbyPhase.PROBING) {
                heardAt = null
                return null
            }
            val inside = now < stay + INSIDE
            val hot = now - lastHeard < HOT_SECONDS
            val outside = if (hot) 2..6 else if (slow) 25..55 else 5..20
            if (heardAt == null) {
                heardAt = now + when {
                    !inside -> random.from(outside)
                    !reception -> NEVER
                    else -> random.from(if (hot) 3..14 else 8..28)
                }
                jump = if (random.nextDouble() < 0.03) random.from(120.0..300.0) * (if (random.nextBoolean()) 1 else -1) else 0.0
            }
            if (!inside && heardAt!! >= NEVER) heardAt = now + random.from(outside)
            val since = now - heardAt!!
            if (since < 0 || since % INTERVAL != 0) return null
            lastHeard = now
            val sway = 0.24 * if (!inside) 4 else if (rough) 36 else 12
            driftX = 0.97 * driftX + random.nextGaussian() * sway
            driftY = 0.97 * driftY + random.nextGaussian() * sway
            val wrong = if (inside && since < 12) jump * (1 - since / 24.0) else 0.0
            val accuracy = random.from(if (inside) 15.0..40.0 else 4.0..12.0).toFloat()
            val measured = abs(speed + random.nextGaussian() * if (!inside) 0.2 else if (rough) 1.0 else 0.4).toFloat()
            return rule.add(point(x + driftX + wrong, driftY, now, accuracy), measured.takeIf { measuresSpeed })
        }
    }

    private fun point(x: Double, y: Double, second: Int, accuracy: Float) =
        TrackPoint(48 + y / 111_195, 11 + x / (111_195 * 0.6691306), second * 1000L, accuracy)

    companion object {
        /** Seconds until somebody who leaves is outside. */
        private const val INSIDE = 20

        /** Seconds after which a start is given up. */
        private const val PATIENCE = 600

        /** Seconds the receiver finds its place again quickly. */
        private const val HOT_SECONDS = 900
        private const val NEVER = Int.MAX_VALUE / 2

        /** Seconds between two positions of a search. */
        private const val INTERVAL = 1

        val ALL = listOf(
            Departures("car at the door, Wi-Fi", Limit(60, 13.0), Leaving.DOOR, wifi = true),
            Departures("  and it connects by Bluetooth", Limit(10, 13.0), Leaving.DOOR, wifi = true, audio = true),
            Departures("  and it has Wi-Fi of its own", Limit(60, 13.1), Leaving.DOOR, wifi = true, ownWifi = true),
            Departures("car in the street, Wi-Fi", Limit(60, 13.0), wifi = true),
            Departures("car in the street, no Wi-Fi", Limit(45, 13.0)),
            Departures("  and it connects by Bluetooth", Limit(10, 13.0), audio = true),
            Departures("  and it has Wi-Fi of its own", Limit(45, 13.1), ownWifi = true),
            Departures("  and nobody knows the place", Limit(60, 13.1), placeKnown = false),
            Departures("shopping, then the car", Limit(60, 30.2), day = Day.ALWAYS),
            Departures("  and it connects by Bluetooth", Limit(10, 30.2), day = Day.ALWAYS, audio = true),
            Departures("on foot, Wi-Fi", Limit(130, 13.0), Leaving.FOOT, wifi = true),
            Departures("on foot, no Wi-Fi", Limit(130, 13.0), Leaving.FOOT),
            Departures("silent sensor, car, Wi-Fi", Limit(65, 13.0), Leaving.DOOR, wifi = true, sensor = MotionSensor.SILENT),
            Departures("sensor tells once, car", Limit(65, 16.8), sensor = MotionSensor.ONCE),
            Departures("sensor tells once, on foot", Limit(170, 16.8, 0.1), Leaving.FOOT, sensor = MotionSensor.ONCE),
            Departures("slow receiver, car, Wi-Fi", Limit(95, 10.4), Leaving.DOOR, wifi = true, slow = true),
            Departures("slow receiver, car", Limit(90, 10.4), slow = true),
            Departures("slow receiver, shopping", Limit(170, 28.2), day = Day.ALWAYS, slow = true),
            Departures("rough reception, car, Wi-Fi", Limit(60, 15.2), indoors = true, wifi = true, rough = true),
            Departures("rough reception, car", Limit(60, 15.2), indoors = true, rough = true),
            Departures("no speed, car", Limit(65, 13.0), measuresSpeed = false),
            Departures("no speed, on foot", Limit(130, 13.0), Leaving.FOOT, measuresSpeed = false),
            // More than before: nothing but the sensor could wake it then.
            Departures("Wi-Fi connects again and again", Limit(60, 15.0), Leaving.DOOR, wifi = true, drops = 60..360),
            Departures(
                "8 h asleep, Wi-Fi drops", Limit(60, 1.0), Leaving.DOOR, Day.ASLEEP, 8, indoors = false, wifi = true, drops = 300..900,
            ),
        ) + listOf(
            Day.QUIET to listOf(3.8, 4.5, 3.0),
            // The last one is more than before: without Wi-Fi and reception nothing says that somebody is still at home.
            Day.BUSY to listOf(7.0, 7.9, 8.2),
            Day.CHORES to listOf(14.7, 17.1, 11.4),
            Day.ALWAYS to listOf(27.9, 36.6, 25.8),
        ).flatMap { (day, minutes) ->
            val name = "8 h ${day.name.lowercase()}"
            listOf(
                Departures("$name, Wi-Fi", Limit(60, minutes[0]), day = day, hours = 8, wifi = true),
                Departures("$name, reception", Limit(60, minutes[1]), day = day, hours = 8, indoors = true),
                Departures("$name, no reception", Limit(60, minutes[2]), day = day, hours = 8, indoors = false),
            )
        }

        /** [runs] departures of every case; an eighth of them if the stay is long. */
        fun measureAll(runs: Int, seed: Long): List<Pair<Departures, Starts>> =
            ALL.parallelStream().map { it to it.measure(if (it.hours > 0) maxOf(1, runs / 8) else runs, seed) }.toList()
    }
}

private fun Random.from(range: IntRange): Int = range.first + nextInt(range.last - range.first + 1)
private fun Random.from(range: ClosedFloatingPointRange<Double>): Double =
    range.start + nextDouble() * (range.endInclusive - range.start)

/** Seconds until something that happens every [mean] seconds by chance. */
private fun Random.pause(mean: Int): Int = (-ln(1 - nextDouble()) * mean).toInt()

/** Arguments, both may be missing: departures per case (long stays: an eighth of them), seed. Prints one line per case. */
fun main(args: Array<String>) {
    val runs = args.getOrNull(0)?.toInt() ?: 400
    val seed = args.getOrNull(1)?.toLong() ?: 42L
    println("%-34s %7s %6s %7s %6s  %6s %6s %6s %6s  %8s %7s %8s".format(
        "", "half", "90 %", "limit", "98 %", "half", "90 %", "false", "missed", "receiver", "limit", "searches"))
    for ((case, starts) in Departures.measureAll(runs, seed)) with(starts) {
        println("%-34s %5d s %4d s %5d s %4d s  %4d m %4d m %4.1f %% %4.1f %%  %4.1f min/h %7.1f %6.1f/h".format(
            case.name, seconds.within(0.5), seconds.within(0.9), case.limit.seconds, seconds.within(0.98), meters.within(0.5),
            meters.within(0.9), 100 * falseStarts, 100 * missed, receiverMinutes, case.limit.receiverMinutes, searches))
    }
}
