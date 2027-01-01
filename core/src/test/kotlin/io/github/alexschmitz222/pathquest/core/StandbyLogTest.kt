// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

class StandbyLogTest {
    private val empty = StandbyLog()

    private fun StandbyLog.all() = since(Long.MIN_VALUE)

    @Test
    fun equalSearchesInARowAreOneEntry() {
        val log = empty.searched(10, SearchEnd.NOT_TRAVELLING).searched(20, SearchEnd.NOT_TRAVELLING).searched(30, SearchEnd.NO_RECEPTION)
            .searched(40, SearchEnd.NOT_TRAVELLING)
        assertEquals(
            listOf(
                StandbyLog.Searched(40, 40, SearchEnd.NOT_TRAVELLING, 1),
                StandbyLog.Searched(30, 30, SearchEnd.NO_RECEPTION, 1),
                StandbyLog.Searched(10, 20, SearchEnd.NOT_TRAVELLING, 2),
            ),
            log.all(),
        )
        assertNull(log.lastStart)
    }

    @Test
    fun aStartSeparatesSearchesAndIsRemembered() {
        val log = empty.searched(10, SearchEnd.NOT_TRAVELLING).started(20, LeavingSign.AUDIO).searched(30, SearchEnd.NOT_TRAVELLING)
        assertEquals(listOf(30L, 20L, 10L), log.all().map { it.from })
        assertEquals(StandbyLog.Started(20, LeavingSign.AUDIO), log.all()[1])
        assertEquals(20, log.lastStart)
    }

    @Test
    fun aProblemLastsUntilTheNextGoodCheck() {
        val off = empty.checked(10, Readiness.LOCATION_OFF)
        assertEquals(listOf<StandbyLog.Event>(StandbyLog.NotReady(10, null, Readiness.LOCATION_OFF)), off.all())
        assertSame(off, off.checked(20, Readiness.LOCATION_OFF))
        // A search may end in between: the problem goes on in its own entry.
        val good = off.searched(25, SearchEnd.NO_RECEPTION).checked(30, Readiness.HELD)
        assertEquals(StandbyLog.NotReady(10, 30, Readiness.LOCATION_OFF), good.all().last())
        assertSame(good, good.checked(40, Readiness.READY))
    }

    @Test
    fun anotherProblemEndsTheFirst() {
        val log = empty.checked(10, Readiness.LOCATION_OFF).checked(20, Readiness.NOT_ALLOWED)
        assertEquals(
            listOf<StandbyLog.Event>(
                StandbyLog.NotReady(20, null, Readiness.NOT_ALLOWED), StandbyLog.NotReady(10, 20, Readiness.LOCATION_OFF),
            ),
            log.all(),
        )
        // Switched off: nothing is missing any more.
        assertEquals(30, log.checked(30, null).all().first().until)
    }

    @Test
    fun aDayShowsWhatReachesIntoIt() {
        val log = empty.searched(10, SearchEnd.NOT_TRAVELLING).started(20, null).checked(30, Readiness.LOCATION_OFF)
            .checked(110, Readiness.READY).checked(120, Readiness.NOT_ALLOWED)
        assertEquals(listOf(120L, 30L), log.since(100).map { it.from })
        assertEquals(listOf(120L), log.since(1000).map { it.from })
    }

    @Test
    fun onlyTheNewestAreKept() {
        var log = empty.started(1, null)
        for (i in 2L..50L) log = log.searched(i, if (i % 2 == 0L) SearchEnd.NO_RECEPTION else SearchEnd.NOT_TRAVELLING)
        assertEquals(30, log.all().size)
        assertEquals(50, log.all().first().from)
        // The notification still says it.
        assertEquals(1, log.lastStart)
    }
}
