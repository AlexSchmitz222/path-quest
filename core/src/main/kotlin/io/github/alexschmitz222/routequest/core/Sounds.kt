// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * The sounds of the glowing roads and of the places on the growing map, synthesised (no sound files, no licences to track):
 * 16-bit mono at [RATE]. The weight lies above 400 Hz, because a phone's speaker plays little below that.
 */
object Sounds {
    const val RATE = 22050

    /** How long the light of one wave and of the great glow runs; the last note rings on for a moment after it. */
    const val GLOW_SECONDS = 2.6f
    const val GREAT_GLOW_SECONDS = 6f

    /** One rising run of small bells over a soft chord, as long as one wave of light. */
    fun glow(): ShortArray = Mix(GLOW_SECONDS + 1.2f).apply {
        rise(0f, GLOW_SECONDS - 0.5f, 1f)
        chord(0f, GLOW_SECONDS, 0.10f, D4, 1f, 1.5f, 1.25f)
        echo(0.19f, 0.35f)
    }.finish(0.7f)

    /** The same run three times, each higher than the one before, and a wide chord when everything is lit. */
    fun greatGlow(): ShortArray = Mix(GREAT_GLOW_SECONDS + 2f).apply {
        listOf(1f, 4f / 3, 3f / 2).forEachIndexed { i, pitch ->
            rise(i * 1.6f, 1.5f, pitch)
            chord(i * 1.6f, 2.2f, 0.10f, D4 * pitch, 1f, 1.5f, 1.25f)
        }
        val last = 4.9f
        for ((i, f) in listOf(1f, 1.5f, 2f, 2.5f, 3f, 4f).withIndex()) bell(last + i * 0.035f, D5 * f, 0.34f / (1 + i * 0.25f), 1.5f)
        chord(last - 0.4f, 3f, 0.14f, D4, 1f, 1.5f, 1.25f, 2f)
        echo(0.23f, 0.4f)
    }.finish(0.75f)

    /**
     * The voice of the landmark that appears on the growing map with [rank] (0 to 6): door bell, cock, church, owl, steam engine,
     * alphorn, ship. Now and then a [rare] visitor is seen and heard in its place: a lawn mower, a cow, a wedding, wolves, an
     * express train, a thunderstorm, an aeroplane.
     */
    fun place(rank: Int, rare: Boolean = false): ShortArray = when (rank) {
        0 -> if (rare) lawnMower() else doorBell()
        1 -> if (rare) cow() else cock()
        2 -> if (rare) weddingSong() else church()
        3 -> if (rare) wolves() else owl()
        4 -> if (rare) expressTrain() else steamEngine()
        5 -> if (rare) thunderstorm() else alphorn()
        6 -> if (rare) aeroplane() else sea()
        else -> throw IllegalArgumentException("no place for rank $rank")
    }

    private const val D4 = 293.66f
    private const val D5 = 2 * D4

    /** A pentatonic scale, which sounds well in any combination. */
    private val SCALE = floatArrayOf(1f, 9f / 8, 5f / 4, 3f / 2, 5f / 3, 2f, 9f / 4, 5f / 2, 3f, 10f / 3, 4f)

    private fun Mix.rise(start: Float, seconds: Float, pitch: Float) {
        for ((i, step) in SCALE.withIndex()) {
            // Faster and faster, as the circle of light meets more and more roads.
            val at = seconds * (i / (SCALE.size - 1f)).pow(0.75f)
            bell(start + at, D5 * pitch * step, 0.30f * (1f - 0.04f * i), 3.2f)
        }
    }

    private fun Mix.chord(start: Float, seconds: Float, amp: Float, base: Float, vararg notes: Float) = add(start, seconds) { t ->
        val swell = sin(PI * t / seconds).toFloat().pow(1.5f)
        var s = 0f
        for (note in notes) for (detune in floatArrayOf(0.998f, 1.002f)) for (h in 1..3) s += sine(base * note * detune * h, t) / (h * h)
        s * swell * amp
    }

