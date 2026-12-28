// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

/** What a sticker is given for. [id] is part of the stored sticker ids; [steps] are in the unit of [Stickers.value]. */
enum class StickerFamily(val id: String, val steps: List<Int>) {
    RECORDINGS("recordings", listOf(1, 10, 50, 100, 500)),
    DISTANCE("distance", listOf(10, 100, 500, 1000, 5000, 10000)),
    LONGEST("longest", listOf(10, 50, 100, 300, 500)),
    NETWORK("network", listOf(10, 100, 500, 1000, 5000)),
    STREETS("streets", listOf(1, 10, 50, 100, 500, 1000)),
    MUNICIPALITY("municipality", listOf(25, 50, 95)),
    VISITED("visited", listOf(1, 10, 50, 100, 500)),
    STREAK("streak", listOf(3, 7, 30)),
    DAYS("days", listOf(10, 50, 100)),
    NIGHT("night", listOf(1)),
    BORDER("border", listOf(1)),
}

/** [id] is stored, for example "recordings-10"; never change it. */
data class Sticker(val family: StickerFamily, val step: Int) {
    val id: String get() = "${family.id}-$step"
}

object Stickers {
    val all: List<Sticker> = StickerFamily.entries.flatMap { family -> family.steps.map { Sticker(family, it) } }

    fun of(id: String): Sticker? = all.firstOrNull { it.id == id }

    /** [municipalities] holds one entry per municipality, not larger areas. Distances are in km. */
    fun value(family: StickerFamily, totals: Totals, municipalities: List<AreaProgress>): Double = when (family) {
        StickerFamily.RECORDINGS -> totals.recordings.toDouble()
        StickerFamily.DISTANCE -> totals.meters / 1000
        StickerFamily.LONGEST -> totals.longestMeters / 1000
        StickerFamily.NETWORK -> municipalities.sumOf { it.done.meters } / 1000
        StickerFamily.STREETS -> municipalities.sumOf { it.done.streets }.toDouble()
        StickerFamily.MUNICIPALITY -> municipalities.maxOfOrNull { (it.share(RoadKind.STREET) ?: 0.0) * 100 } ?: 0.0
        StickerFamily.VISITED -> municipalities.count { it.done.meters >= Progress.VISITED_METERS - EPSILON }.toDouble()
        StickerFamily.STREAK -> totals.bestStreak.toDouble()
        StickerFamily.DAYS -> totals.activeDays.toDouble()
        StickerFamily.NIGHT -> if (totals.night) 1.0 else 0.0
        StickerFamily.BORDER -> if (totals.border) 1.0 else 0.0
    }

    /** Ids of everything reached now, together with [earned]: a sticker is never taken away. */
    fun earned(totals: Totals, municipalities: List<AreaProgress>, earned: Set<String>): Set<String> {
        val values = StickerFamily.entries.associateWith { value(it, totals, municipalities) }
        return earned + all.filter { values.getValue(it.family) >= it.step - EPSILON }.map { it.id }
    }

    /** The highest earned sticker of each family, in the order of the families. */
    fun highest(earned: Set<String>): List<Sticker> = StickerFamily.entries
        .mapNotNull { family -> family.steps.map { Sticker(family, it) }.lastOrNull { it.id in earned } }

    /** The open sticker that is closest to being reached, and how far it is (0 to 1). Null if nothing was started. */
    fun next(
        totals: Totals, municipalities: List<AreaProgress>, earned: Set<String>, without: Set<StickerFamily> = emptySet(),
    ): Pair<Sticker, Double>? = StickerFamily.entries
        // Night and border are either there or not: there is no way towards them to show.
        .filter { it != StickerFamily.NIGHT && it != StickerFamily.BORDER && it !in without }
        .mapNotNull { family ->
            val sticker = family.steps.map { Sticker(family, it) }.firstOrNull { it.id !in earned } ?: return@mapNotNull null
            val value = value(family, totals, municipalities)
            if (value > 0) sticker to (value / sticker.step).coerceAtMost(1.0) else null
        }
        // The first of equals, which is the earlier one in [all].
        .maxByOrNull { it.second }
}
