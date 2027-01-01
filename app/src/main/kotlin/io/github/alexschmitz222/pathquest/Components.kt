// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.alexschmitz222.pathquest.core.Dates
import io.github.alexschmitz222.pathquest.core.District
import io.github.alexschmitz222.pathquest.core.DistrictType
import io.github.alexschmitz222.pathquest.core.Movement
import io.github.alexschmitz222.pathquest.core.RoadKind
import java.time.LocalDate
import java.time.ZoneId

/** From this font size on, rows leave out pictures and stack their controls. */
internal const val MAX_THUMB_FONT_SCALE = 1.15f

/** A Material Design Icon from `res/drawable`. */
@Composable
fun SymbolIcon(
    @DrawableRes id: Int,
    description: String?,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    tint: Color = LocalContentColor.current,
) = Icon(painterResource(id), description, modifier.size(size), tint)

/** As wide as there is room, but at most [PageWidth], and then in the middle. */
fun Modifier.pageWidth(): Modifier = fillMaxWidth().wrapContentWidth().widthIn(max = PageWidth).fillMaxWidth()

/** A scrolling page: its title, a back button if [onBack] is set, [actions] (each a [ToolButton]) and its blocks. */
@Composable
fun SubPage(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.statusBarsPadding().padding(horizontal = Spacing.medium)) {
        PageHeader(title, onBack, actions)
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = Spacing.medium),
            verticalArrangement = Arrangement.spacedBy(Spacing.medium), content = content,
        )
    }
}

/** [SubPage] for many rows: only those in sight are composed. */
@Composable
fun ListPage(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit = {},
    state: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit,
) {
    Column(modifier.statusBarsPadding().padding(horizontal = Spacing.medium)) {
        PageHeader(title, onBack, actions)
        LazyColumn(
            Modifier.fillMaxWidth(), state, contentPadding = PaddingValues(bottom = Spacing.medium),
            verticalArrangement = Arrangement.spacedBy(Spacing.small), content = content,
        )
    }
}

/** The first line of a page. [SubPage] and [ListPage] bring it along; only the map puts it above itself. */
@Composable
fun PageHeader(title: String, onBack: (() -> Unit)?, actions: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = Spacing.small),
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) ToolButton(R.drawable.ic_arrow_left, stringResource(R.string.back), onBack)
        Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
        actions()
    }
}

@Composable
fun EmptyState(@DrawableRes icon: Int, text: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(Spacing.large),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.medium),
    ) {
        SymbolIcon(icon, null, size = 48.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

/**
 * For a picture with letters in it: they do not grow with the font size of the system, or they would be cut off. What it says must
 * also be there as text that does grow.
 */
@Composable
fun FixedTextSize(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1f), content = content)
}

/** List rows take the colour of what they lie on, so the same row looks right on a page and in a card. */
@Composable
fun rowColors() = ListItemDefaults.colors(containerColor = Color.Transparent)

/**
 * The one look of a tappable list row (settings, links, switches): a filled, rounded surface, so that a row is recognised as
 * a button. [action] is the clickable or toggleable of the row; [content] has to put it on its outermost element. Around a
 * [ListItem], which keeps its texts to itself, TalkBack would find a button without a name and beside it the texts.
 */
@Composable
fun FilledRow(action: Modifier, content: @Composable (Modifier) -> Unit) {
    Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainer)) { content(action) }
}

/** The one card of the app: flat, in the low container colour, with the large shape. */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    Card(
        if (onClick == null) modifier else modifier.clip(shape).clickable(onClickLabel = onClickLabel, role = Role.Button, onClick = onClick),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        content = content,
    )
}

/** A date as the app writes it everywhere, in the app's language. */
@Composable
fun formatDate(millis: Long): String = Dates.date(millis, LocalConfiguration.current.locales[0])

@Composable
fun formatDay(day: LocalDate): String = formatDate(day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli())

/** What a kind of road is called. */
@StringRes
fun kindName(kind: RoadKind): Int = when (kind) {
    RoadKind.STREET -> R.string.kind_street
    RoadKind.TRACK -> R.string.kind_track
    RoadKind.PATH -> R.string.kind_path
    RoadKind.RAIL -> R.string.kind_rail
}

@StringRes
fun movementName(movement: Movement): Int = when (movement) {
    Movement.CAR -> R.string.movement_car
    Movement.BIKE -> R.string.movement_bike
    Movement.WALK -> R.string.movement_walk
    Movement.TRAIN -> R.string.movement_train
}

@DrawableRes
fun movementIcon(movement: Movement): Int = when (movement) {
    Movement.CAR -> R.drawable.ic_car
    Movement.BIKE -> R.drawable.ic_bike
    Movement.WALK -> R.drawable.ic_walk
    Movement.TRAIN -> R.drawable.ic_train
}

/** How a journey was travelled: four rows, one under the other. [mark] is added to each, for the guide [HowTo]. */
@Composable
fun MovementChoice(selected: Movement, mark: (Movement) -> Modifier = { Modifier }, onSelect: (Movement) -> Unit) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
        for (movement in Movement.entries) {
            FilledRow(mark(movement).selectable(movement == selected, role = Role.RadioButton) { onSelect(movement) }) {
                ListItem(
                    headlineContent = { Text(stringResource(movementName(movement))) },
                    modifier = it,
                    supportingContent = if (movement != Movement.TRAIN) null else {
                        { Text(stringResource(R.string.movement_train_short)) }
                    },
                    leadingContent = { SymbolIcon(movementIcon(movement), null) },
                    trailingContent = { RadioButton(movement == selected, null) },
                    colors = rowColors(),
                )
            }
        }
    }
}

/** The name of a district as it is shown everywhere: "Munich (city)" where a county has the same name. */
@Composable
fun districtName(district: District): String = when (district.type) {
    null -> district.name
    DistrictType.CITY -> stringResource(R.string.district_city, district.name)
    DistrictType.COUNTY -> stringResource(R.string.district_county, district.name)
}

/** The state a district or municipality lies in, from the first two digits of its id. */
@Composable
fun stateName(id: String): String {
    val name = when (id.take(2)) {
        "01" -> R.string.state_01
        "02" -> R.string.state_02
        "03" -> R.string.state_03
        "04" -> R.string.state_04
        "05" -> R.string.state_05
        "06" -> R.string.state_06
        "07" -> R.string.state_07
        "08" -> R.string.state_08
        "09" -> R.string.state_09
        "10" -> R.string.state_10
        "11" -> R.string.state_11
        "12" -> R.string.state_12
        "13" -> R.string.state_13
        "14" -> R.string.state_14
        "15" -> R.string.state_15
        "16" -> R.string.state_16
        else -> return id
    }
    return stringResource(name)
}
