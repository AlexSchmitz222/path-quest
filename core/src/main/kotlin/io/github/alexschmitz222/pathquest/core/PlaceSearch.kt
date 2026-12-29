// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import java.text.Normalizer

/** A municipality in [district], or that district itself if [municipality] is null. Both are ids. */
data class Place(val name: String, val district: String, val municipality: String?)

/** Finds districts and, with an index, municipalities by their names. The words that are searched for are kept nowhere. */
class PlaceSearch(districts: Districts, index: RoadIndex?) {
    /** [meters]: how much there is to collect; larger places are more likely meant. */
    private class Entry(val place: Place, val plain: String, val meters: Double)

    private val entries: List<Entry> = buildList {
        for (district in districts.all) {
            val municipalities = index?.regions?.get(district.id)?.municipalities.orEmpty()
            add(Entry(Place(district.name, district.id, null), plain(district.name), municipalities.values.sumOf { it.total.meters }))
            // A city that is a district of its own would stand there twice.
            if (municipalities.size == 1 && municipalities.values.single().name == district.name) continue
            for ((id, it) in municipalities) add(Entry(Place(it.name, district.id, id), plain(it.name), it.total.meters))
        }
    }

    /** At most [limit]: first the whole name, then its beginning, the beginning of a word in it, and the rest. */
    fun find(query: String, limit: Int): List<Place> {
        val wanted = plain(query)
        if (wanted.isEmpty()) return emptyList()
        return entries.mapNotNull { entry -> rank(entry.plain, wanted)?.let { it to entry } }
            .sortedWith(compareBy({ it.first }, { -it.second.meters }, { it.second.plain }, { it.second.place.municipality ?: it.second.place.district }))
            .take(limit).map { it.second.place }
    }

    /** The smaller, the better; null if it does not fit. */
    private fun rank(name: String, wanted: String): Int? = when {
        name == wanted -> 0
        name.startsWith(wanted) -> 1
        " $wanted" in name -> 2
        wanted in name -> 3
        else -> null
    }

    companion object {
        private val UMLAUTS = mapOf("ä" to "ae", "ö" to "oe", "ü" to "ue", "ß" to "ss", "ł" to "l")
        private val MARKS = Regex("\\p{M}+")
        private val OTHER = Regex("[^\\p{L}\\p{N}]+")

        /** "St. Wendel", "St Wendel", and never a "St" that may become "Stuttgart". */
        private val SAINT = Regex("\\bst(\\.|(?= +\\S))")

        /** Only with their dots: "a" alone may be the beginning of a word. The longer ones first. */
        private val SHORT = listOf("a.d." to "an der", "i.d." to "in der", "v.d." to "vor der", "a." to "am", "i." to "im", "b." to "bei")
            .map { (short, long) -> Regex("(?<=[\\s(])" + short.split('.').dropLast(1).joinToString("") { "$it\\.\\s*" }) to "$long " }

        /** Small letters, no accents and no signs, so that different spellings of a name are the same. */
        internal fun plain(text: String): String {
            // Composed first: an "ü" may come as a "u" with a mark.
            var result = Normalizer.normalize(text, Normalizer.Form.NFC).lowercase()
            for ((from, to) in UMLAUTS) result = result.replace(from, to)
            result = Normalizer.normalize(result, Normalizer.Form.NFD).replace(MARKS, "")
            result = result.replace(SAINT, "sankt ")
            for ((short, long) in SHORT) result = result.replace(short, long)
            return result.replace(OTHER, " ").trim()
        }
    }
}