    private fun aeroplane() = Mix(6.2f).apply {
        val random = Random(5)
        // It takes off over our heads: the whine ahead of it, the roar behind it, both falling as it passes.
        fun near(t: Float, middle: Float) = 1f / (1f + ((t - middle) / 0.9f).pow(2))
        for (f in floatArrayOf(1650f, 2480f)) {
            var phase = 0.0
            add(0f, 6f) { t ->
                val passing = 1f + 0.22f * tanh((PlaceMotion.AEROPLANE_PASS - t) * 1.6f)
                phase += 2 * PI * f * passing / RATE
                sin(phase).toFloat() * near(t, 2.0f) * bow(t, 6f, 0.4f, 1f) * 0.10f
            }
        }
        for ((f, middle, amp) in listOf(Triple(2200f, 2.1f, 0.55f), Triple(750f, 2.5f, 1.3f), Triple(260f, 2.9f, 2.4f), Triple(110f, 3.3f, 3.2f))) {
            hiss(0f, 6.1f, f, 0.5f, amp, random) { near(it, middle) * bow(it, 6.1f, 0.5f, 1.2f) }
        }
        roar(0.8f)
    }.finish(0.75f)

    private fun doorBell() = Mix(4.4f).apply {
        for ((start, f) in PlaceMotion.doorBell) for ((ratio, amp, decay) in listOf(Triple(1f, 0.6f, 2.4f), Triple(2f, 0.14f, 4f), Triple(2.76f, 0.16f, 6f), Triple(5.4f, 0.06f, 14f))) tone(start, f * ratio, amp, decay)
        echo(0.08f, 0.12f)
    }.finish(0.6f)

    private fun lawnMower() = Mix(5.4f).apply {
        val random = Random(8)
        // The cord whirs twice, the second time the engine catches.
        for (pull in PlaceMotion.mowerPulls) for (tooth in 0..13) {
            val at = pull + 0.34f * (tooth / 14f).pow(0.7f)
            hiss(at, 0.02f, 1500f + 60f * tooth, 1.2f, 0.7f, random) { exp(-it * 190f) }
            tone(at, 210f + 8f * tooth, 0.2f, 60f)
        }
        val seconds = PlaceMotion.MOWER_END - PlaceMotion.MOWER_START
        voice(PlaceMotion.MOWER_START, seconds, 1f, 0.55f, { u -> if (u < 0.12f) 20f + 34f * (u / 0.12f) else 54f - 2f * sine(1.3f, u * seconds) }, { _, f ->
            0.8f * peak(f, 230f, 130f) + peak(f, 640f, 240f) + 0.5f * peak(f, 1350f, 350f)
        })
        // The blade in the grass.
        hiss(PlaceMotion.MOWER_START + 0.3f, seconds - 0.3f, 2700f, 0.5f, 0.16f, random) { bow(it, seconds - 0.3f, 0.4f, 0.8f) * (0.8f + 0.2f * sine(27f, it)) }
        roar(0.8f)
    }.finish(0.5f)

    private fun cock() = Mix(2.9f).apply {
        // Ki-ke-ri-kii: a rough throat, the last cry long and sinking.
        val start = PlaceMotion.cockCall.first
        val throat = { _: Float, f: Float -> peak(f, 850f, 380f) + 0.75f * peak(f, 1750f, 450f) + 0.22f * peak(f, 2800f, 600f) + 0.1f }
        voice(start, 0.17f, 0.7f, 0.35f, { u -> curve(u, 300f, 400f, 410f, 370f) }, throat)
        voice(start + 0.23f, 0.2f, 0.85f, 0.35f, { u -> curve(u, 370f, 460f, 460f, 420f) }, throat)
        voice(start + 0.49f, 0.16f, 0.8f, 0.35f, { u -> curve(u, 400f, 480f, 480f, 450f) }, throat)
        voice(start + 0.7f, 1.3f, 1f, 0.4f, { u -> curve(u, 430f, 545f, 500f, 290f) }, throat)
        echo(0.34f, 0.18f)
    }.finish(0.6f)

    private fun cow() = Mix(3.2f).apply {
        // The mouth is shut at first: mmm, then uuuh.
        voice(PlaceMotion.cowCall.first, PlaceMotion.cowCall.second, 1f, 0.12f, { u -> curve(u, 118f, 172f, 160f, 104f) }, { u, f ->
            val open = minOf(1f, maxOf(0f, (u - 0.12f) * 5f))
            peak(f, 300f, 160f) + open * (0.9f * peak(f, 640f, 240f) + 0.4f * peak(f, 1150f, 300f) + 0.12f * peak(f, 2300f, 400f))
        })
        echo(0.29f, 0.2f)
    }.finish(0.65f)

