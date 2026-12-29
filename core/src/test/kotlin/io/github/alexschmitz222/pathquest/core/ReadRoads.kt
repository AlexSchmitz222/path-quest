// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import java.io.File
import kotlin.math.abs
import kotlin.system.exitProcess

/** Metres that the sums of a municipality may differ from the index: both sides round. */
private const val TOLERANCE = 0.01
private const val ROUNDING = 50.0

/** What is wrong with the file of [region] for this version of the app, or null. */
internal fun problem(folder: File, region: RoadRegion): String? {
    val file = try {
        File(folder, "${region.id}.roads.gz").inputStream().use { RoadFile.read(it) }
    } catch (e: RoadFileException) {
        return if (e.newer) "written in a newer format" else "damaged: ${e.message}"
    }
    if (file.district != region.id) return "is the file of ${file.district}"
    val found = file.countedPieces().groupBy { it.municipality }
    for (key in found.keys + region.municipalities.keys) {
        val total = region.municipalities[key]?.total ?: return "municipality $key is not in the index"
        val pieces = found[key].orEmpty()
        for (kind in RoadKind.entries) {
            val meters = pieces.filter { it.kind == kind }.sumOf { it.meters }
            if (abs(meters - total.meters(kind)) > ROUNDING + TOLERANCE * meters) return "$kind of $key: $meters m, index ${total.meters(kind)} m"
        }
    }
    return null
}

/** Argument: folder with the road files of a country. Reads the index and all files the way the app does; fails if one is no good. */
fun main(args: Array<String>) {
    val folder = File(args.single())
    val index = RoadIndex.parse(File(folder, RoadIndex.NAME).readText())
    val problems = index.regions.values.toList().parallelStream()
        .map { region -> problem(folder, region)?.let { "${region.id}: $it" } }.toList().filterNotNull()
    problems.forEach { System.err.println("the app cannot use $it") }
    if (problems.isNotEmpty()) exitProcess(1)
    println("the app reads all ${index.regions.size} districts")
}
