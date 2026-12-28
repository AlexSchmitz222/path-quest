// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.location.Location
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.alexschmitz222.pathquest.core.District
import io.github.alexschmitz222.pathquest.core.MapDetail
import io.github.alexschmitz222.pathquest.core.MapJson
import io.github.alexschmitz222.pathquest.core.MapTarget
import io.github.alexschmitz222.pathquest.core.RoadFile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.camera.CameraUpdate
import org.maplibre.compose.map.MapState
import org.maplibre.spatialk.geojson.BoundingBox
import org.maplibre.spatialk.geojson.Position

private const val POSITION_SECONDS = 5
private const val POSITION_ZOOM = 15.0
private const val TARGET_MARGIN = 0.1

/** The start page: the map with what was collected and what is missing. [home]: show all of Germany again. */
@Composable
fun MapPage(open: (Page) -> Unit, home: Flow<Unit>) {
    val context = LocalContext.current
    val app = context.app
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    fun hint(text: Int) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(resources.getString(text))
        }
    }

    // Latitude, longitude, zoom: kept while another page is open, never stored.
    val camera = rememberSaveable { doubleArrayOf(GERMANY.center.latitude, GERMANY.center.longitude, GERMANY.zoom) }
    val roads = remember { VisibleRoads(app) }
    var showGaps by rememberSaveable { mutableStateOf(false) }
    var tappedDistrict by remember { mutableStateOf<District?>(null) }
    var tappedRoad by remember { mutableStateOf<TappedRoad?>(null) }
    var dismissed by remember { mutableStateOf<String?>(null) }
    var locating by remember { mutableStateOf(false) }
    var position by remember { mutableStateOf<Location?>(null) }
    // Null: no dialog; else whether it is about the receiver being off.
    var dialog by remember { mutableStateOf<Boolean?>(null) }

    val online = app.settings.onlineMap
    val content = roads.content.copy(
        selected = tappedRoad?.json ?: MapJson.EMPTY,
        position = position?.let { MapJson.point(it.latitude, it.longitude) } ?: MapJson.EMPTY,
    )
    val state = rememberRoadMapState(
        content, online,
        start = remember { CameraPosition(center = Position(camera[1], camera[0]), zoom = camera[2]) },
    ) { id ->
        tappedRoad = null
        tappedDistrict = app.districts.of(id)
    }
    LaunchedEffect(state) { roads.follow(state) { showGaps } }
    LaunchedEffect(state) {
        snapshotFlow { state.cameraPosition }.collect {
            camera[0] = it.center.latitude
            camera[1] = it.center.longitude
            camera[2] = it.zoom
        }
    }
    val target = app.mapTarget
    LaunchedEffect(state, target) {
        if (target != null) {
            view(state, target)
            app.mapTarget = null
        }
    }
    LaunchedEffect(state, home) {
        // In a coroutine of its own: a finger on the map ends the movement, and the next tap must work all the same.
        home.collect { scope.launch { state.animateCamera(CameraUpdate(GERMANY.center, zoom = GERMANY.zoom, bearing = GERMANY.bearing)) } }
    }
    // What the card says about a road is no longer true after a change.
    LaunchedEffect(app.changes) { tappedRoad = null }
    LaunchedEffect(showGaps) {
        if (showGaps && state.cameraPosition.zoom >= MapDetail.MAJOR_STREETS.from) {
            if (!snapshotFlow { roads.gapsFound }.filterNotNull().first()) hint(R.string.map_gaps_none)
        }
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(locating) {
        if (!locating) return@LaunchedEffect
        var first = true
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            context.positions(POSITION_SECONDS).collect {
                position = it
                if (first) {
                    first = false
                    state.animateCamera(
                        CameraUpdate(Position(it.longitude, it.latitude), zoom = maxOf(state.cameraPosition.zoom, POSITION_ZOOM)),
                    )
                }
            }
        }
    }
    fun locate() {
        if (context.receiverOn()) locating = true else dialog = true
    }
    val ask = rememberLocationRequest { if (it == LocationAccess.PRECISE) locate() else dialog = false }

    fun tap(place: Position) {
        val zoom = state.cameraPosition.zoom
        tappedDistrict = null
        tappedRoad = null
        if (zoom < MapDetail.ROADS_FROM) return
        if (zoom < MapDetail.MAJOR_STREETS.from) return hint(R.string.map_zoom_in)
        scope.launch { tappedRoad = app.read(null) { app.roadAt(place.latitude, place.longitude, zoom) } }
    }

    fun remove(road: TappedRoad) {
        tappedRoad = null
        scope.launch {
            val removed = app.read(null) { app.book.remove(road.district, road.lines) } ?: return@launch
            snackbar.currentSnackbarData?.dismiss()
            val answer = snackbar.showSnackbar(
                resources.getString(R.string.road_removed), resources.getString(R.string.undo), duration = SnackbarDuration.Long,
            )
            if (answer == SnackbarResult.ActionPerformed) app.read(Unit) { app.book.undo(removed) }
        }
    }

    // One card at a time: what was tapped comes before the hint about missing roads.
    val road = tappedRoad
    val district = tappedDistrict
    val unloaded = roads.withoutRoads?.takeIf { it.id != dismissed }
    val update = app.availableUpdate
    val card: (@Composable () -> Unit)? = when {
        road != null -> { { RoadCard(road, { remove(road) }) { tappedRoad = null } } }
        district != null -> { {
            DistrictCard(
                district,
                onView = {
                    tappedDistrict = null
                    scope.launch { view(state, district) }
                },
            ) { tappedDistrict = null }
        } }
        unloaded != null -> { { NoRoadsCard(unloaded) { dismissed = unloaded.id } } }
        update != null -> { { UpdateCard(update) { app.availableUpdate = null } } }
        else -> null
    }
    BackHandler(card != null) {
        if (road != null || district != null) {
            tappedRoad = null
            tappedDistrict = null
        } else if (unloaded != null) {
            dismissed = unloaded.id
        } else {
            app.availableUpdate = null
        }
    }
    // Kept, so that the card can fold away after what it showed is gone.
    val lastCard = remember { arrayOfNulls<@Composable () -> Unit>(1) }
    if (card != null) lastCard[0] = card
    val shownCard = card ?: lastCard[0]

    val description = stringResource(R.string.map_description)
    Box(Modifier.fillMaxSize()) {
        RoadMap(state, Modifier.semantics { contentDescription = description }, ::tap)
        MapOverlay(
            tools = {
                ToolButton(R.drawable.ic_cog, stringResource(R.string.page_settings), { open(Page.SETTINGS) })
                ToolButton(R.drawable.ic_download, stringResource(R.string.page_regions), { open(Page.REGIONS) })
                ToolButton(
                    R.drawable.ic_crosshairs_gps, stringResource(R.string.map_my_position),
                    {
                        when {
                            locating -> {
                                locating = false
                                position = null
                            }
                            context.locationAccess() == LocationAccess.PRECISE -> locate()
                            else -> ask()
                        }
                    },
                    active = locating,
                )
                ToolButton(
                    R.drawable.ic_vector_line, stringResource(R.string.map_gaps),
                    {
                        showGaps = !showGaps
                        if (showGaps && state.cameraPosition.zoom < MapDetail.MAJOR_STREETS.from) hint(R.string.map_zoom_in)
                    },
                    active = showGaps,
                )
            },
            notes = {
                SnackbarHost(snackbar)
                MapAttribution(online)
                Box(Modifier.weight(1f, fill = false).fillMaxWidth()) {
                    Reveal(card != null, Modifier.pageWidth()) { shownCard?.invoke() }
                }
            },
        )
    }
    dialog?.let { off -> LocationDialog(off) { dialog = null } }
}