    /** Three equal strokes of the bell of the village church. */
    private fun church() = Mix(4.8f).apply {
        for (at in PlaceMotion.churchStrokes) strike(at, 740f, 1f)
        echo(0.27f, 0.12f)
    }.finish(0.65f)

    private fun weddingSong() = Mix(6.8f).apply {
        // "Treulich geführt" (Wagner, 1850, free of rights) on the organ of the church.
        fun pipe(start: Float, f: Float, seconds: Float, amp: Float) = add(start, seconds) { t ->
            var x = 0f
            // The stops: 8', 4', 2 2/3', 2' and a little of 1 1/3'.
            for ((ratio, strength) in ORGAN) x += strength * (sine(f * ratio, t) + 0.35f * sine(f * ratio * 1.0025f, t))
            x * bow(t, seconds, 0.03f, 0.07f) * amp
        }
        val notes = PlaceMotion.weddingNotes
        // A short gap between equal notes, so that each is heard on its own.
        for ((start, seconds, pitch) in notes) pipe(start, D5 * pitch, seconds - 0.035f, 0.30f)
        val beat = notes[1].first - notes[0].first
        for ((from, beats, chord) in listOf(
            Triple(1f, 3f, listOf(1f / 2, 1f, 5f / 4, 3f / 2)), Triple(4f, 2f, listOf(3f / 4, 9f / 8, 21f / 16, 15f / 8)), Triple(6f, 3.4f, listOf(1f / 2, 1f, 5f / 4, 3f / 2)),
        )) for (pitch in chord) pipe(notes[0].first + from * beat, D4 * pitch, beats * beat - 0.05f, 0.10f)
        echo(0.11f, 0.25f)
        echo(0.29f, 0.3f)
    }.finish(0.6f)

    private val ORGAN = listOf(1f to 1f, 2f to 0.55f, 3f to 0.3f, 4f to 0.28f, 6f to 0.1f)

    private val BELL = listOf(0.5f to 0.15f, 1f to 0.4f, 1.2f to 0.45f, 1.5f to 0.2f, 2f to 0.9f, 2.51f to 0.3f, 3.01f to 0.45f, 4.17f to 0.4f, 5.43f to 0.3f, 6.8f to 0.2f)

    private fun Mix.strike(at: Float, f: Float, loud: Float) { for ((ratio, amp) in BELL) tone(at, f * ratio, amp * 0.3f * loud, 1.3f + ratio * 0.6f) }

    private fun owl() = Mix(4.6f).apply {
        val random = Random(3)
        fun hoot(start: Float, seconds: Float, f: Float, trembling: Boolean) {
            var phase = 0.0
            add(start, seconds) { t ->
                val u = t / seconds
                phase += 2 * PI * f * (0.94f + 0.06f * minOf(1f, t / 0.12f) - 0.05f * u * u) / RATE
                val tremble = if (trembling) 0.62f + 0.38f * sine(11f, t) else 1f
                (sin(phase) + 0.14 * sin(2 * phase) + 0.05 * sin(3 * phase)).toFloat() * bow(t, seconds, 0.07f, 0.16f) * tremble * 0.6f
            }
            hiss(start, seconds, f * 1.6f, 1.2f, 0.09f, random) { bow(it, seconds, 0.05f, 0.15f) }
        }
        // Huuu ... hu, hu-hu-huuu.
        for ((i, call) in PlaceMotion.owlCalls.withIndex()) hoot(call.first, call.second, if (i == 1) 520f else 560f, trembling = i == 2)
        echo(0.39f, 0.32f)
        hiss(0f, 4.6f, 2600f, 0.5f, 0.05f, random) { sin(PI * it / 4.6f).toFloat() }
    }.finish(0.6f)

