// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

/**
 * What automatic recording did since the process began, for the page "Automatic recording". Only in memory: it is gone with the process
 * and never knows where. Times are those of the device clock. Every change gives a new log, so that a page sees it.
 */
class StandbyLog private constructor(
    private val events: List<Event>,
    /** When a recording last began by itself. */
    val lastStart: Long?,
) {
    constructor() : this(emptyList(), null)

    sealed interface Event {
        /** When it began, or happened the first time. */
        val from: Long

        /** When it ended, or happened the last time; null if it goes on. */
        val until: Long?
    }

    /** A recording began. [sign]: what told besides a movement that somebody leaves. */
    data class Started(override val from: Long, val sign: LeavingSign?) : Event {
        override val until get() = from
    }

    /** [count] searches with the same end, with nothing else between them. */
    data class Searched(override val from: Long, override val until: Long, val end: SearchEnd, val count: Int) : Event

    /** Nothing could begin. */
    data class NotReady(override val from: Long, override val until: Long?, val why: Readiness) : Event

    fun started(at: Long, sign: LeavingSign?) = StandbyLog(with(Started(at, sign)), at)

    fun searched(at: Long, end: SearchEnd): StandbyLog {
        val last = events.lastOrNull()
        if (last is Searched && last.end == end) return StandbyLog(events.dropLast(1) + last.copy(until = at, count = last.count + 1), lastStart)
        return StandbyLog(with(Searched(at, at, end, 1)), lastStart)
    }

    /** What a check found; null: automatic recording is off, so nothing is missing any more. */
    fun checked(at: Long, readiness: Readiness?): StandbyLog {
        val why = readiness.takeIf { it != Readiness.READY && it != Readiness.HELD }
        val open = events.lastOrNull { it is NotReady && it.until == null } as NotReady?
        if (open?.why == why) return this
        val closed = events.map { if (it === open) open.copy(until = at) else it }
        return StandbyLog(if (why == null) closed else (closed + NotReady(at, null, why)).takeLast(MAX), lastStart)
    }

    /** What happened or went on at [time] or later, the newest first. */
    fun since(time: Long): List<Event> = events.filter { event -> event.until.let { it == null || it >= time } }.reversed()

    private fun with(event: Event) = (events + event).takeLast(MAX)

    private companion object {
        const val MAX = 30
    }
}
