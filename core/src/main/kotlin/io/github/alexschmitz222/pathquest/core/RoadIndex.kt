// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import java.net.URI
import java.net.URISyntaxException

/** [total]: everything there is in it. */
data class Municipality(val name: String, val total: AreaSum)

/** The road file of one district as the index describes it. */
data class RoadRegion(
    val id: String, val name: String, val bytes: Long, val sha256: String, val municipalities: Map<String, Municipality>,
)

/** What there is to load. [files]: folder of the road files if they are not beside the index. */
class RoadIndex(val regions: Map<String, RoadRegion>, val files: String?) {
    /** Of all regions. */
    val municipalities: Map<String, Municipality> =
        LinkedHashMap<String, Municipality>().also { all -> regions.values.forEach { all.putAll(it.municipalities) } }

    companion object {
        /** Every country has an index; the number is the format version. `docs/data-format.md` describes it. */
        const val NAME = "index-DE-1.json"
        private const val VERSION = 1.0
        private const val MAX_BYTES = 50_000_000.0
        private val HASH = Regex("[0-9a-f]{64}")

        /** Throws [JsonException]; its message never repeats a value. Unknown fields are ignored. */
        fun parse(text: String): RoadIndex {
            val root = UserDataJson.obj(Json.parse(text))
            ensure(root["version"] == VERSION)
            val files = root["files"]?.let(UserDataJson::string)
            ensure(files == null || isFolder(files))
            return RoadIndex(UserDataJson.list(root["districts"]).map(::region).associateBy { it.id }, files)
        }

        private fun region(value: Any?): RoadRegion {
            val map = UserDataJson.obj(value)
            // The key becomes a file name, so nothing that could leave the folder is allowed.
            val id = UserDataJson.string(map["id"]).also { ensure(UserDataJson.REGION_ID.matches(it)) }
            val hash = UserDataJson.string(map["sha256"]).also { ensure(HASH.matches(it)) }
            val bytes = amount(map["bytes"]).also { ensure(it >= 1 && it <= MAX_BYTES) }
            val municipalities = UserDataJson.obj(map["municipalities"]).mapValues { municipality(it.value) }
            return RoadRegion(id, UserDataJson.string(map["name"]), bytes.toLong(), hash, municipalities)
        }

        /** Name, metres of streets, tracks, paths and railways, number of named streets. */
        private fun municipality(value: Any?): Municipality {
            val values = UserDataJson.list(value)
            ensure(values.size == 6)
            val sum = AreaSum(
                amount(values[1]), amount(values[2]), amount(values[3]), amount(values[4]), amount(values[5]).toInt(),
            )
            return Municipality(UserDataJson.string(values[0]), sum)
        }

        private fun amount(value: Any?): Double {
            val number = value as? Double
            ensure(number != null && number.isFinite() && number >= 0)
            return number!!
        }

        // With a host, so that the app can always say where the files come from.
        private fun isFolder(url: String) = url.startsWith("https://") && url.endsWith("/") && try {
            URI(url).host != null
        } catch (e: URISyntaxException) {
            false
        }

        private fun ensure(condition: Boolean) {
            if (!condition) throw JsonException("unexpected value in the index")
        }
    }
}
