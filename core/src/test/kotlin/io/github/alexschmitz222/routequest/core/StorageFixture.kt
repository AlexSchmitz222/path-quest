// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import java.io.File
import java.nio.file.Files
import java.util.zip.GZIPInputStream
import kotlin.test.AfterTest

/** A store in a temporary folder of its own, and one example of everything that is stored. */
abstract class StorageTest {
    private val folders = mutableListOf<File>()
    protected val dir = folder()
    protected val store = DataStore(dir)

    protected fun folder(): File = Files.createTempDirectory("route-quest").toFile().also(folders::add)

    @AfterTest fun deleteFolders() = folders.forEach { it.deleteRecursively() }

    protected fun file(name: String) = File(dir, name)

    /** The JSON of a file that the store wrote. */
    protected fun unpacked(name: String): String = GZIPInputStream(file(name).inputStream()).use { String(it.readBytes()) }

    /** Every file of a folder with its bytes as text, to see that nothing changed. */
    protected fun contents(folder: File = dir): Map<String, String> =
        folder.walk().filter { it.isFile }.associate { it.relativeTo(folder).path to it.readText(Charsets.ISO_8859_1) }

    protected fun line(n: Int, kind: RoadKind = RoadKind.STREET) = Line(kind, listOf(4778100 + n, 1183400, 4778140 + n, 1183420))

    protected fun pending(
        recording: Long = 1, savedMillis: Long = 0, meters: Double = 1000.0, trackId: String? = null,
        lines: Map<String, Set<Line>> = mapOf("09182" to setOf(line(recording.toInt()))),
    ) = Pending(recording, savedMillis, RecordingSummary(meters, 20812, night = false, border = true), lines, trackId)

    protected fun waiting(id: String = "w1", recording: Long = 1, epochDay: Long = 20812) = Waiting(
        id, recording, "09182", Movement.WALK, epochDay,
        listOf(listOf(WaitingPoint(-4778100, -1183400, 0, 8), WaitingPoint(4778140, 1183420, 12, null))),
    )

    protected fun track(id: String = "t1") = Track(
        id, Movement.BIKE, "Über die Höhe",
        listOf(listOf(TrackPoint(-47.781, -11.834, 1_798_300_000_000, 4.8f), TrackPoint(47.7814, 11.8342, null, null))),
    )
}
