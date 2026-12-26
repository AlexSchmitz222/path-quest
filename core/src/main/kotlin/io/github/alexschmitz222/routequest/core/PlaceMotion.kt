// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest.core

/**
 * When things happen at the places of the growing map, in seconds from the start of the sound. [Sounds] and the picture both
 * read it, so that a puff of smoke is seen when it is heard.
 */
object PlaceMotion {
    /** The steam engine rolls in, brakes from [STEAM_BRAKE] on and stands still at [STEAM_STOP]. */
    const val STEAM_BRAKE = 2.4f
    const val STEAM_STOP = 5.4f
    private const val PUFFS = 20

    /** How much of its way (0 to 1) the engine has done. The way per puff is always the same, as on a real one. */
    fun steam(t: Float): Float {
        val whole = STEAM_BRAKE + (STEAM_STOP - STEAM_BRAKE) / 2
        val x = t.coerceIn(0f, STEAM_STOP)
        val left = STEAM_STOP - x
        return if (x < STEAM_BRAKE) x / whole else 1f - left * left / (2 * (STEAM_STOP - STEAM_BRAKE)) / whole
    }

    /** The moments of the puffs, closer together the faster it goes. */
    val steamPuffs: List<Float> = (0 until PUFFS).map { puff ->
        var low = 0f
        var high = STEAM_STOP
        repeat(24) { val middle = (low + high) / 2; if (steam(middle) < (puff + 0.5f) / PUFFS) low = middle else high = middle }
        low
    }

    /** The express train is in the middle of the picture, the aeroplane right overhead. */
    const val EXPRESS_PASS = 1.7f
    const val AEROPLANE_PASS = 2.4f

    /** The ship has arrived when it blows its horn. */
    const val HORN_START = 2.1f
    const val HORN_END = 4.7f

    /** The neighbour pulls the cord twice, then the mower runs until it is out of sight. */
    val mowerPulls = listOf(0.1f, 0.75f)
    const val MOWER_START = 1.15f
    const val MOWER_END = 4.9f

    /** Somebody rings twice: when, and the pitch in hertz. */
    val doorBell = listOf(0.02f to 830.6f, 0.5f to 659.3f, 1.45f to 830.6f, 1.93f to 659.3f)

    /** A tone of the alphorn: when, which overtone, and its written length in eighths (1, 2 a quarter, 4 a half note). */
    class HornTone(val start: Float, val overtone: Int, val eighths: Int)

    private const val EIGHTH = 0.215f

    /**
     * One melody: it climbs, yodels twice and comes home. No two tones begin three eighths apart, so that the echo, which comes
     * [ALPHORN_ECHO] later, always falls between them: it fills the rests after the two playful figures.
     */
    val alphornNotes = listOf(
        Triple(0, 3, 2), Triple(2, 4, 2), Triple(4, 5, 2), Triple(6, 6, 2), Triple(8, 4, 4),
        Triple(12, 6, 1), Triple(13, 8, 1), Triple(14, 6, 4), Triple(18, 5, 1), Triple(19, 6, 1), Triple(20, 5, 4),
        Triple(24, 3, 2), Triple(26, 4, 4),
    ).map { (at, overtone, eighths) -> HornTone(0.02f + at * EIGHTH, overtone, eighths) }
    const val ALPHORN_ECHO = 3 * EIGHTH

    /** Every tone sounds for its written length, the last one a little longer. */
    fun seconds(tone: HornTone): Float = tone.eighths * EIGHTH - 0.01f + if (tone === alphornNotes.last()) 0.3f else 0f

    /** The strokes of the church bell. */
    val churchStrokes = List(3) { 0.02f + it * 1.1f }

    /** The notes of the wedding song: when, how long, and the pitch relative to its key note. */
    val weddingNotes = listOf(
        Triple(0f, 1f, 3f / 4), Triple(1f, 0.75f, 1f), Triple(1.75f, 0.25f, 1f), Triple(2f, 2f, 1f),
        Triple(4f, 1f, 3f / 4), Triple(5f, 0.75f, 9f / 8), Triple(5.75f, 0.25f, 15f / 16), Triple(6f, 3.4f, 1f),
    ).map { (beat, beats, pitch) -> Triple(0.05f + beat * 0.52f, beats * 0.52f, pitch) }

    const val LIGHTNING = 0.6f

    /** It rains all through the thunderstorm: how long, how long it takes to set in and to stop. */
    const val RAIN = 6.4f
    const val RAIN_IN = 0.8f
    const val RAIN_OUT = 1.6f

    /** Start and length of every call. */
    val cockCall = 0.05f to 2.0f
    val cowCall = 0.05f to 2.2f
    /** The wolf in the picture; two others answer it from afar. */
    val wolfCall = 0.05f to 2.9f
    val owlCalls = listOf(0.1f to 0.85f, 1.85f to 0.14f, 2.15f to 1.35f)
}
