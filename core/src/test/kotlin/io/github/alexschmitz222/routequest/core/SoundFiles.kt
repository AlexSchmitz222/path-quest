// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import java.io.ByteArrayInputStream
import java.io.File
import javax.sound.sampled.AudioFileFormat
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem

/** Writes all sounds as WAV files to the folder args[0], to listen to them without the app. */
fun main(args: Array<String>) {
    val folder = File(args[0]).apply { mkdirs() }
    val all = mapOf("glow" to Sounds.glow(), "great" to Sounds.greatGlow()) + (0..6).associate { "place$it" to Sounds.place(it) } +
        (0..6).associate { "place${it}b" to Sounds.place(it, rare = true) }
    for ((name, data) in all) {
        val bytes = ByteArray(data.size * 2) { i -> (data[i / 2].toInt() shr (8 * (i % 2))).toByte() }
        val stream = AudioInputStream(ByteArrayInputStream(bytes), AudioFormat(Sounds.RATE.toFloat(), 16, 1, true, false), data.size.toLong())
        AudioSystem.write(stream, AudioFileFormat.Type.WAVE, File(folder, "$name.wav"))
    }
}
