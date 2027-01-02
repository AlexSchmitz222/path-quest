// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import io.github.alexschmitz222.pathquest.core.AreaKeys
import io.github.alexschmitz222.pathquest.core.AreaState
import io.github.alexschmitz222.pathquest.core.District
import io.github.alexschmitz222.pathquest.core.Line
import io.github.alexschmitz222.pathquest.core.MapArea
import io.github.alexschmitz222.pathquest.core.MapDetail
import io.github.alexschmitz222.pathquest.core.MapFit
import io.github.alexschmitz222.pathquest.core.MapJson
import io.github.alexschmitz222.pathquest.core.MapLines
import io.github.alexschmitz222.pathquest.core.Overview
import io.github.alexschmitz222.pathquest.core.Progress
import io.github.alexschmitz222.pathquest.core.RoadFile
import io.github.alexschmitz222.pathquest.core.RoadKind
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.floor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.maplibre.compose.camera.CameraAnimation
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.camera.CameraUpdate
import org.maplibre.compose.map.MapState

/** Follows the camera and computes what the map shows, off the main thread. Use it on the main thread. */
class VisibleRoads(private val app: PathQuestApp) {
    var content by mutableStateOf(RoadMapContent())
        private set

    /** The district in the middle, if its roads are not loaded. */
    var withoutRoads by mutableStateOf<District?>(null)
        private set

    /** Whether the last computation with gaps found any; null while there is none. */
    var gapsFound by mutableStateOf<Boolean?>(null)
        private set

    /** What the map shows somewhere. */
    private data class View(val area: MapArea, val zoom: Double)

    /** Where [lead] moves the map. */
    private var goal by mutableStateOf<View?>(null)

    /** The camera and the settings at one moment. [view]: where the map stands or is led to; null while it moves otherwise. */
    private data class Now(val view: View?, val changes: Int, val kinds: Set<RoadKind>, val gaps: Boolean)

    /** What to compute: [area] is the visible part and a margin. */
    private data class Request(val area: MapArea, val level: Int, val changes: Int, val kinds: Set<RoadKind>, val gaps: Boolean)

    /** The collected lines of the districts seen so far, valid for [cachedFor]. */
    private val lines = ConcurrentHashMap<String, Set<Line>>()
    private var cachedFor: Pair<Int, Set<RoadKind>>? = null

    /** Runs until cancelled. */
    suspend fun follow(state: MapState, gaps: () -> Boolean): Unit = coroutineScope {
        // The districts first and on their own: they do not wait for any road.
        launch {
            snapshotFlow { Triple(app.overview, app.settings.kinds, app.settings.hardcore) }
                .collectLatest { (overview, kinds, hardcore) -> districts(overview, kinds, hardcore) }
        }
        launch {
            snapshotFlow { Triple(state.isCameraMoving, state.cameraPosition, app.changes) }
                .collectLatest { (moving, camera, _) ->
                    if (!moving) findUnloaded(camera.zoom, camera.center.latitude, camera.center.longitude)
                }
        }
        var last: Request? = null
        snapshotFlow {
            val bounds = state.viewport?.visibleBounds
            val still = bounds?.takeUnless { state.isCameraMoving }
                ?.let { View(MapArea.of(it.south, it.west, it.north, it.east), state.cameraPosition.zoom) }
            Now(goal ?: still, app.changes, app.settings.kinds, gaps())
        }
            .distinctUntilChanged()
            // A new request cancels the running one, so only what really asks for other lines becomes one.
            .mapNotNull { now -> next(now, last)?.also { last = it } }
            .collectLatest { roads(it) }
    }

    /**
     * Moves the map to [camera] and computes the roads there on the way. Or it would be empty from where the outlines of the
     * districts end until it stands still.
     */
    suspend fun lead(state: MapState, camera: CameraPosition, animation: CameraAnimation) {
        // Roads in sight stay until the map has left them.
        val free = state.cameraPosition.zoom < MapDetail.ROADS_FROM ||
            content.collected == MapJson.EMPTY && content.missing == MapJson.EMPTY
        val ahead = state.viewport?.size?.takeIf { free }?.let { size ->
            val (lat, lon) = camera.center.latitude to camera.center.longitude
            View(MapFit.area(lat, lon, camera.zoom, size.width.value.toDouble(), size.height.value.toDouble()), camera.zoom)
        }
        goal = ahead
        try {
            state.animateCamera(CameraUpdate(camera.center, zoom = camera.zoom, bearing = camera.bearing), animation)
        } finally {
            // Another movement may have begun already.
            if (goal === ahead) goal = null
        }
    }