    private fun wolves() = Mix(5.4f).apply {
        for ((start, pitch, loud) in listOf(Triple(PlaceMotion.wolfCall.first, 1f, 1f), Triple(1.5f, 1.22f, 0.4f), Triple(1.9f, 0.83f, 0.3f))) {
            voice(start, PlaceMotion.wolfCall.second, loud, 0.04f, { u -> pitch * (if (u < 0.16f) 260f + 250f * sin(PI / 2 * u / 0.16f).toFloat() else 510f - 170f * ((u - 0.16f) / 0.84f).pow(2.5f)) * (1f + 0.008f * sine(4.3f, u * 2.9f)) }, { _, f ->
                peak(f, 520f, 260f) + 0.35f * peak(f, 1050f, 300f) + 0.08f * peak(f, 2100f, 500f)
            })
        }
        echo(0.47f, 0.35f)
    }.finish(0.6f)

    private fun steamEngine() = Mix(6.8f).apply {
        val random = Random(5)
        // The whistle, short and long: three pipes under steam. The pitch climbs with the pressure and sags when the valve shuts.
        for ((start, seconds) in listOf(0.05f to 0.32f, 0.55f to 1.35f)) {
            for ((f, amp) in listOf(784f to 0.8f, 987.8f to 1f, 1174.7f to 0.8f)) {
                var phase = 0.0
                add(start, seconds) { t ->
                    val left = seconds - t
                    phase += 2 * PI * f * (1f - 0.10f * exp(-t * 22f) - 0.07f * exp(-left * 16f)) * (1f + 0.004f * sine(7f, t)) / RATE
                    (sin(phase) + 0.35 * sin(2 * phase) + 0.18 * sin(3 * phase) + 0.08 * sin(4 * phase)).toFloat() * bow(t, seconds, 0.04f, 0.1f) * 0.2f * amp
                }
            }
            hiss(start, seconds + 0.12f, 3400f, 0.5f, 0.30f, random) { bow(it, seconds + 0.12f, 0.02f, 0.16f) }
            hiss(start, seconds, 1100f, 1f, 0.20f, random) { bow(it, seconds, 0.03f, 0.1f) }
        }
        // It rolls in from afar: four puffs to a turn of the wheels, the first the strongest, slower and slower.
        for ((puff, at) in PlaceMotion.steamPuffs.withIndex()) {
            val loud = (if (puff % 4 == 0) 1f else 0.7f) * (0.3f + 0.7f * PlaceMotion.steam(at))
            hiss(at, 0.26f, 380f, 0.6f, loud * 2.4f, random) { minOf(1f, it / 0.012f) * exp(-it * 15f) }
            hiss(at, 0.2f, 1700f, 0.5f, loud * 0.9f, random) { minOf(1f, it / 0.012f) * exp(-it * 19f) }
        }
        // It stands and lets off steam.
        hiss(PlaceMotion.STEAM_STOP, 1.2f, 4200f, 0.4f, 0.5f, random) { minOf(1f, it / 0.05f) * exp(-it * 3.2f) }
        echo(0.31f, 0.2f)
    }.finish(0.68f)

    private fun expressTrain() = Mix(4.2f).apply {
        val random = Random(6)
        fun near(t: Float) = 1f / (1f + ((t - PlaceMotion.EXPRESS_PASS) / 0.45f).pow(2))
        for ((f, amp) in listOf(170f to 2.2f, 620f to 1.3f, 2100f to 0.7f)) hiss(0f, 4.1f, f, 0.5f, amp, random) { near(it) * bow(it, 4.1f, 0.4f, 0.8f) }
        var phase = 0.0
        add(0f, 4f) { t -> phase += 2 * PI * 620f * (1f + 0.16f * tanh((PlaceMotion.EXPRESS_PASS - t) * 4f)) / RATE; (sin(phase) + 0.4 * sin(2 * phase)).toFloat() * near(t) * bow(t, 4f, 0.4f, 0.8f) * 0.18f }
        var at = 0.5f
        while (at < 3.2f) { for ((delay, soft) in listOf(0f to 0.8f, 0.05f to 1f)) hiss(at + delay, 0.07f, 480f, 0.8f, 3.4f * soft * near(at), random) { minOf(1f, it / 0.003f) * exp(-it * 50f) }; at += 0.19f }
        roar(0.9f)
    }.finish(0.72f)

