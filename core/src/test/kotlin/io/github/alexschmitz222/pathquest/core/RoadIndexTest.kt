// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class RoadIndexTest {
    private val hash = "0123456789abcdef".repeat(4)

    private fun index(
        version: Int = 1, files: String? = null, sha256: String = hash, values: String = "\"Name\", 10, 20, 30, 40, 2",
        bytes: Int = 100, id: String = "09182",
    ): String {
        val folder = if (files == null) "" else "\"files\": \"$files\","
        return """{"version": $version, $folder "new": true, "districts": [{"id": "$id", "name": "Miesbach",
            "bytes": $bytes, "sha256": "$sha256", "more": 1, "municipalities": {"09182132": [$values]}}]}"""
    }

    @Test fun `reads with and without a folder of the files, ignoring unknown fields`() {
        val plain = RoadIndex.parse(index())
        assertNull(plain.files)
        val region = plain.regions.getValue("09182")
        assertEquals(RoadRegion("09182", "Miesbach", 100, hash, plain.municipalities), region)
        assertEquals(Municipality("Name", AreaSum(10.0, 20.0, 30.0, 40.0, 2)), plain.municipalities.getValue("09182132"))
        assertEquals("https://example.org/roads/", RoadIndex.parse(index(files = "https://example.org/roads/")).files)
    }

    @Test fun `knows the day of the data, but does not insist on it`() {
        fun date(value: String) = RoadIndex.parse(index().replaceFirst("\"new\"", "\"date\": $value, \"new\"")).date
        assertEquals(LocalDate.of(2026, 12, 27), date("\"2026-12-27\""))
        for (value in listOf("\"27.12.2026\"", "\"2026-13-01\"", "\"\"", "20261227", "null")) assertNull(date(value), value)
        assertNull(RoadIndex.parse(index()).date)
    }

    @Test fun `rejects what it cannot trust`() {
        val wrong = listOf(
            index(version = 2),
            index(files = "http://example.org/roads/"),
            index(files = "https://example.org/roads"),
            index(files = "https:///"),
            index(sha256 = hash.dropLast(1)),
            index(values = "\"Name\", 10, 20, 30, 2"),
            index(values = "\"Name\", 10, -20, 30, 40, 2"),
            index(bytes = 0),
            index(bytes = 50_000_001),
            index(id = "../09182"),
            "[]",
        )
        wrong.forEach { assertFailsWith<JsonException>(it) { RoadIndex.parse(it) } }
    }
}
