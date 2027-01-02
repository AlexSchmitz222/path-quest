// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import io.github.alexschmitz222.pathquest.core.MapDetail
import io.github.alexschmitz222.pathquest.core.MapFit
import io.github.alexschmitz222.pathquest.core.MapJson
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.expressions.dsl.asString
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.expressions.dsl.eq
import org.maplibre.compose.expressions.dsl.feature
import org.maplibre.compose.expressions.dsl.image
import org.maplibre.compose.expressions.value.LineCap
import org.maplibre.compose.expressions.value.LineJoin
import org.maplibre.compose.interaction.ClickResult
import org.maplibre.compose.interaction.MapInteractions
import org.maplibre.compose.layers.BackgroundLayer
import org.maplibre.compose.layers.CircleLayer
import org.maplibre.compose.layers.FillLayer
import org.maplibre.compose.layers.LineLayer
import org.maplibre.compose.map.CameraConstraints
import org.maplibre.compose.map.MapState
import org.maplibre.compose.map.MapUiOptions
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.rememberMapState
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.compose.style.BaseStyle
import org.maplibre.spatialk.geojson.Position

/**
 * What is drawn, each as GeoJSON from [MapJson]. Districts have the property `state`, one of the three constants below; the
 * roads belong to the visible part of the map only. A stored [track] shows at every zoom level.
 */
data class RoadMapContent(
    val districts: String = MapJson.EMPTY,
    val missing: String = MapJson.EMPTY,
    val collected: String = MapJson.EMPTY,
    val gaps: String = MapJson.EMPTY,
    val selected: String = MapJson.EMPTY,
    val position: String = MapJson.EMPTY,
    val track: String = MapJson.EMPTY,
)

const val DISTRICT_EMPTY = "empty"
const val DISTRICT_STARTED = "started"
const val DISTRICT_COMPLETE = "complete"

/** The map's camera, base map and layers. It draws nothing itself: hand the state to [RoadMap]. */
@Composable
fun rememberRoadMapState(content: RoadMapContent, online: Boolean, start: CameraPosition = GERMANY, onDistrict: (String) -> Unit): MapState {
    // The content of the map is composed outside the theme, so its colours are read here.
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val hatch = remember(colors.primary, density) { hatchTile(colors.primary, density) }
    return rememberMapState(
        baseStyle = if (online) rememberBaseStyle() else BaseStyle.Empty,
        initialCameraPosition = start,
    ) {
        // Without a base map the renderer would leave the map black.
        if (!online) BackgroundLayer("ground", color = const(colors.surface))
        DistrictLayers(content.districts, hatch, colors.primary, colors.outline, online, onDistrict)
        RoadLayers(content, colors)
        TrackLayer(content.track, colors.tertiary)
        PositionLayer(content.position, colors.primary, colors.surface)
    }
}

/** [onTap]: a tap that no district took, with the place on the map. */
@Composable
fun RoadMap(state: MapState, modifier: Modifier = Modifier, onTap: (Position) -> Unit = {}) {
    val tapped by rememberUpdatedState(onTap)
    MaplibreMap(
        // Clipped: to show the map, Android 10 clears all that was drawn before it, also the header above.
        // The library tells in the state whether the keys move the map, in English only.
        modifier.clipToBounds().semantics { stateDescription = "" }, state,
        cameraConstraints = CameraConstraints { minZoom = MAP_ZOOMS.start; maxZoom = MAP_ZOOMS.endInclusive; maxPitch = 0.0 },
        interactions = MapInteractions { callbacks { click { onUnhandled { event -> event.position?.let { tapped(it) }; ClickResult.Consume } } } },
        uiOptions = MapUiOptions { loadColor = Color.Transparent },
    ) {}
}

