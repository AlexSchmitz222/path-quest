// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.alexschmitz222.pathquest.core.MapTarget
import io.github.alexschmitz222.pathquest.core.Place
import io.github.alexschmitz222.pathquest.core.PlaceSearch
import kotlinx.coroutines.launch

/** More rows than this nobody reads; another letter helps more. */
private const val MOST_PLACES = 20

/** [municipalities]: whether there is an index, which has their names. */
private class Search(val places: PlaceSearch, val municipalities: Boolean)

/** Finds a district or a municipality and shows it on the map. Works offline; what is typed goes nowhere. */
@Composable
fun SearchPage(onBack: () -> Unit) {
    val app = LocalContext.current.app
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    val search by produceState<Search?>(null, app.changes) {
        value = app.read(value) { app.library.index.let { Search(PlaceSearch(app.districts, it), it != null) } }
    }
    // One more than are shown tells whether there are more.
    val found by produceState<List<Place>?>(null, search, query) { value = app.read(value) { search?.places?.find(query, MOST_PLACES + 1) } }
    val field = remember { FocusRequester() }
    LaunchedEffect(Unit) { field.requestFocus() }

    fun show(place: Place) {
        scope.launch {
            // An index has no positions: only the roads say where a municipality is.
            val target = place.municipality?.let { id -> app.read(null) { app.library.file(place.district)?.let { MapTarget.of(it, id) } } }
            if (target != null) app.mapTarget = target else app.mapDistrict = place.district
            onBack()
        }
    }

    ListPage(stringResource(R.string.page_search), onBack, Modifier.imePadding()) {
        item("search") { SearchField(query, Modifier.focusRequester(field)) { query = it } }
        if (search?.municipalities == false) item("no-index") {
            InfoRow(R.drawable.ic_information_outline, stringResource(R.string.search_no_index))
        }
        val places = found ?: return@ListPage
        if (places.isEmpty() && query.isNotBlank()) item("none") {
            EmptyState(R.drawable.ic_magnify, stringResource(R.string.search_none), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        items(places.take(MOST_PLACES), key = { it.municipality ?: it.district }) { PlaceRow(it) { show(it) } }
        if (places.size > MOST_PLACES) item("more") {
            Text(
                stringResource(R.string.search_more), Modifier.padding(Spacing.medium), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PlaceRow(place: Place, onClick: () -> Unit) {
    val district = LocalContext.current.app.districts.of(place.district)?.let { districtName(it) } ?: place.district
    FilledRow(Modifier.clickable(role = Role.Button, onClick = onClick)) {
        ListItem(
            headlineContent = { Text(if (place.municipality == null) district else place.name) },
            modifier = it,
            supportingContent = { Text(if (place.municipality == null) stringResource(R.string.search_district) else district) },
            colors = rowColors(),
        )
    }
}
