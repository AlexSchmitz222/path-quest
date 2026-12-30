// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.math.abs

/** What a change brought. [meters]: road that was not collected before. [rank]: the new rank, if it rose. */
data class Gain(
    val meters: Double = 0.0, val streets: Int = 0, val districts: List<String> = emptyList(),
    val stickers: List<Sticker> = emptyList(), val rank: Int? = null, val recordings: Int = 0,
) {
    val empty: Boolean
        get() = meters <= 0 && streets == 0 && districts.isEmpty() && stickers.isEmpty() && rank == null && recordings == 0

    /** Both together, [other] being the later one. */
    operator fun plus(other: Gain) = Gain(
        meters + other.meters, streets + other.streets, districts + other.districts, stickers + other.stickers,
        other.rank ?: rank, recordings + other.recordings,
    )
}

/** [meters]: length of the track after filtering. [waiting]: districts whose road data is missing. */
data class TrackImport(val gain: Gain, val meters: Double, val waiting: Set<String>, val outside: Boolean)

/** The numbers of all pages, read at once. Only the kinds the user collects are in them. */
class Overview(
    val done: Map<String, AreaSum>,
    /** Null without an index. */
    val total: Map<String, AreaSum>?,
    val names: Map<String, String>, val totals: Totals, val stickers: Set<String>,
) {
    val meters: Double = done.values.sumOf { it.meters }
    val rank: Int get() = Ranks.of(meters)

    /** [Progress.areas], only of the municipalities that are [within]; `{ it }` gives the municipalities themselves. */
    fun areas(areaOf: (String) -> String, within: (String) -> Boolean = { true }): List<AreaProgress> =
        Progress.areas(done.filterKeys(within), total?.filterKeys(within), areaOf)
}

/** Collected and pending lines of one district, only of the kinds the user collects. */
class RegionLines(val stored: Set<Line>, val pending: Set<Line>) {
    val all: Set<Line> get() = stored + pending
}

/**
 * The only way the app changes what was collected, so that numbers, stickers and rank always follow. The last recording counts in
 * all of them as soon as it has ended, although it is stored apart until it can no longer be discarded. Every call may read files:
 * never on the main thread. [changed] is called after every change and must only pass the news on.
 */