/**
 * [tools] at the top right, [notes] at the bottom. Never one over the other: a tall card (large font) scrolls instead of covering
 * the tools. Where the map is wider than high (turned, split screen) they stand side by side, or below the tools nothing would be
 * left for a card.
 */
@Composable
private fun MapOverlay(tools: @Composable () -> Unit, notes: @Composable ColumnScope.() -> Unit) {
    val toolColumn: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) { tools() }
    }
    val noteColumn: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier.padding(Spacing.small), verticalArrangement = Arrangement.spacedBy(Spacing.small, Alignment.Bottom), content = notes)
    }
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        if (maxWidth > maxHeight) Row {
            noteColumn(Modifier.weight(1f).fillMaxHeight())
            toolColumn(Modifier)
        } else Column {
            toolColumn(Modifier.align(Alignment.End))
            noteColumn(Modifier.weight(1f).fillMaxWidth())
        }
    }
}

/** Moves the map to a district, close enough to see roads. */
private suspend fun view(state: MapState, district: District) {
    val outer = district.polygons.map { it.first() }
    state.animateCameraToBounds(
        BoundingBox(
            Position(outer.minOf { it.lon.min() }, outer.minOf { it.lat.min() }),
            Position(outer.maxOf { it.lon.max() }, outer.maxOf { it.lat.max() }),
        ),
    )
    if (state.cameraPosition.zoom < MapDetail.ROADS_FROM) state.animateCamera(CameraUpdate(zoom = MapDetail.ROADS_FROM.toDouble()))
}

/**
 * Moves the map to [target], close enough to see its roads, but not closer than to the own position. If the screen cannot show
 * all of it that way, a road is in the middle: the middle of a round trip has none.
 */
private suspend fun view(state: MapState, target: MapTarget) {
    val wide = target.area.wider(TARGET_MARGIN)
    state.animateCameraToBounds(
        BoundingBox(
            Position(wide.west / RoadFile.E5, wide.south / RoadFile.E5),
            Position(wide.east / RoadFile.E5, wide.north / RoadFile.E5),
        ),
    )
    val zoom = state.cameraPosition.zoom
    val closest = MapDetail.ROADS_FROM.toDouble()
    if (zoom < closest) {
        state.animateCamera(CameraUpdate(Position(target.lon / RoadFile.E5, target.lat / RoadFile.E5), zoom = closest))
    } else if (zoom > POSITION_ZOOM) {
        state.animateCamera(CameraUpdate(zoom = POSITION_ZOOM))
    }
}
