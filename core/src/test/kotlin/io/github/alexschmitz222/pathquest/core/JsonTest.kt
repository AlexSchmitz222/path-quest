// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class JsonTest {
    @Test fun `parses nested values`() {
        val v = Json.parse(""" {"a":[1,2.5,"x",true,null],"b":{"c":"d"}} """) as Map<*, *>
        assertEquals(listOf(1.0, 2.5, "x", true, null), v["a"])
        assertEquals(mapOf("c" to "d"), v["b"])
    }

    @Test fun `string escapes and umlauts`() =
        assertEquals("Ü\"\n€", Json.parse("\"Ü\\\"\\n\\u20ac\""))

    @Test fun `round trip`() {
        val v = mapOf("k" to listOf("ä\"\\\t", 3, null, mapOf("x" to false)), "e" to emptyList<Any>())
        val back = Json.parse(Json.write(v, 2))
        assertEquals(Json.parse(Json.write(v)), back)
    }

    @Test fun `rejects broken input`() {
        for (bad in listOf("", "{", "[1,]", "{\"a\" 1}", "\"abc", "tru", "1 2", "{\"a\":1,}"))
            assertFailsWith<JsonException>(bad) { Json.parse(bad) }
    }

    @Test fun `deep nesting is refused instead of ending in a stack overflow`() {
        assertEquals(1, (Json.parse("[".repeat(100) + "]".repeat(100)) as List<*>).size)
        for (bad in listOf("[".repeat(101) + "]".repeat(101), "[".repeat(1_000_000), "{\"a\":".repeat(1_000_000))) {
            assertFailsWith<JsonException> { Json.parse(bad) }
        }
        // Side by side is not nested.
        assertEquals(1000, (Json.parse("[" + "[],".repeat(999) + "{}]") as List<*>).size)
    }

    @Test fun `the elements of long lists are passed on and not kept`() {
        val seen = mutableListOf<Pair<String, Any?>>()
        val text = """{"x":[7],"a":[1,{"a":[2]}],"b":[],"c" : [ "z" ] ,"y":{"a":[3]}}"""
        val rest = Json.parse(text, setOf("a", "b", "c")) { list, value -> seen += list to value }
        assertEquals<List<Pair<String, Any?>>>(listOf("a" to 1.0, "a" to mapOf("a" to listOf(2.0)), "c" to "z"), seen)
        val none = emptyList<Any?>()
        assertEquals(mapOf<String, Any?>("x" to listOf(7.0), "a" to none, "b" to none, "c" to none, "y" to mapOf("a" to listOf(3.0))), rest)
    }

    @Test fun `what should be a long list and is none stays as it is`() {
        assertEquals(mapOf("a" to 5.0), Json.parse("""{"a":5}""", setOf("a")) { _, _ -> error("no element") })
        assertFailsWith<JsonException> { Json.parse("""{"a":""", setOf("a")) { _, _ -> } }
        assertFailsWith<JsonException> { Json.parse("""{"a":[1""", setOf("a")) { _, _ -> } }
    }
}
