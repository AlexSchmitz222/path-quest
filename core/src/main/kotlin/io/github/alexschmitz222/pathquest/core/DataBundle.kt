// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.math.max

/** All collected data in one text, to move it to another device. Waiting points are not part of it. */
object DataBundle {
    private const val FORMAT = "path-quest-data"
    private const val REGIONS = "regions"
    private const val TRACKS = "tracks"

    /** The [StorageException.file] of a problem with the imported text, and not with a stored file. */
    const val NAME = "export"

    /** Keeps a pending recording first, so that the last one is not missing. */
    fun export(store: DataStore, includeTracks: Boolean): String = synchronized(store.lock) {
        store.keepPending()
        Json.write(
            mapOf(
                "format" to FORMAT,
                "version" to UserDataJson.VERSION,
                "state" to UserDataJson.state(store.state()),
                REGIONS to store.regions().map { UserDataJson.region(store.region(it)) },
                TRACKS to if (includeTracks) store.tracks().map(UserDataJson::track) else emptyList(),
            ),
        )
    }

    /** How many tracks [text] holds, for the question whether to import them. Checks all of it and throws like [import]. */
    fun trackCount(text: String): Int {
        var count = 0
        read(text, {}, { count++ })
        return count
    }

    /**
     * Merges and never replaces, so that importing twice counts nothing twice. Tracks show where somebody was and when: they are
     * only stored with [includeTracks]. Throws [StorageException] or [JsonException];
     * then nothing changed, because everything is read before the first write. Read twice for that instead of held: all
     * districts and tracks together can be more than the memory of a phone.
     */
    fun import(store: DataStore, text: String, includeTracks: Boolean): Unit = synchronized(store.lock) {
        val state = read(text, { store.region(it.region) }, {})
        val local = store.state()

        // lastRecording stays: it numbers the recordings of this device.
        store.writeState(local.copy(totals = merge(local.totals, state.totals), stickers = local.stickers + state.stickers))
        read(
            text,
            { store.replaceRegion(merge(store.region(it.region), it)) },
            // A track that is already there wins.
            { if (includeTracks && !store.hasTrack(it.id)) store.saveTrack(it) },
        )
    }

    /** Passes on one district and one track after the other. */
    private fun read(text: String, region: (RegionData) -> Unit, track: (Track) -> Unit): State {
        // A foreign or newer file is refused as such, and not for what its lists hold.
        var problem: Exception? = null
        val map = UserDataJson.obj(
            Json.parse(text, setOf(REGIONS, TRACKS)) { list, value ->
                if (problem != null) return@parse
                try {
                    if (list == REGIONS) region(UserDataJson.readRegion(value, NAME)) else track(UserDataJson.readTrack(value, NAME))
                } catch (e: JsonException) {
                    problem = e
                } catch (e: StorageException) {
                    problem = e
                }
            },
        )
        if (map["format"] != FORMAT) throw JsonException("not a Path Quest export")
        UserDataJson.versioned(map, NAME)
        problem?.let { throw it }
        // Neither may be missing.
        UserDataJson.list(map[REGIONS])
        UserDataJson.list(map[TRACKS])
        return UserDataJson.readState(map["state"], NAME)
    }

    private fun merge(own: RegionData, other: RegionData): RegionData {
        val done = own.done.toMutableMap()
        for ((municipality, sum) in other.done) {
            val present = done[municipality]
            if (present == null || sum.meters > present.meters) done[municipality] = sum
        }
        return RegionData(own.region, own.lines + other.lines, done)
    }

    /** The larger value of each field: both sides may contain the same recordings. */
    private fun merge(own: Totals, other: Totals): Totals {
        val ownDay = own.lastActiveDay ?: Long.MIN_VALUE
        val otherDay = other.lastActiveDay ?: Long.MIN_VALUE
        return Totals(
            recordings = max(own.recordings, other.recordings),
            meters = max(own.meters, other.meters),
            longestMeters = max(own.longestMeters, other.longestMeters),
            activeDays = max(own.activeDays, other.activeDays),
            streak = when {
                ownDay > otherDay -> own.streak
                ownDay < otherDay -> other.streak
                else -> max(own.streak, other.streak)
            },
            bestStreak = max(own.bestStreak, other.bestStreak),
            lastActiveDay = listOfNotNull(own.lastActiveDay, other.lastActiveDay).maxOrNull(),
            night = own.night || other.night,
            border = own.border || other.border,
        )
    }
}