/** Far away: outline only, hatched or filled, as in Plate Quest. Gone from [MapDetail.ROADS_FROM] on. */
@Composable
private fun DistrictLayers(json: String, hatch: ImageBitmap, fill: Color, line: Color, online: Boolean, onDistrict: (String) -> Unit) {
    val source = rememberGeoJsonSource(GeoJsonData.JsonString(json))
    val state = feature["state"].asString()
    val until = MapDetail.ROADS_FROM.toFloat()
    // Transparent, but it is the layer that is hit by a tap anywhere in a district.
    FillLayer("district-tap", source, maxZoom = until, color = const(Color.Transparent), onClick = { features ->
        features.firstNotNullOfOrNull { it.properties?.get("id")?.toString()?.trim('"') }?.let(onDistrict)
        ClickResult.Consume
    })
    FillLayer("district-started", source, maxZoom = until, filter = state eq const(DISTRICT_STARTED), color = const(fill.copy(alpha = 0.15f)))
    FillLayer("district-hatch", source, maxZoom = until, filter = state eq const(DISTRICT_STARTED), pattern = image(hatch))
    FillLayer(
        "district-complete", source, maxZoom = until, filter = state eq const(DISTRICT_COMPLETE),
        color = const(fill.copy(alpha = if (online) 0.5f else 1f)),
    )
    LineLayer("district-line", source, maxZoom = until, color = const(line), width = const(MapSizes.outline))
    // Stronger, or two hatched neighbours would look like one.
    LineLayer(
        "district-line-started", source, maxZoom = until, filter = state eq const(DISTRICT_STARTED),
        color = const(fill), width = const(MapSizes.startedOutline),
    )
}

/** Close up: never below [MapDetail.ROADS_FROM], whatever the source still holds. From the bottom up. */
@Composable
private fun RoadLayers(content: RoadMapContent, colors: ColorScheme) {
    val from = MapDetail.ROADS_FROM.toFloat()
    val missing = rememberGeoJsonSource(GeoJsonData.JsonString(content.missing))
    val selected = rememberGeoJsonSource(GeoJsonData.JsonString(content.selected))
    val collected = rememberGeoJsonSource(GeoJsonData.JsonString(content.collected))
    val gaps = rememberGeoJsonSource(GeoJsonData.JsonString(content.gaps))
    LineLayer("road-missing", missing, minZoom = from, color = const(colors.outline), width = const(MapSizes.missing))
    LineLayer(
        "road-selected", selected, minZoom = from, color = const(colors.tertiary.copy(alpha = 0.5f)),
        width = const(MapSizes.selected), cap = const(LineCap.Round), join = const(LineJoin.Round),
    )
    LineLayer(
        "road-collected", collected, minZoom = from, color = const(colors.primary), width = const(MapSizes.collected),
        cap = const(LineCap.Round), join = const(LineJoin.Round),
    )
    // Dashed, so that they differ from collected roads by more than the colour.
    LineLayer(
        "road-gaps", gaps, minZoom = from, color = const(colors.gap), width = const(MapSizes.gap),
        dasharray = const(listOf(2f, 1.5f)),
    )
}

@Composable
private fun TrackLayer(json: String, color: Color) {
    val source = rememberGeoJsonSource(GeoJsonData.JsonString(json))
    LineLayer(
        "track", source, color = const(color), width = const(MapSizes.track),
        cap = const(LineCap.Round), join = const(LineJoin.Round),
    )
}

/** Where the user is, at every zoom level. */
@Composable
private fun PositionLayer(json: String, fill: Color, edge: Color) {
    val source = rememberGeoJsonSource(GeoJsonData.JsonString(json))
    CircleLayer(
        "position", source, radius = const(MapSizes.position), color = const(fill),
        strokeColor = const(edge), strokeWidth = const(MapSizes.positionEdge),
    )
}

/** One tile of diagonal lines; the corners belong to the neighbouring lines, so that the tiles fit together. */
private fun hatchTile(color: Color, density: Density): ImageBitmap {
    val size = with(density) { MapSizes.hatchGap.roundToPx() }
    val width = with(density) { MapSizes.hatchLine.toPx() }
    val s = size.toFloat()
    return ImageBitmap(size, size).also { bitmap ->
        CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(bitmap), Size(s, s)) {
            for (shift in listOf(-s, 0f, s)) drawLine(color, Offset(shift - s, 2 * s), Offset(shift + 2 * s, -s), width)
        }
    }
}

/** How far the map can be zoomed. */
val MAP_ZOOMS = 4.0..18.0

/** All of Germany on a phone of the usual size. */
private val GERMANY = CameraPosition(center = Position(10.46, 51.34), zoom = 4.7)

/** All of Germany in a map of this size: from further away than [GERMANY] if need be, but never closer. */
fun germany(width: Dp, height: Dp): CameraPosition {
    val margin = Spacing.small * 2
    val zoom = MapFit.zoom(
        south = 47.27, west = 5.87, north = 55.06, east = 15.05,
        width = (width - margin).value.coerceAtLeast(1f).toDouble(), height = (height - margin).value.coerceAtLeast(1f).toDouble(),
    )
    return CameraPosition(center = GERMANY.center, zoom = zoom.coerceIn(MAP_ZOOMS.start, GERMANY.zoom))
}
