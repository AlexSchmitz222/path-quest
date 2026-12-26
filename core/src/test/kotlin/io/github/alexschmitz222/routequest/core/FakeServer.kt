// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import kotlin.math.roundToInt

/** A server of road files in memory, with an index that matches them unless a test changes it. */
class FakeServer(private val filesAt: String? = null) : RoadServer {
    val content = HashMap<String, ByteArray>()
    val calls = HashMap<String, Int>()

    /** Addresses whose connection breaks after the first bytes. */
    val broken = HashSet<String>()
    private val published = LinkedHashMap<String, ByteArray>()

    override fun open(url: String): InputStream {
        calls[url] = (calls[url] ?: 0) + 1
        val bytes = content[url] ?: throw FileNotFoundException()
        if (url !in broken) return bytes.inputStream()
        return object : InputStream() {
            var at = 0
            override fun read(): Int = if (at < 10) bytes[at++].toInt() and 255 else throw IOException("reset")
        }
    }

    fun url(district: String) = (filesAt ?: ADDRESS) + "$district.roads.gz"

    /** Puts these files beside those published before and writes the index anew. */
    fun publish(vararg files: ByteArray) =
        files.forEach { publishAs(RoadFile.read(it.inputStream()).district, it) }

    /** Also for a file the app cannot read or of another district; the index then fits its bytes all the same. */
    fun publishAs(district: String, bytes: ByteArray) {
        published[district] = bytes
        content[url(district)] = bytes
        content[INDEX] = index().toByteArray()
    }

    private fun index(): String {
        val districts = published.map { (district, bytes) ->
            val sums = try {
                Progress.total(RoadFile.read(bytes.inputStream()).countedPieces())
            } catch (e: RoadFileException) {
                emptyMap()
            }
            val municipalities = sums.mapValues { (key, sum) ->
                listOf(key) + RoadKind.entries.map { sum.meters(it).roundToInt() } + sum.streets
            }
            val hash = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
            mapOf("id" to district, "name" to district, "bytes" to bytes.size, "sha256" to hash, "municipalities" to municipalities)
        }
        val index = mutableMapOf<String, Any?>("version" to 1, "districts" to districts)
        if (filesAt != null) index["files"] = filesAt
        return Json.write(index)
    }

    companion object {
        const val ADDRESS = "https://roads.example/data/"
        const val INDEX = ADDRESS + RoadIndex.NAME
    }
}
