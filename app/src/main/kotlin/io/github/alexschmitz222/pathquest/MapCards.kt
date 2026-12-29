// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import io.github.alexschmitz222.pathquest.core.AreaKeys
import io.github.alexschmitz222.pathquest.core.AreaState
import io.github.alexschmitz222.pathquest.core.District
import io.github.alexschmitz222.pathquest.core.Districts
import io.github.alexschmitz222.pathquest.core.Line
import io.github.alexschmitz222.pathquest.core.MapDetail
import io.github.alexschmitz222.pathquest.core.MapJson
import io.github.alexschmitz222.pathquest.core.MapLines
import io.github.alexschmitz222.pathquest.core.Measures
import io.github.alexschmitz222.pathquest.core.Progress
import io.github.alexschmitz222.pathquest.core.RoadKind

/** A road that was tapped: the [lines] of the section around it and their GeoJSON. */
class TappedRoad(
    val district: String, val name: String?, val kind: RoadKind, val municipality: String, val collected: Boolean,
    val meters: Double, val lines: Set<Line>, val json: String,
)

/** How far a tap may miss a road. */
private const val TAP_DP = 24

/** The counted road at a tapped place, or null. Reads road files. */
fun PathQuestApp.roadAt(lat: Double, lon: Double, zoom: Double): TappedRoad? {
    val within = TAP_DP * MapLines.metersPerDp(zoom, lat)
    val detail = MapDetail.at(zoom)
    // The outlines are simplified, so the neighbours are searched too and the closest road wins.
    val found = districts.near(lat, lon, Districts.MARGIN).mapNotNull { district ->
        val file = library.file(district.id) ?: return@mapNotNull null
        val piece = MapLines.nearest(file, settings.kinds, detail, lat, lon, within) ?: return@mapNotNull null
        Triple(district, file, piece)
    }.minByOrNull { (_, file, piece) -> MapLines.distance(file, piece, lat, lon) } ?: return null
    val (district, file, piece) = found
    val collected = file.piecesOf(book.lines(district.id).all)
    val section = MapLines.section(file, piece, collected).sorted()
    val edge = file.edge(piece)
    val municipality = file.municipality(edge)
    val points = (file.points(section.first()).first..file.points(section.last()).last)
        .flatMap { listOf(file.latE5[it], file.lonE5[it]) }
    return TappedRoad(
        district.id, file.name(edge), file.kind(edge),
        library.index?.municipalities?.get(municipality)?.name ?: district.name,
        piece in collected, section.sumOf(file::meters), section.mapTo(HashSet(), file::line), MapJson.lines(listOf(points)),
    )
}

/**
 * The frame of the card at the bottom of the map: a heading and a cross that stay, and what [content] adds below, which scrolls.
 * TalkBack says the title when the card appears.
 */
@Composable
private fun MapCard(title: String, onClose: () -> Unit, content: @Composable () -> Unit) = AppCard(
    Modifier.fillMaxWidth().semantics { paneTitle = title },
) {
    Row(Modifier.fillMaxWidth().padding(start = Spacing.medium, top = Spacing.small, end = Spacing.small), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        IconButton(onClose) { SymbolIcon(R.drawable.ic_close, stringResource(R.string.close)) }
    }
    Column(
        Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
            .padding(start = Spacing.medium, end = Spacing.medium, bottom = Spacing.medium),
        verticalArrangement = Arrangement.spacedBy(Spacing.small),
    ) { content() }
}

/** A button that loads the roads of [districts], its progress, or why it failed. */
@Composable
private fun LoadRoads(districts: Set<String>, @StringRes button: Int = R.string.region_load) {
    val loader = LocalContext.current.app.loader
    val waiting = loader.queue.count { it in districts }
    if (waiting > 0) {
        ProgressBar(if (loader.queue.first() in districts) loader.progress else 0f)
        if (waiting > 1) Text(pluralStringResource(R.plurals.regions_left, waiting - 1, waiting - 1))
        return
    }
    val failed = loader.failed.any { it in districts }
    val newHost = loader.newHost
    if (newHost != null && failed) {
        HostQuestion(newHost)
        return
    }
    if (failed) loader.problem?.let { InfoRow(R.drawable.ic_alert_outline, stringResource(problemText(it))) }
    PillButton(stringResource(button), { loader.load(districts, keep = true) }, icon = R.drawable.ic_download)
}

