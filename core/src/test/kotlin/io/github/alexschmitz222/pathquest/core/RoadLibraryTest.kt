// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import java.io.File
import java.util.concurrent.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class RoadLibraryTest : StorageTest() {
    private val kept = folder()
    private val automatic = folder()
    private val server = FakeServer().apply { publish(roads(), roads("09184")) }
    private fun library(from: RoadServer = server) = RoadLibrary(kept, automatic, FakeServer.ADDRESS, from)
    private val library = library()

    /** [length] tells versions of the same district apart. */
    private fun roads(district: String = "09182", length: Int = 100, format: Int = 1) =
        RoadFixture(district, listOf("${district}100")).apply { road(0 to 0, length to 0) }.bytes(format)

    private fun names(folder: File) = folder.list().orEmpty().sorted()

    private fun fails(problem: RoadProblem, load: () -> Unit) =
        assertEquals(problem, assertFailsWith<RoadLoadException> { load() }.problem)

    @Test fun `a folder that cannot be written is not a full storage`() {
        library.loadIndex()
        kept.setWritable(false)
        try {
            val error = assertFailsWith<StorageException> { library.load("09182", keep = true) }
            assertEquals(StorageProblem.DENIED, error.problem)
            assertEquals("roads could not be written", error.message)
        } finally {
            kept.setWritable(true)
        }
        assertFalse(library.has("09182"))
        library.load("09182", keep = true)
    }

    @Test fun `loads into empty folders`() {
        var bytes = 0L
        library.load("09182", keep = true, progress = { bytes = it })
        assertEquals(1, server.calls[FakeServer.INDEX])
        assertEquals(1, server.calls[server.url("09182")])
        assertTrue(library.has("09182"))
        assertEquals(listOf(LoadedRoads("09182", bytes, kept = true)), library.loaded())
        assertEquals(0L, File(kept, "09182.roads.gz").lastModified())
        assertEquals(listOf("09182.roads.gz", "index-DE-1.json"), names(kept))
        assertEquals(true, library.current("09182"))
    }

    @Test fun `the stored index carries no date, also after loading it again`() {
        repeat(2) {
            library.loadIndex()
            assertEquals(0L, File(kept, "index-DE-1.json").lastModified())
        }
    }

    private fun assertUndated() {
        for (folder in listOf(kept, automatic)) assertEquals(0L, folder.lastModified(), folder.name)
    }

    @Test fun `the folders carry no date after writing and deleting`() {
        library.load("09182", keep = false)
        assertUndated()
        library.keep("09182")
        assertUndated()
        library.load("09184", keep = false)
        library.tidy(needed = emptySet(), limit = 0)
        assertUndated()
        library.delete("09182")
        assertUndated()
        library.loadIndex()
        assertUndated()
    }

    @Test fun `the folders carry no date after a failed load`() {
        server.content[server.url("09182")] = roads(length = 300)
        fails(RoadProblem.DAMAGED) { library.load("09182", keep = true) }
        assertUndated()
    }

    @Test fun `the first look at the folders removes their dates`() {
        File(kept, "09182.roads.gz.part").writeText("left over")
        File(automatic, "09184.roads.gz").writeText("damaged")
        library.has("09182")
        assertUndated()
        assertNull(library.file("09184"))
        assertUndated()
    }

    @Test fun `the index is loaded once per instance`() {
        library.load("09182", keep = true)
        library.load("09184", keep = true)
        assertEquals(1, server.calls[FakeServer.INDEX])
        library().load("09182", keep = true)
        assertEquals(2, server.calls[FakeServer.INDEX])
    }

    @Test fun `renewed road data loads the index again`() {
        library.loadIndex()
        server.publish(roads(length = 200))
        library.load("09182", keep = true)
        assertEquals(2, server.calls[FakeServer.INDEX])
        assertEquals(true, library.current("09182"))
    }

    @Test fun `what stays wrong or missing is reported and leaves nothing behind`() {
        server.content[server.url("09182")] = roads(length = 300)
        fails(RoadProblem.DAMAGED) { library.load("09182", keep = true) }
        server.content.remove(server.url("09182"))
        fails(RoadProblem.NO_DATA) { library.load("09182", keep = true) }
        fails(RoadProblem.NO_DATA) { library.load("09999", keep = true) }
        assertEquals(listOf("index-DE-1.json"), names(kept))
        assertFalse(library.has("09182"))
    }

    @Test fun `a newer format and the file of another district are refused`() {
        server.publishAs("09182", RoadFixture().apply { road(0 to 0, 100 to 0) }.bytes(format = 2))
        fails(RoadProblem.APP_TOO_OLD) { library.load("09182", keep = true) }
        server.publishAs("09182", roads("09184"))
        fails(RoadProblem.DAMAGED) { library().load("09182", keep = true) }
    }

    @Test fun `without an index on the server the app is too old`() {
        server.content.remove(FakeServer.INDEX)
        fails(RoadProblem.APP_TOO_OLD) { library.load("09182", keep = true) }
        assertNull(library.index)
    }

    @Test fun `a damaged index leaves the stored one`() {
        library.loadIndex()
        server.content[FakeServer.INDEX] = "{".toByteArray()
        fails(RoadProblem.DAMAGED) { library.loadIndex() }
        assertEquals(setOf("09182", "09184"), library().index!!.regions.keys)
    }

    @Test fun `a broken connection leaves the old file`() {
        library.load("09182", keep = true)
        val before = File(kept, "09182.roads.gz").readBytes()
        server.publish(roads(length = 200))
        server.broken += server.url("09182")
        fails(RoadProblem.OFFLINE) { library.load("09182", keep = true) }
        assertTrue(before.contentEquals(File(kept, "09182.roads.gz").readBytes()))
        assertEquals(listOf("09182.roads.gz", "index-DE-1.json"), names(kept))
    }

    @Test fun `progress can cancel`() {
        library.load("09182", keep = true)
        val before = File(kept, "09182.roads.gz").readBytes()
        server.publish(roads(length = 200))
        val cancel = CancellationException()
        val thrown = assertFails { library().load("09182", keep = true, progress = { throw cancel }) }
        assertSame(cancel, thrown)
        assertTrue(before.contentEquals(File(kept, "09182.roads.gz").readBytes()))
        assertEquals(listOf("09182.roads.gz", "index-DE-1.json"), names(kept))
    }

    @Test fun `if the replacing fails, the old file stays`() {
        library.load("09182", keep = true)
        val old = library.file("09182")
        server.publish(roads(length = 200))
        assertFailsWith<IllegalStateException> { library.load("09182", keep = true, replace = { _, _ -> error("no") }) }
        assertSame(old, library.file("09182"))
        assertEquals(listOf("09182.roads.gz", "index-DE-1.json"), names(kept))
    }

    @Test fun `an automatic file can be kept, and a kept one stays kept`() {
        library.load("09182", keep = false)
        assertEquals(listOf("09182.roads.gz"), names(automatic))
        library.keep("09182")
        assertEquals(emptyList(), names(automatic))
        assertTrue(library.loaded().single().kept)
        library.load("09182", keep = false)
        assertTrue(library.loaded().single().kept)
        assertEquals(emptyList(), names(automatic))
    }

    @Test fun `loading to keep removes the automatic file`() {
        library.load("09182", keep = false)
        library.load("09182", keep = true)
        assertEquals(emptyList(), names(automatic))
        assertTrue(library.loaded().single().kept)
    }

    @Test fun `a file the system deleted is no longer there`() {
        library.load("09182", keep = false)
        File(automatic, "09182.roads.gz").delete()
        assertNull(library.file("09182"))
        assertFalse(library.has("09182"))
    }

    @Test fun `a damaged file is deleted`() {
        File(kept, "09182.roads.gz").writeText("nonsense")
        assertTrue(library.has("09182"))
        assertNull(library.file("09182"))
        assertFalse(library.has("09182"))
        assertEquals(emptyList(), names(kept))
    }

    @Test fun `the same file is the same object until it is loaded again`() {
        library.load("09182", keep = true)
        val again = library()
        val first = again.file("09182")
        assertSame(first, again.file("09182"))
        again.load("09182", keep = true)
        assertNotSame(first, again.file("09182"))
    }

    @Test fun `the index can name another folder for the files`() {
        val other = FakeServer("https://example.org/roads/").apply { publish(roads()) }
        val library = library(other)
        assertEquals("roads.example", library.host)
        library.load("09182", keep = true)
        assertEquals("example.org", library.host)
        assertEquals(1, other.calls["https://example.org/roads/09182.roads.gz"])
        assertEquals(1, other.calls[FakeServer.INDEX])
    }

    @Test fun `nothing is loaded from another host before somebody agreed`() {
        val other = FakeServer("https://example.org/roads/").apply { publish(roads()) }
        val library = library(other)
        val file = "https://example.org/roads/09182.roads.gz"
        val error = assertFailsWith<RoadHostException> {
            library.load("09182", keep = true, agreed = { it == "roads.example" })
        }
        assertEquals("example.org", error.host)
        assertNull(other.calls[file])
        assertFalse(library.has("09182"))
        // The question can name it.
        assertEquals("example.org", library.host)
        library.load("09182", keep = true, agreed = { it == "example.org" })
        assertEquals(1, other.calls[file])
    }

    @Test fun `a host that changes while loading is asked about too`() {
        library.loadIndex()
        val other = FakeServer("https://example.org/roads/").apply { publish(roads(length = 200)) }
        server.content[server.url("09182")] = roads(length = 200)
        server.content[FakeServer.INDEX] = other.content.getValue(FakeServer.INDEX)
        assertFailsWith<RoadHostException> { library.load("09182", keep = true, agreed = { it == "roads.example" }) }
        assertNull(server.calls["https://example.org/roads/09182.roads.gz"])
    }

    @Test fun `tidying keeps what is needed and the kept files`() {
        val districts = listOf("09101", "09102", "09103", "09104", "09105")
        server.publish(*districts.map { roads(it) }.toTypedArray())
        districts.forEach { library.load(it, keep = false) }
        library.load("09182", keep = true)
        val limit = library.loaded().filterNot { it.kept }.map { it.bytes }.sortedDescending().take(3).sum()
        library.tidy(setOf("09101", "09102"), limit)
        val left = library.loaded().filterNot { it.kept }.map { it.district }
        assertEquals(3, left.size)
        assertTrue(left.containsAll(listOf("09101", "09102")))
        assertTrue(library.has("09182"))
    }

    @Test fun `only what fits is loaded automatically, and tidying then deletes nothing`() {
        val districts = listOf("09101", "09102", "09103", "09104")
        server.publish(*districts.map { roads(it) }.toTypedArray())
        assertEquals(emptyList(), library.fitting(districts.toSet()))
        library.load("09101", keep = false)
        val each = library.loaded().single().bytes
        val sizes = library.index!!.regions.mapValues { it.value.bytes }
        assertEquals(each, sizes["09101"])
        val missing = districts.drop(1).toSet()
        assertEquals(3, library.fitting(missing).size)
        val limit = each + sizes.filterKeys { it in missing }.values.sorted().take(2).sum()
        val fitting = library.fitting(missing, limit)
        assertEquals(2, fitting.size)
        fitting.forEach { library.load(it, keep = false) }
        library.tidy(emptySet(), limit)
        assertEquals(3, library.loaded().size)
        assertEquals(emptyList(), library.fitting(missing - fitting.toSet(), limit))
        assertEquals(emptyList(), library.fitting(setOf("AT-1")))
    }

    @Test fun `left overs are removed and the kept file wins`() {
        File(kept, "09182.roads.gz").writeBytes(roads())
        File(automatic, "09182.roads.gz").writeBytes(roads(length = 200))
        File(automatic, "09184.part").writeText("half")
        File(automatic, "notes.txt").writeText("not mine")
        assertEquals(listOf("09182"), library.loaded().map { it.district })
        assertEquals(listOf("notes.txt"), names(automatic))
        library.delete("09182")
        assertEquals(emptyList(), library.loaded())
    }
}