class RoadBook(
    private val store: DataStore, private val districts: Districts, private val library: RoadLibrary,
    private val kinds: () -> Set<RoadKind>, private val hardcore: () -> Boolean, private val changed: () -> Unit,
) {
    /** What [remove] took away, for [undo]. [pending]: from the pending recording with the number [recording]. */
    class Removed internal constructor(
        internal val region: String, internal val stored: Set<Line>, internal val pending: Set<Line>, internal val recording: Long?,
    )

    /**
     * What only the latest [mark] collected, for [undo]. [lines] shrinks when something else collects one of them too, such as a
     * recording that ends meanwhile: undoing must not take that away.
     */
    class Marked internal constructor(val gain: Gain, internal val region: String, internal val lines: MutableSet<Line>)

    /** What is needed of a district without reading it again: its stored numbers and the length of its lines per kind. */
    private class Numbers(val done: Map<String, AreaSum>, val meters: Map<RoadKind, Double>)

    /** The [numbers] of a district together with the [lines] of the last recording. */
    private class Joined(val lines: Set<Line>, val numbers: Numbers)

    /** [meters] of the collected lines and [done] per municipality, both only of the chosen kinds. */
    private class Snapshot(val meters: Double, val done: Map<String, AreaSum>, val totals: Totals)

    /** Guarded by the lock of the store, under which it also says what was written. */
    private val remembered = HashMap<String, Numbers>()

    /** Guarded like [remembered]. */
    private val joined = HashMap<String, Joined>()

    /** Guarded like [remembered]. */
    private var marked: Marked? = null

    init {
        // Also writes that do not come through this class, such as an export that keeps the pending recording.
        store.regionWritten = {
            remembered.remove(it)
            joined.remove(it)
        }
        store.linesAdded = { region, lines -> marked?.let { if (it.region == region) it.lines -= lines } }
    }

    /** At every start and after every recording: deadlines, then [settle]. Tells once what the last recording brought. */
    @Synchronized
    fun open(nowMillis: Long, today: Long): Gain = change {
        val before = snapshot(told())
        store.applyDeadlines(nowMillis, today)
        collectWaiting()
        award(before, store.pending())
    }

    @Synchronized
    fun overview(): Overview {
        val last = store.pending()
        val now = snapshot(last)
        val index = library.index
        return Overview(
            now.done, totals(index), index?.municipalities?.mapValues { it.value.name }.orEmpty(), now.totals,
            // Also those of a recording that nobody was told about yet: the widget must not name one of them as the next goal.
            earned(now, stickers(last)),
        )
    }

    /** With stored or pending lines. */
    @Synchronized
    fun regions(): Set<String> {
        val kinds = kinds()
        val stored = store.regions().filter { region -> numbers(region).meters.keys.any { it in kinds } }
        val pending = store.pending()?.lines.orEmpty().filterValues { lines -> lines.any { it.kind in kinds } }
        return stored.toSet() + pending.keys
    }

    @Synchronized
    fun lines(region: String): RegionLines {
        val kinds = kinds()
        fun Set<Line>.chosen() = filterTo(HashSet()) { it.kind in kinds }
        return RegionLines(store.region(region).lines.chosen(), store.pending()?.lines?.get(region).orEmpty().chosen())
    }

    /** What the last recording brought; null without one that can be discarded. */
    @Synchronized
    fun last(): Gain? {
        val last = store.pending() ?: return null
        return gain(snapshot(null), snapshot(last), stickers(null))
    }

    /** The last recording can no longer be discarded. Returns what it brought if [open] has not told that yet. */
    @Synchronized
    fun keep(): Gain {
        val pending = store.pending() ?: return Gain()
        return change {
            val before = snapshot(told())
            store.keepPending()
            recountOutdated(pending.lines.keys)
            award(before)
        }
    }

    /** As if the last recording had never been, also its stickers. */
    @Synchronized
    fun discard() {
        if (store.pending() != null) change { store.discardPending() }
    }

    /** Imported lines, per district. */
    @Synchronized
    fun add(lines: Map<String, Set<Line>>): Gain = change {
        val before = snapshot(told())
        for ((region, added) in lines) {
            store.addLines(region, added)
            recount(region)
        }
        award(before)
    }

    /** A road that the user marked by hand. */
    @Synchronized
    fun mark(region: String, lines: Set<Line>): Marked = synchronized(store.lock) {
        val missing = lines - store.region(region).lines
        val gain = add(mapOf(region to lines))
        Marked(gain, region, missing.toMutableSet()).also { marked = it }
    }

    /** Stickers stay. So does what the pending recording collected. */
    @Synchronized
    fun undo(marked: Marked): Unit = change {
        synchronized(store.lock) {
            val data = store.region(marked.region)
            save(data, count(data.copy(lines = data.lines - marked.lines)))
        }
    }

    /**
     * Collects the roads of an imported track. Totals, streak and active days stay as they are: a second import of the same
     * file would count twice. Not locked while matching, which takes long for a long track; [add] and [wait] are.
     */
    fun importTrack(segments: List<Segment>, movement: Movement, today: Long): TrackImport {
        val clean = Tracks.clean(segments, movement)
        val collector = Collector(districts, movement, kinds(), library)
        val found = clean.map(collector::collect).fold(Found(), Found::plus)
        val gain = if (found.lines.isEmpty()) Gain() else add(found.lines)
        // The first time there is, or a waiting part could keep the time of day.
        val start = clean.firstNotNullOfOrNull { segment -> segment.firstNotNullOfOrNull { it.millis } } ?: 0
        wait(0, movement, today, start, found.waiting)
        return TrackImport(gain, Tracks.length(clean), found.waiting.keys, found.outside)
    }

    /** Stickers stay. */
    @Synchronized
    fun remove(region: String, lines: Set<Line>): Removed = change {
        val pending = store.pending()
        val removed = Removed(
            region,
            store.region(region).lines.intersect(lines),
            pending?.lines?.get(region).orEmpty().intersect(lines),
            pending?.recording,
        )
        store.removeLines(region, lines)
        recount(region)
        removed
    }

    /** What belonged to a recording follows it: still pending, kept meanwhile, or discarded and gone. */
    @Synchronized
    fun undo(removed: Removed): Unit = change {
        synchronized(store.lock) {
            store.addLines(removed.region, removed.stored)
            if (removed.recording != null && removed.pending.isNotEmpty()) {
                if (store.pending()?.recording == removed.recording) {
                    store.addPending(mapOf(removed.region to removed.pending))
                } else if (store.state().lastRecording >= removed.recording) {
                    store.addLines(removed.region, removed.pending)
                }
            }
            recount(removed.region)
        }
    }

    @Synchronized
    fun removeKind(kind: RoadKind): Unit = change { store.removeKind(kind) }

    /** Keeps points of a recording for districts without road data. [recording] 0: imported. [movement]: see [Waiting]. */
    @Synchronized
    fun wait(recording: Long, movement: Movement?, epochDay: Long, startMillis: Long, parts: Map<String, List<Segment>>) {
        if (parts.isNotEmpty()) change { store(recording, movement, epochDay, startMillis, parts) }
    }

    /** Districts whose road data is missing: waiting points or outdated numbers need it. */
    @Synchronized
    fun needed(): Set<String> =
        (store.waiting().map { it.region } + numbers(store.pending()).filterValues(::outdated).keys).filterTo(HashSet(), ::missing)

    /** None that this version of the app does not know: there is nothing to load for it, and the failure would stop all others. */
    private fun missing(district: String) = districts.of(district) != null && !library.has(district)

    /** Districts with collected roads whose road data is missing, as on a new device or after an import; without those [needed]. */
    @Synchronized
    fun unloaded(): Set<String> = regions().filterTo(HashSet(), ::missing) - needed()

    /** Matches and counts whatever can be by now. */
    @Synchronized
    fun settle(): Gain = change {
        val before = snapshot(told())
        collectWaiting()
        award(before)
    }

    /** For [RoadLibrary.load]: new road data of a district is about to take the place of the old. */
    @Synchronized
    fun replace(before: RoadFile?, after: RoadFile) {
        val region = after.district
        val data = store.region(region)
        val last = store.pending()?.lines?.get(region).orEmpty()
        if (data.lines.isEmpty() && last.isEmpty()) return
        change {
            val moved = count(data, after, before)
            save(data, moved)
            if (last.isNotEmpty()) {
                val lines = count(RegionData(region, last, emptyMap()), after, before).lines
                val done = count(moved.copy(lines = moved.lines + lines), after).done
                store.changePending { it.copy(lines = it.lines + (region to lines), done = it.done + (region to done)) }
                synchronized(store.lock) { joined.remove(region) }
            }
        }
    }

    /** [DataBundle.export] after [keep], so that the last recording is counted in it. What it brought is not told. */
    @Synchronized
    fun export(includeTracks: Boolean): String {
        keep()
        return DataBundle.export(store, includeTracks)
    }

    /** [DataBundle.import]; same exceptions. */
    @Synchronized
    fun import(text: String, includeTracks: Boolean): Gain = change {
        val before = snapshot(told())
        DataBundle.import(store, text, includeTracks)
        // Lines and numbers of another device may come from other road data.
        store.regions().forEach(::recount)
        award(before)
    }

    private fun <T> change(block: () -> T): T = try {
        block()
    } finally {
        changed()
    }

    private fun collectWaiting() {
        val collectors = Collectors(districts, kinds(), library)
        // What belongs to a recording that is not finished waits for it, or "discard" could not take it back.
        val open = store.openNumber()
        // In the order of the journey: how somebody travelled before helps to tell the movement of the next part.
        val parts = store.waiting().sortedWith(
            compareBy({ it.recording }, { it.region }, { it.id.substringAfterLast('-').toIntOrNull() }),
        )
        val last = HashMap<Pair<Long, String>, Leg>()
        for (part in parts) {
            if (part.recording == open || !library.has(part.region)) continue
            val journey = part.recording to part.region
            val legs = match(part, last[journey], collectors)
            legs.lastOrNull()?.let { last[journey] = it.first }
            val found = legs.map { it.second }.fold(Found(), Found::plus)
            // Its file turned out to be unreadable.
            if (part.region in found.waiting) continue
            if (part.recording != 0L && part.recording == store.pending()?.recording) {
                store.addPending(found.lines)
            } else {
                found.lines.forEach { (region, lines) -> store.addLines(region, lines) }
            }
            for ((leg, rest) in legs) store(part.recording, leg.movement.takeIf { leg.known }, part.epochDay, 0, rest.waiting)
            // Last, so that a crash loses nothing; collecting twice does no harm.
            store.removeWaiting(part.id)
        }
        recountOutdated(store.regions())
    }

    /** What was found for each leg of a part that waited. [before]: the last leg of the part before it. */
    private fun match(part: Waiting, before: Leg?, collectors: Collectors): List<Pair<Leg, Found>> {
        if (part.movement != null) {
            return listOf(Leg(part.movement, true, emptyList()) to collectors.of(part.movement).collectWaiting(part))
        }
        val guess = MovementGuess(collectors)
        val legs = ArrayList<Leg>()
        for (segment in part.track()) legs += guess.late(segment, legs.lastOrNull() ?: before)
        return legs.map { it to collectors.of(it.movement).collectWaiting(it.segments) }
    }

    private fun store(
        recording: Long, movement: Movement?, epochDay: Long, startMillis: Long, parts: Map<String, List<Segment>>,
    ) {
        if (parts.isEmpty()) return
        val used = store.waitingIds().toHashSet()
        for ((region, segments) in parts) {
            val id = generateSequence(1) { it + 1 }.map { "$recording-$region-$it" }.first { used.add(it) }
            val points = segments.map { it.toWaiting(movement, startMillis) }
            store.addWaiting(Waiting(id, recording, region, movement, epochDay, points))
        }
    }

    /**
     * The district as it should be stored: its numbers from the road file, and its lines matched again if the file does not
     * have all of them. Unchanged without the file.
     */
    private fun count(data: RegionData): RegionData {
        if (data.lines.isEmpty()) return data.copy(done = emptyMap())
        return library.file(data.region)?.let { count(data, it) } ?: data
    }

    private fun count(data: RegionData, file: RoadFile, before: RoadFile? = null): RegionData {
        var pieces = file.piecesOf(data.lines)
        var lines = data.lines
        if (!pieces.mapTo(HashSet(), file::line).containsAll(lines)) {
            pieces = Relocation.find(file, lines, before)
            lines = pieces.mapTo(HashSet(), file::line)
        }
        return RegionData(data.region, lines, Progress.done(file.countedPieces(), pieces))
    }

    private fun recount(region: String) {
        val data = store.region(region)
        save(data, count(data))
    }

    /** Only those whose road data is there. */
    private fun recountOutdated(regions: Collection<String>) =
        regions.filter { outdated(numbers(it)) && library.has(it) }.forEach(::recount)

    private fun save(before: RegionData, after: RegionData) {
        if (after.lines == before.lines) store.setDone(after.region, after.done) else store.replaceRegion(after)
    }

    private fun numbers(region: String): Numbers = synchronized(store.lock) {
        remembered.getOrPut(region) { numbers(store.region(region)) }
    }

    private fun numbers(data: RegionData) = Numbers(
        data.done, data.lines.groupBy { it.kind }.mapValues { (_, lines) -> lines.sumOf { it.meters() } },
    )

    /** Together with the lines of the [last] recording. */
    private fun numbers(region: String, last: Pending?): Numbers = synchronized(store.lock) {
        val lines = last?.lines?.get(region).orEmpty()
        if (lines.isEmpty()) return numbers(region)
        joined[region]?.let { if (it.lines == lines) return it.numbers }
        val data = store.region(region)
        val all = data.copy(lines = data.lines + lines)
        val numbers = if (all.lines == data.lines) {
            numbers(region) // The way to work brings nothing new.
        } else {
            // Counted anew only if it has to be: reading the road file takes long.
            numbers(all.copy(done = last?.done?.get(region).orEmpty())).takeUnless(::outdated) ?: numbers(count(all))
        }
        joined[region] = Joined(lines, numbers)
        return numbers
    }

    /** Of every district with lines, together with those of the [last] recording. */
    private fun numbers(last: Pending?): Map<String, Numbers> =
        (store.regions().toSet() + last?.lines?.keys.orEmpty()).associateWith { numbers(it, last) }

    /** Whether the [numbers] no longer fit the lines, because lines changed while the road file was not there. */
    private fun outdated(numbers: Numbers): Boolean = RoadKind.entries.any { kind ->
        val lines = numbers.meters[kind] ?: 0.0
        abs(lines - numbers.done.values.sumOf { it.meters(kind) }) > SLACK_METERS + SLACK_SHARE * lines
    }

    /** What is collected, together with the [last] recording. */
    private fun snapshot(last: Pending?): Snapshot {
        val state = store.state()
        val kinds = kinds()
        var meters = 0.0
        val done = HashMap<String, AreaSum>()
        for (numbers in numbers(last).values) {
            meters += kinds.sumOf { numbers.meters[it] ?: 0.0 }
            for ((municipality, sum) in numbers.done) {
                val chosen = sum.only(kinds)
                if (chosen.meters > 0) done[municipality] = chosen
            }
        }
        // After a crash in [DataStore.keepPending] the totals can have it already.
        val totals = if (last != null && last.recording > state.lastRecording) state.totals.plus(last.summary) else state.totals
        return Snapshot(meters, done, totals)
    }

    /** The last recording once [open] has told what it brought; until then nothing else may tell it as its own gain. */
    private fun told(): Pending? = store.pending()?.takeIf { it.stickers != null }

    /** Those the user has, together with those that came with the [last] recording. */
    private fun stickers(last: Pending?): Set<String> = store.state().stickers + last?.stickers.orEmpty()

    /** Everything reached [now], together with those the user [had]. */
    private fun earned(now: Snapshot, had: Set<String>): Set<String> =
        Stickers.earned(now.totals, Progress.areas(now.done, totals(library.index)) { it }, had)

    private fun totals(index: RoadIndex?): Map<String, AreaSum>? {
        val kinds = kinds()
        return index?.municipalities?.mapValues { it.value.total.only(kinds) }
    }

    /** [had]: the stickers that are not new. */
    private fun gain(before: Snapshot, after: Snapshot, had: Set<String>): Gain {
        val total = totals(library.index)
        val kinds = kinds()
        val hardcore = hardcore()
        fun complete(snapshot: Snapshot) = Progress.areas(snapshot.done, total, AreaKeys::district)
            .filter { Progress.state(it, kinds, hardcore) == AreaState.COMPLETE }
            .map { it.area }
        fun streets(snapshot: Snapshot) = snapshot.done.values.sumOf { it.streets }
        fun rank(snapshot: Snapshot) = Ranks.of(snapshot.done.values.sumOf { it.meters })
        val earned = earned(after, had)
        return Gain(
            meters = maxOf(0.0, after.meters - before.meters),
            streets = maxOf(0, streets(after) - streets(before)),
            districts = complete(after) - complete(before).toSet(),
            stickers = Stickers.all.filter { it.id in earned && it.id !in had },
            rank = rank(after).takeIf { it > rank(before) },
            recordings = maxOf(0, after.totals.recordings - before.totals.recordings),
        )
    }

    /** The gain since [before], with the [last] recording. Stickers that are only earned with it are stored with it, to go with it. */
    private fun award(before: Snapshot, last: Pending? = told()): Gain {
        val gain = gain(before, snapshot(last), stickers(last))
        if (last != null) {
            val done = last.lines.keys.associateWith { numbers(it, last).done }
            store.changePending { it.copy(stickers = it.stickers.orEmpty() + gain.stickers.map(Sticker::id), done = done) }
        }
        store.addStickers(earned(snapshot(null), emptySet()))
        return gain
    }

    private companion object {
        const val SLACK_METERS = 1.0
        const val SLACK_SHARE = 0.000_001
    }
}
