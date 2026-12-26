// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.alexschmitz222.routequest.core.MapJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The start page. Package 8 adds the roads, the real state of the districts and what a tap shows. */
@Composable
fun MapPage(open: (Page) -> Unit) {
    val app = LocalContext.current.app
    val content by produceState(RoadMapContent()) {
        value = withContext(Dispatchers.Default) { RoadMapContent(districts = MapJson.districts(app.districts.all) { DISTRICT_EMPTY }) }
    }
    val online = app.settings.onlineMap
    val description = stringResource(R.string.map_description)
    Box(Modifier.fillMaxSize()) {
        RoadMap(rememberRoadMapState(content, online) {}, Modifier.semantics { contentDescription = description })
        Column(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            ToolButton(R.drawable.ic_cog, stringResource(R.string.page_settings), { open(Page.SETTINGS) })
            ToolButton(R.drawable.ic_download, stringResource(R.string.page_regions), { open(Page.REGIONS) })
        }
        MapAttribution(online, Modifier.align(Alignment.BottomStart).padding(Spacing.small))
    }
}
