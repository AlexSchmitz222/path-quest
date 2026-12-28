// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest.core

import kotlin.math.max

/** All collected data in one text, to move it to another device. Waiting points are not part of it. */
object DataBundle {
    private const val FORMAT = "path-quest-data"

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
                "regions" to store.regions().map { UserDataJson.region(store.region(it)) },
                "tracks" to if (includeTracks) store.tracks().map(UserDataJson::track) else emptyList(),
            ),
        )
    }

    /**
     * Merges and never replaces, so that importing twice counts nothing twice. Throws [StorageException] or [JsonException];
     * then nothing changed, because everything is read before the first write.
     */
    fun import(store: DataStore, text: String): Unit = synchronized(store.lock) {
        val map = UserDataJson.obj(Json.parse(text))
        if (map["format"] != FORMAT) throw JsonException("not a Path Quest export")
        UserDataJson.versioned(map, NAME)
        val state = UserDataJson.readState(map["state"], NAME)
        val regions = UserDataJson.list(map["regions"]).map { UserDataJson.readRegion(it, NAME) }
        val tracks = UserDataJson.list(map["tracks"]).map { UserDataJson.readTrack(it, NAME) }

        val local = store.state()
        val merged = mutableMapOf<String, RegionData>()
        for (region in regions) {
            val own = merged[region.region] ?: store.region(region.region)
            merged[region.region] = merge(own, region)
        }

        // lastRecording stays: it numbers the recordings of this device.
        store.writeState(local.copy(totals = merge(local.totals, state.totals), stickers = local.stickers + state.stickers))
        merged.values.forEach(store::replaceRegion)
        // A track that is already there wins.
        tracks.filterNot { store.hasTrack(it.id) }.distinctBy { it.id }.forEach(store::saveTrack)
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
