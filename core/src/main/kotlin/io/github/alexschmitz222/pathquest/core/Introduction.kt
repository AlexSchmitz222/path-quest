// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

/** Why the introduction is shown. */
sealed interface Intro {
    /** The first start. */
    data object First : Intro

    /** The first start of a newer version; [since] is the version used before. */
    data class Update(val since: String) : Intro

    /** Asked for in the settings. */
    data object Again : Intro
}

/**
 * The pages of the introduction in their order. [since] is the version that brought a page later than the first one: after an
 * update from an older version it is shown again.
 */
enum class IntroStep(val since: String? = null) {
    UPDATED, WELCOME, KINDS, LOCATION, AUTO, ROADS, MAPS,

    /** Shown again since looking for updates is on by default: nothing is asked before the user saw the switch. */
    UPDATES("0.1.2"),
    LOOK, PLAY, IMPORT, TIPS, DONE
}

/** The pages of the guide "How to use the app": one thing to do on each, in the order of a first recording. */
enum class HowToStep { OPEN, MOVEMENT, START, STOP, MAP, PROGRESS, AUTO }

/** What a start shows before the app. */
object Introduction {
    /** What changed after version [since]; newest first, as in the changelog. */
    fun news(releases: List<ChangelogRelease>, since: String): List<ChangelogRelease> =
        releases.filter { it.version != "Unreleased" && Versions.isNewer(it.version, since) }

    /** Null shows nothing; [current] is then to be remembered as the last version. [releases] are only read after an update. */
    fun atStart(introduced: Boolean, lastVersion: String?, current: String, releases: () -> List<ChangelogRelease>): Intro? = when {
        !introduced -> Intro.First
        lastVersion == null || !Versions.isNewer(current, lastVersion) -> null
        news(releases(), lastVersion).isEmpty() && IntroStep.entries.none { it.isNewAfter(lastVersion) } -> null
        else -> Intro.Update(lastVersion)
    }

    /** [nothingCollected]: only then there is something to bring along. */
    fun steps(intro: Intro, motionSensor: Boolean, nothingCollected: Boolean): List<IntroStep> = IntroStep.entries.filter {
        when {
            it == IntroStep.AUTO && !motionSensor -> false
            intro is Intro.Update -> it == IntroStep.UPDATED || it.isNewAfter(intro.since)
            it == IntroStep.IMPORT -> nothingCollected
            else -> it != IntroStep.UPDATED
        }
    }

    /**
     * Nothing is shown that this phone does not offer. Nor is the switch of automatic recording while that is on already: who did
     * what the guide says would switch it off.
     */
    fun howTo(motionSensor: Boolean, automatic: Boolean): List<HowToStep> =
        HowToStep.entries.filter { it != HowToStep.AUTO || (motionSensor && !automatic) }

    private fun IntroStep.isNewAfter(version: String) = since != null && Versions.isNewer(since, version)
}
