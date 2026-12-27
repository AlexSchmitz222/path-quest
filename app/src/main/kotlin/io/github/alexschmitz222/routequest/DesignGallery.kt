// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import io.github.alexschmitz222.routequest.core.Line
import io.github.alexschmitz222.routequest.core.RoadKind
import kotlinx.coroutines.launch

/**
 * The building blocks in every form, to check a change of the design; a page of the settings in debug builds only, its content
 * English on purpose. New building blocks get a place here.
 */
@Composable
internal fun DesignGallery() {
    val now = LocalContext.current.app.celebrations
    val scope = rememberCoroutineScope()
    val tick = rememberTick()
    var rank by remember { mutableIntStateOf(3) }
    var shown by remember { mutableIntStateOf(3) }
    val app = LocalContext.current.app
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        PillButton("Primary", { now.big(); tick() }, kind = PillKind.Primary, icon = R.drawable.ic_party_popper)
        PillButton("Tonal: small confetti", { now.small() })
        PillButton("Glow", { now.glow() })
        PillButton("Great glow", { now.glow(great = true) }, kind = PillKind.Danger, icon = R.drawable.ic_image_filter_hdr)
        InfoRow(R.drawable.ic_information_outline, "Info row", onClick = {})
        ProgressBar(rank / 6f)
        PillButton("Next rank", { rank = (rank + 1) % 7 })
        val share = if (rank < 6) 0.4f else 1f
        RankView(rank, share, "140 km collected", "120 km to go".takeIf { rank < 6 }, shown, { shown = it })
        // Until the recording settings exist.
        PillButton("Save tracks: ${app.settings.saveTracks}", { app.saveTracks(!app.settings.saveTracks) })
        // Until the page "Record" exists (package 11).
        val context = LocalContext.current
        val recording = app.recording
        PillButton("Start recording", {
            scope.launch {
                // An interrupted one is resumed, so that this can be tried too.
                val interrupted = app.read(null) { app.store.openRecording() } != null
                RecordingService.start(context, resume = interrupted)
            }
        })
        PillButton("Stop recording", { RecordingService.stop(context) })
        Text(
            "active ${recording.active}, ${recording.phase}, ${recording.meters.toInt()} m, ${recording.seconds} s, " +
                "reception ${recording.reception}, problem ${recording.problem}, result ${recording.result}",
        )
        // Something to look at on the map; needs the roads of Miesbach (09182) and Munich (09162).
        PillButton("Collect a sample", {
            scope.launch {
                app.read(null) { app.book.add(app.sample()) }?.let(app::celebrate)
            }
        })
    }
}

/** Every fifth named street of Miesbach and every other edge of the main streets of Munich. Reads road files. */
private fun RouteQuestApp.sample(): Map<String, Set<Line>> {
    val result = HashMap<String, Set<Line>>()
    library.file("09182")?.let { file ->
        val named = file.countedPieces().filter { it.kind == RoadKind.STREET && it.street != null }
        val streets = named.groupBy { it.municipality to it.street }.values.filterIndexed { i, _ -> i % 5 == 0 }
        result["09182"] = streets.flatten().mapTo(HashSet()) { file.line(it.id) }
    }
    library.file("09162")?.let { file ->
        val main = (0 until file.edgeCount).filter { file.kind(it) == RoadKind.STREET && file.major(it) && !file.beside(it) }
        result["09162"] = main.filterIndexed { i, _ -> i % 2 == 0 }.flatMap { file.pieces(it) }.mapTo(HashSet()) { file.line(it) }
    }
    return result
}
