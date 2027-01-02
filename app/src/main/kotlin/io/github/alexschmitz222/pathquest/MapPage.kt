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
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.alexschmitz222.pathquest.core.District
import io.github.alexschmitz222.pathquest.core.MapDetail
import io.github.alexschmitz222.pathquest.core.MapJson
import io.github.alexschmitz222.pathquest.core.MapTarget
import io.github.alexschmitz222.pathquest.core.RoadFile
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.maplibre.compose.camera.CameraAnimation
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.camera.CameraUpdate
import org.maplibre.compose.map.MapState
import org.maplibre.spatialk.geojson.BoundingBox
import org.maplibre.spatialk.geojson.Position

private const val POSITION_SECONDS = 5
private const val POSITION_ZOOM = 15.0
private const val TARGET_MARGIN = 0.1

/** A district that was searched for is shown from a little further away than roads are: without road data there would be nothing to see. */
private const val OUTLINE_ZOOM = 9.5

/** About the width of a phone at that zoom, so that a small district is shown in one go. */
private const val OUTLINE_DEGREES = 0.45

/** The start page: the name of the app and the map. [home]: show all of Germany again. */
@Composable
fun MapPage(open: (Page) -> Unit, home: Flow<Unit>) = Column(Modifier.fillMaxSize()) {
    val top = WindowInsets.safeDrawing.only(WindowInsetsSides.Top)
    val sides = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
    Box(Modifier.windowInsetsPadding(top.union(sides)).padding(horizontal = Spacing.medium)) {
        PageHeader(stringResource(R.string.app_name), null) {
            ToolButton(Page.REGIONS.icon, stringResource(Page.REGIONS.title), { open(Page.REGIONS) })
            // The last one, as on every tab.
            ToolButton(R.drawable.ic_cog, stringResource(R.string.page_settings), { open(Page.SETTINGS) })
        }
    }
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().consumeWindowInsets(top)) {
        CollectionMap(open, home, germany(maxWidth, maxHeight))
    }
}

