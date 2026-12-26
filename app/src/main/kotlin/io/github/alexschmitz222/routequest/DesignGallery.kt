// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext

/**
 * The building blocks in every form, to check a change of the design; only at the end of the settings of the debug build and
 * English on purpose. New building blocks get a place here.
 */
@Composable
internal fun DesignGallery() {
    val now = LocalContext.current.app.celebrations
    val tick = rememberTick()
    var rank by remember { mutableIntStateOf(3) }
    Column(Modifier.padding(top = Spacing.large), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        Text("Design gallery (debug build)", style = MaterialTheme.typography.titleMedium)
        PillButton("Primary", { now.big(); tick() }, kind = PillKind.Primary, icon = R.drawable.ic_party_popper)
        PillButton("Tonal: small confetti", { now.small() })
        PillButton("Danger", { now.ride() }, kind = PillKind.Danger, icon = R.drawable.ic_car)
        InfoRow(R.drawable.ic_information_outline, "Info row", onClick = {})
        ProgressBar(rank / 6f)
        PillButton("Next rank", { rank = (rank + 1) % 7 })
        RankRoad(rank, listOf(0, 10, 50, 200, 500, 2000, 10_000).map { "from $it km" }, 0.4f, "120 km to go".takeIf { rank < 6 })
    }
}