/** The state of a district and how much of each kind of road is collected. */
@Composable
fun DistrictCard(district: District, onView: () -> Unit, onClose: () -> Unit) {
    val app = LocalContext.current.app
    val hasRoads by produceState<Boolean?>(null, district.id, app.changes) {
        value = app.read(value) { app.library.has(district.id) }
    }
    MapCard(districtName(district), onClose) {
        val overview = app.overview ?: return@MapCard
        val loaded = hasRoads ?: return@MapCard
        val area = overview.areas(AreaKeys::district) { AreaKeys.district(it) == district.id }.firstOrNull()
        val kinds = app.settings.kinds
        val state = area?.let { Progress.state(it, kinds, app.settings.hardcore) } ?: AreaState.EMPTY
        Text(
            stringResource(
                when (state) {
                    AreaState.EMPTY -> R.string.area_empty
                    AreaState.STARTED -> R.string.area_started
                    AreaState.COMPLETE -> R.string.area_complete
                },
            ),
        )
        if (overview.total == null) {
            Text(stringResource(R.string.map_no_numbers), style = MaterialTheme.typography.bodyMedium)
        } else if (area != null) {
            for (kind in RoadKind.entries.filter { it in kinds }) {
                val percent = area.percent(kind) ?: continue
                Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
                        Text(stringResource(kindName(kind)), Modifier.weight(1f))
                        Text(stringResource(R.string.percent, percent))
                    }
                    ProgressBar(area.share(kind)?.toFloat() ?: 0f, silent = true)
                }
            }
        }
        PillButton(stringResource(R.string.map_view), onView)
        if (!loaded) LoadRoads(setOf(district.id))
    }
}

@Composable
fun RoadCard(road: TappedRoad, onAdd: () -> Unit, onRemove: () -> Unit, onClose: () -> Unit) {
    val length = Measures.length(road.meters, LocalConfiguration.current.locales[0])
    MapCard(road.name ?: stringResource(kindName(road.kind)), onClose) {
        Text(road.municipality)
        InfoRow(
            if (road.collected) R.drawable.ic_check_circle else R.drawable.ic_road_variant,
            // The length, because the section can be longer than the part on the screen.
            listOf(stringResource(if (road.collected) R.string.road_collected else R.string.road_missing), length).joinToString(" · "),
        )
        if (road.collected) PillButton(
            stringResource(R.string.road_remove), onRemove, kind = PillKind.Danger, icon = R.drawable.ic_delete_outline,
        ) else PillButton(stringResource(R.string.road_add), onAdd, icon = R.drawable.ic_check)
    }
}

@Composable
fun NoRoadsCard(district: District, onClose: () -> Unit) {
    MapCard(stringResource(R.string.map_no_roads, districtName(district)), onClose) { LoadRoads(setOf(district.id)) }
}

/** The collection came from another device or a backup, without the road data of [districts]. */
@Composable
fun UnloadedCard(districts: Set<String>, onClose: () -> Unit) {
    val app = LocalContext.current.app
    val bytes by produceState<Long?>(null, districts, app.changes) {
        value = app.read(value) { app.library.index?.bytesOf(districts) }
    }
    MapCard(stringResource(R.string.regions_unloaded), onClose) {
        Text(stringResource(R.string.regions_unloaded_text))
        Text(roadsToLoad(districts.size, bytes))
        LoadRoads(districts, R.string.regions_load_all)
    }
}

/** A newer release exists; nothing is downloaded, the button opens its page. */
@Composable
fun UpdateCard(version: String, onClose: () -> Unit) {
    val context = LocalContext.current
    MapCard(stringResource(R.string.update_available, version), onClose) {
        PillButton(stringResource(R.string.update_open), { context.openLink(UpdateCheck.RELEASES_PAGE) }, icon = R.drawable.ic_open_in_new)
        PillButton(stringResource(R.string.update_dismiss), onClose)
    }
}