    private fun thunderstorm() = Mix(6.4f).apply {
        val random = Random(4)
        // Rain sets in, lightning cracks, then the thunder rolls from peak to peak.
        hiss(0f, PlaceMotion.RAIN, 5200f, 0.4f, 0.14f, random) { bow(it, PlaceMotion.RAIN, PlaceMotion.RAIN_IN, PlaceMotion.RAIN_OUT) }
        hiss(PlaceMotion.LIGHTNING, 0.5f, 1400f, 0.4f, 1.3f, random) { exp(-it * 13f) }
        for ((delay, strength, seconds) in listOf(Triple(0.6f, 1f, 1.2f), Triple(1.2f, 0.8f, 1.3f), Triple(1.9f, 0.9f, 1.5f), Triple(2.8f, 0.55f, 1.8f), Triple(3.9f, 0.3f, 1.9f))) {
            hiss(delay, seconds, 95f, 0.6f, 3.6f * strength, random) { bow(it, seconds, 0.06f, seconds * 0.8f) }
            hiss(delay, seconds, 320f, 0.5f, 1.5f * strength, random) { bow(it, seconds, 0.05f, seconds * 0.85f) }
        }
        echo(0.47f, 0.28f)
        roar(0.9f)
    }.finish(0.75f)

    private fun alphorn() = Mix(8.2f).apply {
        // Natural notes only: overtones of the same tube.
        val base = 116.5f
        for (tone in PlaceMotion.alphornNotes) {
            val f = base * tone.overtone
            val seconds = PlaceMotion.seconds(tone)
            add(tone.start, seconds) { t ->
                val open = minOf(1f, t / 0.12f)
                var s = 0f
                for (h in 1..7) s += sine(f * h, t) * exp(-0.55f * (h - 1) / (0.4f + 0.6f * open))
                s * bow(t, seconds, 0.05f, minOf(0.12f, seconds / 3)) * 0.3f
            }
        }
        echo(PlaceMotion.ALPHORN_ECHO, 0.4f)
    }.finish(0.6f)

    private const val HORN = 2.6f

    private fun sea() = Mix(6.8f).apply {
        val random = Random(4)
        for ((start, amp) in listOf(0f to 0.5f, 2.6f to 0.6f)) {
            // A wave comes in, breaks and runs out over the sand.
            hiss(start, 3f, 700f, 0.5f, amp * 1.3f, random) { if (it < 1.1f) (it / 1.1f).pow(2) else exp(-(it - 1.1f) * 2.2f) }
            hiss(start + 0.9f, 2.1f, 3800f, 0.5f, amp, random) { minOf(1f, it / 0.25f) * exp(-it * 1.9f) }
        }
        // The horn of a big ship, once the first wave has broken: two deep tones that beat against each other. A phone cannot play
        // the fundamentals, but their many overtones make the ear hear them; the distortion gives the roar.
        add(PlaceMotion.HORN_START, HORN) { t ->
            var x = 0f
            for ((f, a) in listOf(82.4f to 1f, 83.1f to 0.7f, 123.5f to 0.6f)) for (h in 1..14) x += a * sine(f * h, t) / (1f + 0.22f * h)
            (tanh(x * 0.55f) + 0.35f * sine(82.4f, t)) * bow(t, HORN, 0.22f, 0.5f) * (0.93f + 0.07f * sine(11f, t)) * 0.45f
        }
        echo(0.42f, 0.25f)
    }.finish(0.78f)

    /** A smooth line through [a] at the start, [b] at a quarter, [c] at six tenths and [d] at the end. */
    private fun curve(u: Float, a: Float, b: Float, c: Float, d: Float): Float {
        fun between(from: Float, to: Float, x: Float) = from + (to - from) * x * x * (3 - 2 * x)
        return when { u < 0.25f -> between(a, b, u / 0.25f); u < 0.6f -> between(b, c, (u - 0.25f) / 0.35f); else -> between(c, d, ((u - 0.6f) / 0.4f).coerceAtMost(1f)) }
    }

    /** How much a mouth or throat that resonates at [middle] strengthens the frequency [f]. */
    private fun peak(f: Float, middle: Float, width: Float) = exp(-((f - middle) / width).pow(2))

    private fun sine(f: Float, t: Float) = sin(2 * PI * f * t).toFloat()

    /** Fades a note of [seconds] in and out. */
    private fun bow(t: Float, seconds: Float, attack: Float, release: Float) = minOf(1f, t / attack, (seconds - t) / release).coerceAtLeast(0f)

    private class Mix(seconds: Float) {
        private val out = FloatArray((RATE * seconds).toInt())