/** The map with what was collected and what is missing, its buttons and cards. [germany]: where all of it is in sight. */
@Composable
private fun CollectionMap(open: (Page) -> Unit, home: Flow<Unit>, germany: CameraPosition) {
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
    val camera = rememberSaveable { doubleArrayOf(germany.center.latitude, germany.center.longitude, germany.zoom) }
    val roads = remember { VisibleRoads(app) }
    var showGaps by rememberSaveable { mutableStateOf(false) }
    var tappedDistrict by remember { mutableStateOf<District?>(null) }
    var tappedRoad by remember { mutableStateOf<TappedRoad?>(null) }
    var dismissed by rememberSaveable { mutableStateOf<String?>(null) }
    var locating by remember { mutableStateOf(false) }
    var position by remember { mutableStateOf<Location?>(null) }
    // Null: no dialog; else whether it is about the receiver being off.
    var dialog by rememberSaveable { mutableStateOf<Boolean?>(null) }
    // Here and not at their buttons, which stand elsewhere after the device was turned and would forget it.
    var options by rememberSaveable { mutableStateOf(false) }
    var legend by rememberSaveable { mutableStateOf(false) }
    val touchExploration = rememberTouchExploration()
    val zoomButtons = touchExploration || app.settings.zoomButtons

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
            view(state, roads, target)
            app.mapTarget = null
        }
    }
    val targetDistrict = app.mapDistrict
    LaunchedEffect(state, targetDistrict) {
        val found = targetDistrict?.let(app.districts::of) ?: return@LaunchedEffect
        tappedRoad = null
        tappedDistrict = found
        outline(state, found)
        app.mapDistrict = null
    }
    val whole by rememberUpdatedState(germany)
    LaunchedEffect(state, home) {
        // In a coroutine of its own: a finger on the map ends the movement, and the next tap must work all the same.
        home.collect { scope.launch { state.animateCamera(CameraUpdate(whole.center, zoom = whole.zoom, bearing = whole.bearing)) } }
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
                    val now = state.cameraPosition
                    val there = now.copy(center = Position(it.longitude, it.latitude), zoom = maxOf(now.zoom, POSITION_ZOOM))
                    roads.lead(state, there, CameraAnimation.Ease.Standard)
                }
            }
        }
    }
    fun locate() {
        if (context.receiverOn()) locating = true else dialog = true
    }
    val ask = rememberLocationRequest { if (it == LocationAccess.PRECISE) locate() else dialog = false }

    var zoomGoal by remember { mutableDoubleStateOf(0.0) }
    var zooming by remember { mutableStateOf<Job?>(null) }
    fun zoom(levels: Int) {
        // Tapped again on the way, it goes on from where it was heading.
        val from = if (zooming?.isActive == true) zoomGoal else state.cameraPosition.zoom
        zoomGoal = (from + levels).coerceIn(MAP_ZOOMS)
        zooming = scope.launch { state.animateCamera(CameraUpdate(zoom = zoomGoal)) }
    }

    fun tap(place: Position) {
        val zoom = state.cameraPosition.zoom
        tappedDistrict = null
        tappedRoad = null
        if (zoom < MapDetail.ROADS_FROM) return
        if (zoom < MapDetail.MAJOR_STREETS.from) return hint(R.string.map_zoom_in)
        scope.launch { tappedRoad = app.read(null) { app.roadAt(place.latitude, place.longitude, zoom) } }
    }

    /** Says [text] and waits; whether the user wants it undone. */
    suspend fun undoAsked(text: Int): Boolean {
        snackbar.currentSnackbarData?.dismiss()
        return snackbar.showSnackbar(
            resources.getString(text), resources.getString(R.string.undo), duration = SnackbarDuration.Long,
        ) == SnackbarResult.ActionPerformed
    }

    /** For what a recording missed. It counts like an imported track: not as a recording. */
    fun add(road: TappedRoad) {
        tappedRoad = null
        scope.launch {
            val marked = app.read(null) { app.book.mark(road.district, road.lines) } ?: return@launch
            app.celebrate(marked.gain)
            if (undoAsked(R.string.road_added)) app.read(Unit) { app.book.undo(marked) }
        }
    }

    fun remove(road: TappedRoad) {
        tappedRoad = null
        scope.launch {
            val removed = app.read(null) { app.book.remove(road.district, road.lines) } ?: return@launch
            if (undoAsked(R.string.road_removed)) app.read(Unit) { app.book.undo(removed) }
        }
    }

    // One card at a time: what was tapped comes before the hint about missing roads.
    val road = tappedRoad
    val district = tappedDistrict
    val unloaded = roads.withoutRoads?.takeIf { it.id != dismissed }
    // Null until it was read, which is not the same as "nothing is missing".
    val unloadedNow by produceState<Set<String>?>(null, app.changes, app.settings.kinds, app.settings.deletedRoads, app.settings.roadsHinted) {
        value = if (app.settings.roadsHinted) emptySet() else app.read(value) { app.roadsToHint() }
    }
    val missing = unloadedNow.orEmpty()
    // Said once: also not again after everything was loaded.
    var saidMissing by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(unloadedNow?.isEmpty()) {
        when (unloadedNow?.isEmpty()) {
            false -> saidMissing = true
            true -> if (saidMissing) app.settings.roadsHinted = true
            null -> Unit
        }
    }
    val update = app.announcedUpdate
    val card: (@Composable () -> Unit)? = when {
        road != null -> { { RoadCard(road, { add(road) }, { remove(road) }) { tappedRoad = null } } }
        district != null -> { {
            DistrictCard(
                district,
                onView = {
                    tappedDistrict = null
                    scope.launch {
                        // To what is collected there; without any so close that missing roads show, or the map would be empty.
                        val collected = app.read(null) { MapTarget.of(app.book.lines(district.id).all) }
                        if (collected != null) view(state, roads, collected)
                        else view(state, roads, bounds(district), MapDetail.MAJOR_STREETS)
                    }
                },
            ) { tappedDistrict = null }
        } }
        unloaded != null -> { { NoRoadsCard(unloaded) { dismissed = unloaded.id } } }
        missing.isNotEmpty() -> { { UnloadedCard(missing) { app.settings.roadsHinted = true } } }
        update != null -> { { UpdateCard(update) { app.hideUpdate() } } }
        else -> null
    }
    BackHandler(card != null) {
        if (road != null || district != null) {
            tappedRoad = null
            tappedDistrict = null
        } else if (unloaded != null) {
            dismissed = unloaded.id
        } else if (missing.isNotEmpty()) {
            app.settings.roadsHinted = true
        } else {
            app.hideUpdate()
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
                // The zoom buttons stand beside the others: in one column they would not fit below each other.
                if (zoomButtons) ToolColumn { ZoomButtons(state, ::zoom) }
                ToolColumn {
                    ToolButton(R.drawable.ic_magnify, stringResource(R.string.page_search), { open(Page.SEARCH) })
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
                    // Only while they are shown: it says so and turns them off with one tap.
                    if (showGaps) ToolButton(R.drawable.ic_vector_line, stringResource(R.string.map_gaps), { showGaps = false }, active = true)
                    ToolButton(R.drawable.ic_dots_vertical, stringResource(R.string.map_options), { options = true })
                }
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
    if (options) MapOptions(
        showGaps,
        {
            options = false
            showGaps = it
            if (it && state.cameraPosition.zoom < MapDetail.MAJOR_STREETS.from) hint(R.string.map_zoom_in)
        },
        app.settings.zoomButtons.takeUnless { touchExploration },
        {
            options = false
            app.settings.zoomButtons = it
        },
        onLegend = {
            options = false
            legend = true
        },
    ) { options = false }
    if (legend) InfoSheet(stringResource(R.string.map_legend), stringResource(R.string.map_legend_text)) { legend = false }
    dialog?.let { off -> LocationDialog(off) { dialog = null } }
}

/**
 * [tools] at the top right, [notes] at the bottom. Never one over the other: a tall card (large font) scrolls instead of covering
 * the tools. Where the map is wider than high (turned, split screen) they stand side by side, or below the tools nothing would be
 * left for a card.
 */
@Composable
private fun MapOverlay(tools: @Composable () -> Unit, notes: @Composable ColumnScope.() -> Unit) {
    val toolBlock: @Composable (Modifier) -> Unit = { modifier ->
        Row(modifier.padding(Spacing.medium), horizontalArrangement = Arrangement.spacedBy(Spacing.small)) { tools() }
    }
    val noteColumn: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier.padding(Spacing.small), verticalArrangement = Arrangement.spacedBy(Spacing.small, Alignment.Bottom), content = notes)
    }
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        if (maxWidth > maxHeight) Row {
            noteColumn(Modifier.weight(1f).fillMaxHeight())
            // In a very low window (split screen) not even the tools fit.
            toolBlock(Modifier.verticalScroll(rememberScrollState()))
        } else Column {
            toolBlock(Modifier.align(Alignment.End))
            noteColumn(Modifier.weight(1f).fillMaxWidth())
        }
    }
}

