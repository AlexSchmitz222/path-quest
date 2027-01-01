// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class IntroductionTest {
    private fun release(version: String) = ChangelogRelease(version, null, listOf(ChangelogSection("Added", listOf("x"))))

    private val releases = listOf("Unreleased", "0.3.0", "0.2.0", "0.1.0").map(::release)

    private fun atStart(introduced: Boolean, lastVersion: String?, current: String = "0.3.0") =
        Introduction.atStart(introduced, lastVersion, current) { releases }

    @Test fun `the first start shows everything, whatever was stored`() {
        assertEquals(Intro.First, atStart(introduced = false, lastVersion = null))
        assertEquals(Intro.First, atStart(introduced = false, lastVersion = "0.3.0"))
    }

    @Test fun `an update shows what is new`() =
        assertEquals(Intro.Update("0.1.0"), atStart(introduced = true, lastVersion = "0.1.0"))

    @Test fun `the same, an older or no known version shows nothing`() {
        assertNull(atStart(introduced = true, lastVersion = "0.3.0"))
        assertNull(atStart(introduced = true, lastVersion = "0.4.0"))
        assertNull(atStart(introduced = true, lastVersion = null))
    }

    @Test fun `an update without news and new pages shows nothing`() =
        assertNull(atStart(introduced = true, lastVersion = "0.3.0", current = "0.3.1"))

    @Test fun `the changelog is only read after an update`() {
        assertNull(Introduction.atStart(true, "0.3.0", "0.3.0") { error("read") })
        assertEquals(Intro.First, Introduction.atStart(false, null, "0.3.0") { error("read") })
    }

    @Test fun `news are the releases after the last version, without the unreleased`() =
        assertEquals(listOf("0.3.0", "0.2.0"), Introduction.news(releases, "0.1.0").map { it.version })

    @Test fun `the first start and the repeat have every page but the news`() {
        val all = IntroStep.entries - IntroStep.UPDATED
        assertEquals(all, Introduction.steps(Intro.First, motionSensor = true, nothingCollected = true))
        assertEquals(all, Introduction.steps(Intro.Again, motionSensor = true, nothingCollected = true))
    }

    @Test fun `without a motion sensor or with something collected a page is missing`() {
        val steps = Introduction.steps(Intro.First, motionSensor = false, nothingCollected = false)
        assertEquals(IntroStep.entries - setOf(IntroStep.UPDATED, IntroStep.AUTO, IntroStep.IMPORT), steps)
    }

    @Test fun `an update has the news and only the pages that came later`() {
        fun steps(since: String) = Introduction.steps(Intro.Update(since), motionSensor = true, nothingCollected = true)
        assertEquals(listOf(IntroStep.UPDATED), steps("0.1.2"))
        assertEquals(listOf(IntroStep.UPDATED, IntroStep.UPDATES), steps("0.1.1"))
        assertEquals(listOf(IntroStep.UPDATED, IntroStep.UPDATES), steps("0.1.0"))
    }

    @Test fun `a page that is new opens even without news`() =
        assertEquals(Intro.Update("0.1.1"), Introduction.atStart(true, "0.1.1", "0.1.2") { emptyList() })

    @Test fun `the guide shows automatic recording only where the phone can do it`() {
        assertEquals(HowToStep.entries, Introduction.howTo(motionSensor = true, automatic = false))
        assertEquals(HowToStep.entries - HowToStep.AUTO, Introduction.howTo(motionSensor = false, automatic = false))
    }

    @Test fun `the guide does not lead to the switch of automatic recording while it is on`() =
        assertEquals(HowToStep.entries - HowToStep.AUTO, Introduction.howTo(motionSensor = true, automatic = true))
}
