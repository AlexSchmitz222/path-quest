// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.pathquest

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Steps one after the other, each on a page of its own: the frame of the introduction and of the guide [HowTo]. Swiping and the
 * buttons both move between them. [onNext] is the button at the bottom, which says [done] on the last step; [onSkip] is "Skip" on
 * every other one. Back goes one step back and, on the first one, skips too if [closesOnBack].
 */
@Composable
internal fun StepPager(
    pager: PagerState,
    title: @Composable (Int) -> String,
    @StringRes done: Int,
    closesOnBack: Boolean,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    content: @Composable (Int) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val page = pager.currentPage.coerceAtMost(pager.pageCount - 1)
    val last = page == pager.pageCount - 1
    val back: () -> Unit = { scope.launch { pager.animateScrollToPage(page - 1) } }
    BackHandler(page > 0 || closesOnBack) { if (page > 0) back() else onSkip() }

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding()) {
            Row(
                Modifier.pageWidth().heightIn(min = 56.dp).padding(horizontal = Spacing.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.weight(1f))
                if (!last) PillButton(stringResource(R.string.onboarding_skip), onSkip, Modifier)
            }
            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.Top) { content(it) }
            StepDots(
                { pager.currentPage + pager.currentPageOffsetFraction }, pager.pageCount,
                stringResource(R.string.onboarding_step, page + 1, pager.pageCount, title(page)),
                Modifier.align(Alignment.CenterHorizontally).padding(top = Spacing.medium),
            )
            Row(Modifier.pageWidth().padding(Spacing.medium), verticalAlignment = Alignment.CenterVertically) {
                if (page > 0) PillButton(stringResource(R.string.back), back, Modifier)
                Spacer(Modifier.weight(1f))
                PillButton(stringResource(if (last) done else R.string.onboarding_next), onNext, Modifier, PillKind.Primary)
            }
        }
    }
}

/** Where in the steps we are: dots for the eye, "Step 2 of 13: …" for screen readers, read out on each change. */
@Composable
private fun StepDots(position: () -> Float, count: Int, label: String, modifier: Modifier) {
    Row(
        modifier.clearAndSetSemantics {
            contentDescription = label
            liveRegion = LiveRegionMode.Polite
        },
        horizontalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        repeat(count) { i ->
            // The dot grows with the swipe itself, not on a timer of its own.
            val near = (1f - abs(i - position())).coerceIn(0f, 1f)
            Box(
                Modifier.height(IntroSizes.dot).width(IntroSizes.dot + IntroSizes.dotStretch * near).background(
                    lerp(MaterialTheme.colorScheme.outlineVariant, MaterialTheme.colorScheme.primary, near), CircleShape,
                ),
            )
        }
    }
}
