// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.math.floor
import kotlin.math.min

/** Keeps a value that is exactly on a limit, such as 90 %, from failing by rounding. */
internal const val EPSILON = 1e-9

/** Lengths in metres and named streets of one area; used for "collected" and for "everything there is". */
data class AreaSum(
    val streetMeters: Double = 0.0, val trackMeters: Double = 0.0, val pathMeters: Double = 0.0, val railMeters: Double = 0.0,
    val streets: Int = 0,
) {
    operator fun plus(other: AreaSum) = AreaSum(
        streetMeters + other.streetMeters, trackMeters + other.trackMeters, pathMeters + other.pathMeters,
        railMeters + other.railMeters, streets + other.streets,
    )

    fun meters(kind: RoadKind): Double = when (kind) {
        RoadKind.STREET -> streetMeters
        RoadKind.TRACK -> trackMeters
        RoadKind.PATH -> pathMeters
        RoadKind.RAIL -> railMeters
    }

    /** All kinds together. */
    val meters: Double get() = streetMeters + trackMeters + pathMeters + railMeters

    /** Without the kinds the user does not collect; [streets] becomes 0 without streets. */
    fun only(kinds: Set<RoadKind>): AreaSum {
        fun kept(kind: RoadKind) = if (kind in kinds) meters(kind) else 0.0
        return AreaSum(
            kept(RoadKind.STREET), kept(RoadKind.TRACK), kept(RoadKind.PATH), kept(RoadKind.RAIL),
            if (RoadKind.STREET in kinds) streets else 0,
        )
    }
}

/** [total] is null while the index of the road data was never loaded. */
data class AreaProgress(
    val area: String, val done: AreaSum, val total: AreaSum?,
    /** Kinds of which nothing is missing in any municipality of the area. */
    val full: Set<RoadKind> = emptySet(),
) {
    /** 0.0..1.0, or null without a total or if the area has nothing of this kind. */
    fun share(kind: RoadKind): Double? {
        val all = total?.meters(kind) ?: return null
        // Capped because an outdated index can be smaller than what was collected.
        return if (all > 0) min(1.0, done.meters(kind) / all) else null
    }

    /** Rounded down for display; 100 only if the kind is in [full]. Null like [share]. */
    fun percent(kind: RoadKind): Int? {
        val share = share(kind) ?: return null
        return if (kind in full) 100 else min(99, floor(share * 100 + EPSILON).toInt())
    }
}

/** How the map draws a district when it is zoomed out: outline only, hatched, filled. */
enum class AreaState { EMPTY, STARTED, COMPLETE }

object Progress {
    const val STREET_DONE = 0.90
    /** Municipalities, districts and states count as complete from this share. */
    const val AREA_DONE = 0.95
    const val GAP_FROM = 0.70
    const val VISITED_METERS = 500.0

    // The index rounds its lengths, so "nothing missing" needs this much slack per municipality.
    private const val FULL_SLACK_METERS = 2.0
    private const val FULL_SLACK_SHARE = 0.000_001

    /** Collected sums per municipality of one region; municipalities without collected pieces are left out. */
    fun done(pieces: List<RoadPiece>, collected: Set<Int>): Map<String, AreaSum> {
        val finished = streets(pieces)
            .filter { share(it, collected) >= STREET_DONE - EPSILON }
            .groupingBy { it.first().municipality }.eachCount()
        return pieces.filter { it.id in collected }.groupBy { it.municipality }.mapValues { (municipality, own) ->
            fun meters(kind: RoadKind) = own.filter { it.kind == kind }.sumOf { it.meters }
            AreaSum(
                meters(RoadKind.STREET), meters(RoadKind.TRACK), meters(RoadKind.PATH), meters(RoadKind.RAIL),
                finished[municipality] ?: 0,
            )
        }
    }

    /** Everything there is, per municipality (the build script writes the same numbers into the index). */
    fun total(pieces: List<RoadPiece>): Map<String, AreaSum> = done(pieces, pieces.mapTo(HashSet()) { it.id })

    /** Rolls municipalities up to larger areas; [areaOf] names the area of a municipality, in Germany its first 5 or 2 digits. */
    fun areas(done: Map<String, AreaSum>, total: Map<String, AreaSum>?, areaOf: (String) -> String): List<AreaProgress> =
        (done.keys + total?.keys.orEmpty()).groupBy(areaOf).toSortedMap().map { (area, municipalities) ->
            fun sum(sums: Map<String, AreaSum>) =
                municipalities.fold(AreaSum()) { sum, municipality -> sum + (sums[municipality] ?: AreaSum()) }
            val all = total?.let(::sum)
            val collected = sum(done)
            val full = if (total == null || all == null) {
                emptySet()
            } else {
                RoadKind.entries.filterTo(mutableSetOf()) { kind ->
                    // Without the first condition, less of a kind than the slack would be complete without a visit.
                    collected.meters(kind) > 0 && all.meters(kind) > 0 && municipalities.all { isFull(kind, done[it], total[it]) }
                }
            }
            AreaProgress(area, collected, all, full)
        }

    /** Missing pieces of named streets that are at least 70 % collected but not done yet. */
    fun gaps(pieces: List<RoadPiece>, collected: Set<Int>): Set<Int> = streets(pieces)
        .filter { share(it, collected).let { share -> share >= GAP_FROM - EPSILON && share < STREET_DONE - EPSILON } }
        .flatten()
        .filter { it.id !in collected }
        .mapTo(mutableSetOf()) { it.id }

    /** State of an area, looking only at the [kinds] the user collects. [hardcore]: complete only when nothing is missing. */
    fun state(area: AreaProgress, kinds: Set<RoadKind>, hardcore: Boolean): AreaState {
        if (area.done.only(kinds).meters <= 0) return AreaState.EMPTY
        // Kinds the area does not have cannot keep it from being complete; share is null for them.
        val shares = kinds.mapNotNull { kind -> area.share(kind)?.let { kind to it } }
        val complete = shares.isNotEmpty() && shares.all { (kind, share) ->
            if (hardcore) kind in area.full else share >= AREA_DONE - EPSILON
        }
        return if (complete) AreaState.COMPLETE else AreaState.STARTED
    }

    /** The kinds that [state] should look at for a [municipality]: only its streets, if the user collects them and it has any. */
    fun judged(municipality: AreaProgress, kinds: Set<RoadKind>): Set<RoadKind> =
        if (RoadKind.STREET in kinds && municipality.share(RoadKind.STREET) != null) setOf(RoadKind.STREET) else kinds

    /** The pieces of each named street, a street being one name in one municipality. */
    private fun streets(pieces: List<RoadPiece>): Collection<List<RoadPiece>> = pieces
        .filter { it.kind == RoadKind.STREET && !it.street.isNullOrEmpty() }
        .groupBy { it.municipality to it.street }
        .values

    private fun share(street: List<RoadPiece>, collected: Set<Int>): Double =
        street.filter { it.id in collected }.sumOf { it.meters } / street.sumOf { it.meters }

    private fun isFull(kind: RoadKind, done: AreaSum?, total: AreaSum?): Boolean {
        val all = total?.meters(kind) ?: 0.0
        val missing = all - (done?.meters(kind) ?: 0.0)
        return missing <= FULL_SLACK_METERS + FULL_SLACK_SHARE * all
    }
}
