// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.Hyphens
import io.github.alexschmitz222.pathquest.core.Changelog
import io.github.alexschmitz222.pathquest.core.ChangelogRelease
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.FormatStyle
import java.util.Locale

/** A card with a heading and what stands under it. */
@Composable
internal fun TitledCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

/** The licences of the app, of the data and of what it is built with. */
@Composable
internal fun Licences() {
    Licence(stringResource(R.string.app_name), stringResource(R.string.licence_app))
    Licence(stringResource(R.string.licence_roads_title), stringResource(R.string.licence_roads))
    Licence(stringResource(R.string.licence_outlines_title), stringResource(R.string.licence_outlines))
    Licence(stringResource(R.string.online_maps), stringResource(R.string.licence_maps))
    Licence(stringResource(R.string.licence_icons_title), stringResource(R.string.licence_icons))
    Licence(stringResource(R.string.licence_libraries_title), stringResource(R.string.licence_libraries))
}

@Composable
private fun Licence(title: String, text: String) = TitledCard(title) {
    // Not hyphenated: a hyphen inside an address would look like a part of it.
    Text(text, style = MaterialTheme.typography.bodyMedium.copy(hyphens = Hyphens.None))
}

/** The released versions from the changelog in the language of the app. */
@Composable
internal fun ChangelogPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val releases by produceState<List<ChangelogRelease>?>(null, locale) {
        value = withContext(Dispatchers.IO) { context.releases(locale).filter { it.version != "Unreleased" } }
    }
    ListPage(stringResource(R.string.changelog), onBack) {
        val shown = releases ?: return@ListPage
        if (shown.isEmpty()) {
            item { EmptyState(R.drawable.ic_history, stringResource(R.string.changelog_none)) }
        } else {
            item { Text(stringResource(R.string.changelog_note), style = MaterialTheme.typography.bodyMedium) }
            items(shown) { Release(it, locale) }
        }
    }
}

/** The changelog that is built into the app, in German or else in English. Reads a file. */
internal fun Context.releases(locale: Locale): List<ChangelogRelease> {
    val name = if (locale.language == "de") "CHANGELOG.de.md" else "CHANGELOG.md"
    return Changelog.parse(assets.open(name).bufferedReader().use { it.readText() })
}

@Composable
internal fun Release(release: ChangelogRelease, locale: Locale) {
    TitledCard(stringResource(R.string.version, release.version)) {
        release.date?.let { Text(longDate(it, locale), style = MaterialTheme.typography.bodySmall) }
        for (section in release.sections) {
            Text(section.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)
            for (item in section.items) Text("• $item", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** A date of the changelog such as "2027-01-31", written out; anything else as it stands. */
private fun longDate(date: String, locale: Locale): String = try {
    LocalDate.parse(date).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale))
} catch (e: DateTimeParseException) {
    date
}