    private fun next(now: Now, last: Request?): Request? {
        val (visible, zoom) = now.view ?: return null
        if (zoom < MapDetail.ROADS_FROM) return null
        val level = floor(zoom).toInt()
        val same = last != null && visible in last.area && level == last.level && now.changes == last.changes &&
            now.kinds == last.kinds && now.gaps == last.gaps
        return if (same) null else Request(visible.wider(MapLines.MARGIN), level, now.changes, now.kinds, now.gaps)
    }

    private suspend fun districts(overview: Overview?, kinds: Set<RoadKind>, hardcore: Boolean) {
        val json = withContext(Dispatchers.Default) {
            val areas = overview?.areas(AreaKeys::district)?.associateBy { it.area }.orEmpty()
            MapJson.districts(app.districts.all) { district ->
                when (areas[district.id]?.let { Progress.state(it, kinds, hardcore) }) {
                    AreaState.COMPLETE -> DISTRICT_COMPLETE
                    AreaState.STARTED -> DISTRICT_STARTED
                    AreaState.EMPTY, null -> DISTRICT_EMPTY
                }
            }
        }
        content = content.copy(districts = json)
    }

    private suspend fun findUnloaded(zoom: Double, lat: Double, lon: Double) {
        withoutRoads = if (zoom < MapDetail.MAJOR_STREETS.from) {
            null
        } else {
            app.read(null) { app.districts.near(lat, lon, 0.0).firstOrNull()?.takeUnless { app.library.has(it.id) } }
        }
    }

    /** First what was collected, then, close enough, what is missing: one district after the other, the middle first. */
    private suspend fun roads(request: Request) {
        gapsFound = null
        val area = request.area
        val lat = (area.south + area.north) / 2 / RoadFile.E5
        val lon = (area.west + area.east) / 2 / RoadFile.E5
        val detail = MapDetail.at(request.level.toDouble())
        val tolerance = MapLines.tolerance(request.level.toDouble(), lat)
        val key = request.changes to request.kinds
        if (cachedFor != key) {
            lines.clear()
            cachedFor = key
        }
        val stored = app.read(null) {
            val middle = app.districts.near(lat, lon, 0.0).firstOrNull()?.id
            app.districts.within(area).map { it.id }.sortedBy { it != middle }
                .associateWith { id -> lines.getOrPut(id) { app.book.lines(id).all } }
        } ?: return
        val collected = withContext(Dispatchers.Default) {
            MapJson.lines(MapLines.collected(stored.values.flatten(), area, tolerance))
        }
        if (detail < MapDetail.MAJOR_STREETS) {
            content = content.copy(collected = collected, missing = MapJson.EMPTY, gaps = MapJson.EMPTY)
            return
        }
        content = content.copy(collected = collected)

        val missing = ArrayList<List<Int>>()
        val gaps = ArrayList<List<Int>>()
        for ((id, own) in stored) {
            currentCoroutineContext().ensureActive()
            // Too many lines would slow the map down: leave out the districts further from the middle.
            if (missing.size > MapLines.MAX_LINES) break
            val found = app.read(null) {
                app.library.file(id)?.let { file ->
                    MapLines.missing(file, request.kinds, detail, area, tolerance) to
                        if (request.gaps) MapLines.gaps(file, file.piecesOf(own), area) else emptyList()
                }
            } ?: continue
            missing += found.first
            gaps += found.second
            show(missing, gaps)
        }
        // Also when no district had roads to show.
        show(missing, gaps)
        if (request.gaps) gapsFound = gaps.isNotEmpty()
    }

    private suspend fun show(missing: List<List<Int>>, gaps: List<List<Int>>) {
        val (missingJson, gapsJson) = withContext(Dispatchers.Default) { MapJson.lines(missing) to MapJson.lines(gaps) }
        content = content.copy(missing = missingJson, gaps = gapsJson)
    }
}
