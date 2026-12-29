// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.lang.ref.WeakReference
import java.net.URI
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.attribute.FileTime
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/** Opens a file on the server. A missing one is a FileNotFoundException, everything else that fails an IOException. */
fun interface RoadServer {
    fun open(url: String): InputStream
}

/** OFFLINE: try again later. NO_DATA: nothing for this district yet. APP_TOO_OLD: this version cannot read it. */
enum class RoadProblem { OFFLINE, NO_DATA, APP_TOO_OLD, DAMAGED, NO_SPACE }

class RoadLoadException(val problem: RoadProblem, cause: Throwable? = null) : Exception(problem.name, cause)

/** The road files now come from [host], which nobody agreed to yet. It was not asked for anything. */
class RoadHostException(val host: String) : Exception("new host")

data class LoadedRoads(val district: String, val bytes: Long, val kept: Boolean)

/**
 * The road files on the device. [kept] is safe, [automatic] may be emptied by the system at any time. [address] is the folder
 * of the index, ending in "/". One instance per app.
 *
 * Nothing remembers when a file was used or loaded, not even the date of a file or of its folder: that would tell when
 * somebody was where.
 */
class RoadLibrary(
    private val kept: File, private val automatic: File, private val address: String, private val server: RoadServer,
) : RoadSource {
    private val lock = Any()

    /** One lock per district, so that two loads do not write the same file. Never taken while [lock] is held. */
    private val loading = ConcurrentHashMap<String, Any>()

    /** District -> the folder its file is in. */
    private val folders: MutableMap<String, File> by lazy(::scan)
    private val hashes = HashMap<String, String>()
    private val recent = object : LinkedHashMap<String, RoadFile>(HELD + 1, 1f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, RoadFile>) = size > HELD
    }
    private val alive = HashMap<String, WeakReference<RoadFile>>()

    private var stored: RoadIndex? = null
    private var storedRead = false

    /** Whether [stored] came from the server while this instance lived. */
    private var fetched = false

    /** The stored one; null if never loaded or unreadable. */
    val index: RoadIndex?
        get() = synchronized(lock) {
            if (!storedRead) {
                stored = readIndex()
                storedRead = true
            }
            stored
        }

    /** Where the files come from: host of the folder the index names, else of [address]. */
    val host: String get() = host(index)

    private fun host(index: RoadIndex?): String = URI(index?.files ?: address).host.orEmpty()

    /** Throws [RoadLoadException], or [StorageException] if it cannot be stored; then the stored index stays. */
    fun loadIndex(): RoadIndex {
        val bytes = fetchIndex()
        val index = try {
            RoadIndex.parse(String(bytes, Charsets.UTF_8))
        } catch (e: JsonException) {
            throw RoadLoadException(RoadProblem.DAMAGED, e)
        }
        synchronized(lock) {
            folders // Before the temporary file exists: the first look at the folders removes left over ones.
            writing {
                Files.createDirectories(kept.toPath())
                val part = File(kept, RoadIndex.NAME + PART)
                try {
                    FileOutputStream(part).use {
                        it.write(bytes)
                        it.fd.sync()
                    }
                    Files.setLastModifiedTime(part.toPath(), FileTime.fromMillis(0))
                    Files.move(part.toPath(), File(kept, RoadIndex.NAME).toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
                } finally {
                    part.delete()
                    undate()
                }
            }
            stored = index
            storedRead = true
            fetched = true
        }
        return index
    }

    /** Sorted by district. */
    fun loaded(): List<LoadedRoads> = synchronized(lock) {
        folders.entries
            .mapNotNull { (district, folder) ->
                val file = path(folder, district)
                if (file.isFile) LoadedRoads(district, file.length(), folder == kept) else null
            }
            .sortedBy { it.district }
    }

    /** Whether the file is the one in the index; null without index or file, or if the index does not have the district. */
    fun current(district: String): Boolean? = synchronized(lock) {
        val region = index?.regions?.get(district) ?: return null
        val folder = folders[district] ?: return null
        val hash = hashes[district] ?: try {
            hash(path(folder, district)).also { hashes[district] = it }
        } catch (e: IOException) {
            return null
        }
        hash == region.sha256
    }

    override fun has(district: String): Boolean = synchronized(lock) { district in folders }

    override fun file(district: String): RoadFile? = synchronized(lock) {
        val folder = folders[district] ?: return null
        val path = path(folder, district)
        if (!path.isFile) {
            // The system emptied the cache.
            forget(district)
            return null
        }
        recent[district] ?: alive[district]?.get()?.also { recent[district] = it } ?: read(district, path)
    }

    /**
     * Downloads the file of [district] and checks it. [progress] gets the bytes so far; if it throws, the loading stops and the
     * exception is passed on. [agreed] is asked about the host of the files before anything is loaded from it, because the index
     * that is loaded here can name another one than the stored one did. [replace] is called with the old and the new file before
     * the new one takes the place of the old. Throws [RoadLoadException], [RoadHostException] without [agreed], or
     * [StorageException] if the file cannot be stored; then the old one is still there.
     */
    fun load(
        district: String, keep: Boolean, progress: (Long) -> Unit = {}, agreed: (host: String) -> Boolean = { true },
        replace: (before: RoadFile?, after: RoadFile) -> Unit = { _, _ -> },
    ) {
        synchronized(loading.getOrPut(district) { Any() }) {
            var index = synchronized(lock) { stored.takeIf { fetched } } ?: loadIndex()
            var region = region(index, district, agreed)
            val folder = synchronized(lock) { target(district, keep) }
            val part = File(folder, district + PART)
            try {
                writing { Files.createDirectories(folder.toPath()) }
                var problem = download(index, region, part, progress)
                if (problem != null) {
                    // The road data was probably renewed just now.
                    index = loadIndex()
                    region = region(index, district, agreed)
                    problem = download(index, region, part, progress)
                    if (problem != null) throw RoadLoadException(problem)
                }
                val after = probe(part, district)
                // Not under [lock]: [replace] takes the lock of RoadBook, which calls back into this class.
                replace(file(district), after)
                install(district, after, region.sha256, part, keep)
            } finally {
                part.delete()
                undate()
            }
        }
    }

    /** Moves an automatically loaded file to the kept ones. */
    fun keep(district: String): Unit = synchronized(lock) {
        if (folders[district] != automatic) return
        val source = path(automatic, district)
        if (!source.isFile) {
            forget(district)
            return
        }
        writing {
            Files.createDirectories(kept.toPath())
            Files.move(source.toPath(), path(kept, district).toPath(), REPLACE_EXISTING)
        }
        undate()
        folders[district] = kept
    }

    fun delete(district: String): Unit = synchronized(lock) {
        if (!UserDataJson.REGION_ID.matches(district)) return
        writing {
            Files.deleteIfExists(path(kept, district).toPath())
            Files.deleteIfExists(path(automatic, district).toPath())
        }
        undate()
        forget(district)
    }

    /**
     * Deletes automatically loaded files that are not [needed] until they take no more than [limit] bytes. In random order,
     * because choosing the least used one would mean remembering the use.
     */
    fun tidy(needed: Set<String>, limit: Long = AUTOMATIC_LIMIT): Unit = synchronized(lock) {
        val sizes = folders.filterValues { it == automatic }.keys.associateWith { path(automatic, it).length() }
        var total = sizes.values.sum()
        for (district in (sizes.keys - needed).shuffled()) {
            if (total <= limit) break
            delete(district)
            total -= sizes.getValue(district)
        }
    }

    /**
     * Those of [wanted] that can be loaded automatically without [tidy] deleting a file for them: otherwise the app would load and
     * delete the same districts again and again. None without an index, which knows their sizes.
     */
    fun fitting(wanted: Set<String>, limit: Long = AUTOMATIC_LIMIT): List<String> = synchronized(lock) {
        val sizes = index?.regions?.filterKeys(wanted::contains).orEmpty().mapValues { it.value.bytes }
        var total = folders.filterValues { it == automatic }.keys.sumOf { path(automatic, it).length() }
        sizes.entries.sortedBy { it.value }.takeWhile { (_, bytes) -> (total + bytes <= limit).also { total += bytes } }.map { it.key }
    }

    private fun scan(): MutableMap<String, File> {
        val found = HashMap<String, File>()
        for (folder in listOf(kept, automatic)) {
            for (file in folder.listFiles().orEmpty()) {
                if (file.name.endsWith(PART)) {
                    file.delete()
                    continue
                }
                val district = file.name.removeSuffix(SUFFIX)
                if (district == file.name || !UserDataJson.REGION_ID.matches(district)) continue
                // [kept] comes first and wins.
                if (district in found) file.delete() else found[district] = folder
            }
        }
        undate() // Also after a process that ended while writing.
        return found
    }

    /** Every change in a folder dates it anew. Best effort: a folder that does not exist yet stays as it is. */
    private fun undate() {
        for (folder in listOf(kept, automatic)) folder.setLastModified(0)
    }

    private fun path(folder: File, district: String) = File(folder, district + SUFFIX)

    private fun target(district: String, keep: Boolean) = if (keep || folders[district] == kept) kept else automatic

    private fun remember(district: String, file: RoadFile) {
        recent[district] = file
        alive[district] = WeakReference(file)
    }

    private fun forget(district: String) {
        folders.remove(district)
        hashes.remove(district)
        recent.remove(district)
        alive.remove(district)
    }

    /** Null if it cannot be read; then it counts as not loaded. A damaged one is deleted, so that it can be loaded again. */
    private fun read(district: String, path: File): RoadFile? = try {
        path.inputStream().use { RoadFile.read(it) }
            .also { if (it.district != district) throw RoadFileException("file of another district") }
            .also { remember(district, it) }
    } catch (e: RoadFileException) {
        if (!e.newer) {
            path.delete()
            undate()
        }
        forget(district)
        null
    } catch (e: IOException) {
        forget(district)
        null
    }

    private fun readIndex(): RoadIndex? = try {
        File(kept, RoadIndex.NAME).takeIf { it.isFile }?.let { RoadIndex.parse(it.readText()) }
    } catch (e: IOException) {
        null
    } catch (e: JsonException) {
        null // The next loading replaces it.
    }

    private fun fetchIndex(): ByteArray = try {
        server.open(address + RoadIndex.NAME).use { input ->
            val out = ByteArrayOutputStream()
            val block = ByteArray(BLOCK)
            while (true) {
                val count = input.read(block)
                if (count < 0) break
                out.write(block, 0, count)
                if (out.size() > INDEX_LIMIT) throw RoadLoadException(RoadProblem.DAMAGED)
            }
            out.toByteArray()
        }
    } catch (e: FileNotFoundException) {
        // The format number is part of the name.
        throw RoadLoadException(RoadProblem.APP_TOO_OLD, e)
    } catch (e: IOException) {
        throw RoadLoadException(RoadProblem.OFFLINE, e)
    }

    private fun region(index: RoadIndex, district: String, agreed: (host: String) -> Boolean): RoadRegion {
        val host = host(index)
        if (!agreed(host)) throw RoadHostException(host)
        return index.regions[district] ?: throw RoadLoadException(RoadProblem.NO_DATA)
    }

    /** Null if [part] now holds the file of the index; NO_DATA if the server has none, DAMAGED if it is another one. */
    private fun download(index: RoadIndex, region: RoadRegion, part: File, progress: (Long) -> Unit): RoadProblem? {
        val input = try {
            server.open((index.files ?: address) + region.id + SUFFIX)
        } catch (e: FileNotFoundException) {
            return RoadProblem.NO_DATA
        } catch (e: IOException) {
            throw RoadLoadException(RoadProblem.OFFLINE, e)
        }
        val digest = MessageDigest.getInstance("SHA-256")
        try {
            writing { FileOutputStream(part) }.use { out ->
                val block = ByteArray(BLOCK)
                var total = 0L
                while (true) {
                    val count = fill(input, block)
                    if (count == 0) break
                    total += count
                    if (total > region.bytes) return RoadProblem.DAMAGED
                    writing { out.write(block, 0, count) }
                    digest.update(block, 0, count)
                    progress(total)
                }
                writing { out.fd.sync() }
            }
        } finally {
            // Nothing depends on the closing: the checksum tells whether everything arrived.
            runCatching { input.close() }
        }
        return if (hex(digest) == region.sha256) null else RoadProblem.DAMAGED
    }

    /** Fills [block] as far as the stream goes; 0 at its end. */
    private fun fill(input: InputStream, block: ByteArray): Int {
        var size = 0
        try {
            while (size < block.size) {
                val count = input.read(block, size, block.size - size)
                if (count < 0) break
                size += count
            }
        } catch (e: IOException) {
            throw RoadLoadException(RoadProblem.OFFLINE, e)
        }
        return size
    }

    private fun probe(part: File, district: String): RoadFile {
        val file = try {
            part.inputStream().use { RoadFile.read(it) }
        } catch (e: RoadFileException) {
            throw RoadLoadException(if (e.newer) RoadProblem.APP_TOO_OLD else RoadProblem.DAMAGED, e)
        } catch (e: IOException) {
            throw RoadLoadException(RoadProblem.DAMAGED, e)
        }
        if (file.district != district) throw RoadLoadException(RoadProblem.DAMAGED)
        return file
    }

    private fun install(district: String, file: RoadFile, sha256: String, part: File, keep: Boolean): Unit = synchronized(lock) {
        val folder = target(district, keep)
        writing {
            Files.createDirectories(folder.toPath())
            Files.setLastModifiedTime(part.toPath(), FileTime.fromMillis(0))
            Files.move(part.toPath(), path(folder, district).toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
            if (folder == kept) Files.deleteIfExists(path(automatic, district).toPath())
        }
        folders[district] = folder
        hashes[district] = sha256
        remember(district, file)
    }

    private fun hash(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val block = ByteArray(BLOCK)
            while (true) {
                val count = input.read(block)
                if (count < 0) break
                digest.update(block, 0, count)
            }
        }
        return hex(digest)
    }

    private fun hex(digest: MessageDigest) = digest.digest().joinToString("") { "%02x".format(it) }

    private fun <T> writing(write: () -> T): T = try {
        write()
    } catch (e: IOException) {
        if (StorageProblem.of(e) == StorageProblem.FULL) throw RoadLoadException(RoadProblem.NO_SPACE, e)
        throw StorageException(FOLDER, newer = false, e, failedWrite = true)
    }

    companion object {
        const val AUTOMATIC_LIMIT = 50L * 1024 * 1024
        private const val INDEX_LIMIT = 5 * 1024 * 1024
        private const val BLOCK = 64 * 1024

        /** So many files are kept in memory even if nobody else uses them. */
        private const val HELD = 4
        private const val SUFFIX = ".roads.gz"
        private const val PART = ".part"

        /** What a [StorageException] of this class names: which district it was says too much. */
        const val FOLDER = "roads"
    }
}