/** TalkBack reads one column after the other, not row by row. */
@Composable
private fun ToolColumn(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.semantics { isTraversalGroup = true }, verticalArrangement = Arrangement.spacedBy(Spacing.small), content = content)

/** For everyone who cannot use two fingers: on by choice, and always with TalkBack, which says after a tap what the map shows now. */
@Composable
private fun ZoomButtons(state: MapState, zoom: (levels: Int) -> Unit) {
    // Derived: the camera moves with every frame.
    val closer by remember(state) { derivedStateOf { state.cameraPosition.zoom < MAP_ZOOMS.endInclusive } }
    val further by remember(state) { derivedStateOf { state.cameraPosition.zoom > MAP_ZOOMS.start } }
    val detail by remember(state) { derivedStateOf { MapDetail.at(state.cameraPosition.zoom) } }
    val shows = stringResource(
        when (detail) {
            MapDetail.DISTRICTS -> R.string.map_shows_districts
            MapDetail.COLLECTED -> R.string.map_shows_collected
            MapDetail.MAJOR_STREETS -> R.string.map_shows_major
            MapDetail.STREETS -> R.string.map_shows_streets
            MapDetail.ALL -> R.string.map_shows_all
        },
    )
    val says = Modifier.semantics { stateDescription = shows }
    ToolButton(R.drawable.ic_plus, stringResource(R.string.map_closer), { zoom(1) }, says, enabled = closer)
    ToolButton(R.drawable.ic_minus, stringResource(R.string.map_further), { zoom(-1) }, says, enabled = further)
}

/**
 * Moves the map to [box], in one go and at least so close that it shows [detail], but not closer than to the own position. If the
 * screen cannot show all of it that way, [middle] is in the middle.
 */
private suspend fun view(state: MapState, roads: VisibleRoads, box: BoundingBox, detail: MapDetail, middle: Position? = null) {
    val whole = state.cameraForBounds(box) ?: return
    val closest = detail.from.toDouble()
    val goal = if (whole.zoom < closest) whole.copy(center = middle ?: whole.center, zoom = closest)
    else whole.copy(zoom = minOf(whole.zoom, POSITION_ZOOM))
    roads.lead(state, goal, CameraAnimation.Fly.Standard)
}

/** Moves the map to a district, but not so close that its outline goes, and into the upper half: its card covers the lower one. */
private suspend fun outline(state: MapState, district: District) {
    val box = bounds(district)
    val height = maxOf(box.north - box.south, OUTLINE_DEGREES / 2)
    val width = maxOf(box.east - box.west, OUTLINE_DEGREES)
    val lat = (box.north + box.south) / 2
    val lon = (box.east + box.west) / 2
    state.animateCameraToBounds(
        BoundingBox(Position(lon - width / 2, lat - height * 3 / 2), Position(lon + width / 2, lat + height / 2)),
    )
    // Only in a window much larger than that of a phone.
    if (state.cameraPosition.zoom > OUTLINE_ZOOM) state.animateCamera(CameraUpdate(zoom = OUTLINE_ZOOM))
}

private fun bounds(district: District): BoundingBox {
    val outer = district.polygons.map { it.first() }
    return BoundingBox(
        Position(outer.minOf { it.lon.min() }, outer.minOf { it.lat.min() }),
        Position(outer.maxOf { it.lon.max() }, outer.maxOf { it.lat.max() }),
    )
}

/** Moves the map to [target]. If it does not fit, a road is in the middle: the middle of a round trip has none. */
private suspend fun view(state: MapState, roads: VisibleRoads, target: MapTarget) {
    val wide = target.area.wider(TARGET_MARGIN)
    val box = BoundingBox(
        Position(wide.west / RoadFile.E5, wide.south / RoadFile.E5), Position(wide.east / RoadFile.E5, wide.north / RoadFile.E5),
    )
    view(state, roads, box, target.detail, Position(target.lon / RoadFile.E5, target.lat / RoadFile.E5))
}