        inline fun add(start: Float, seconds: Float, sample: (Float) -> Float) {
            val from = (start * RATE).toInt()
            for (i in 0 until (seconds * RATE).toInt()) if (from + i < out.size) out[from + i] += sample(i.toFloat() / RATE)
        }

        /** A sine that dies away, with a start soft enough not to click. */
        fun tone(start: Float, f: Float, amp: Float, decay: Float) {
            if (f < RATE / 2.2f) add(start, 7f / decay) { t -> sine(f, t) * amp * exp(-t * decay) * minOf(1f, t / 0.003f) }
        }

        fun bell(start: Float, f: Float, amp: Float, decay: Float) {
            tone(start, f, amp, decay); tone(start, 2 * f, amp * 0.22f, decay * 1.6f); tone(start, 2.76f * f, amp * 0.12f, decay * 3f)
        }

        fun chirp(start: Float, from: Float, to: Float, seconds: Float, amp: Float) {
            var phase = 0.0
            add(start, seconds) { t -> phase += 2 * PI * (from + (to - from) * t / seconds) / RATE; sin(phase).toFloat() * bow(t, seconds, minOf(0.02f, seconds / 4), minOf(0.04f, seconds / 2)) * amp }
        }

        /**
         * The voice of an animal: overtones of [pitch] at the moment u (0 to 1), as strong as [throat] lets each frequency through.
         * [rough] (0 to 1) makes it hoarse.
         */
        inline fun voice(start: Float, seconds: Float, amp: Float, rough: Float, pitch: (Float) -> Float, throat: (Float, Float) -> Float) {
            val random = Random(11)
            var phase = 0.0
            var wander = 0f
            val strength = FloatArray(40)
            var count = 0
            var i = 0
            add(start, seconds) { t ->
                val u = t / seconds
                val f = pitch(u)
                wander += (random.nextFloat() - 0.5f - wander) * 0.02f
                phase += 2 * PI * f * (1f + rough * wander) / RATE
                // The colour changes slowly: once in 64 samples is enough.
                if (i++ % 64 == 0) { count = minOf(strength.size, (9000f / f).toInt()); for (h in 0 until count) strength[h] = throat(u, f * (h + 1)) }
                var x = 0f
                for (h in 0 until count) if (strength[h] > 0.002f) x += sin(phase * (h + 1)).toFloat() * strength[h]
                x += rough * 0.8f * (random.nextFloat() - 0.5f)
                x * (1f - rough * 0.5f * (1f + sine(63f, t)) / 2) * bow(t, seconds, minOf(0.05f, seconds / 5), seconds * 0.22f) * amp * 0.3f
            }
        }

        /** Noise around the frequency [f]; the larger [q] the more it whistles. */
        inline fun hiss(start: Float, seconds: Float, f: Float, q: Float, amp: Float, random: Random, shape: (Float) -> Float) {
            val w = 2 * PI * f / RATE
            val alpha = sin(w) / (2 * q)
            val b = (alpha / (1 + alpha)).toFloat(); val a1 = (-2 * cos(w) / (1 + alpha)).toFloat(); val a2 = ((1 - alpha) / (1 + alpha)).toFloat()
            var x1 = 0f; var x2 = 0f; var y1 = 0f; var y2 = 0f
            add(start, seconds) { t ->
                val x = random.nextFloat() * 2 - 1
                val y = b * (x - x2) - a1 * y1 - a2 * y2
                x2 = x1; x1 = x; y2 = y1; y1 = y
                y * amp * shape(t)
            }
        }

        /** Presses everything together, which makes deep noise boom also on a small speaker. */
        fun roar(strength: Float) { for (i in out.indices) out[i] = tanh(out[i] * strength) }

        fun echo(delay: Float, strength: Float) {
            val d = (delay * RATE).toInt()
            for (i in d until out.size) out[i] += out[i - d] * strength
        }

        /** Brings the loudest moment to [peak] and lets the end fade to silence. */
        fun finish(peak: Float): ShortArray {
            val loudest = out.maxOf { abs(it) }
            val fade = RATE * 3 / 10
            return ShortArray(out.size) { i -> (out[i] / loudest * peak * minOf(1f, (out.size - 1 - i).toFloat() / fade) * Short.MAX_VALUE).toInt().toShort() }
        }
    }
}
