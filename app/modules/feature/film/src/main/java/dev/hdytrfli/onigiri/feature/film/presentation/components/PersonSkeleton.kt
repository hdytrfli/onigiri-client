package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import dev.hdytrfli.onigiri.ui.components.SkeletonBox
import dev.hdytrfli.onigiri.ui.components.SkeletonCardShape
import dev.hdytrfli.onigiri.ui.components.SkeletonStyle
import dev.hdytrfli.onigiri.ui.components.rememberSkeletonStyle
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.GridSize
import dev.hdytrfli.onigiri.ui.utils.LocalGridGap
import dev.hdytrfli.onigiri.ui.utils.gridColumns
import dev.hdytrfli.onigiri.ui.utils.rememberSafePadding

private val OverviewLineWidths = listOf(0.95f, 0.9f, 0.55f)

/**
 * A silhouette of the person page: the shared [PersonProfileSkeleton] mirrors the backdrop-led
 * header (backdrop, portrait, name, fact cards and known-for strip) in portrait and wide layouts,
 * followed by the overview placeholder and the starred-in sections as poster/thumbnail grid rows.
 * Mirrors PersonScreen's real spacing so the content settles in without jumping.
 */
@Composable
fun PersonSkeleton(modifier: Modifier = Modifier) {
    val safePadding = rememberSafePadding()
    val wide =
        currentWindowAdaptiveInfo()
            .windowSizeClass
            .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
    val paddingStart = safePadding.start + MaterialTheme.spacings.gutter
    val paddingTop =
        safePadding.top + MaterialTheme.spacings.gutter + 48.dp + MaterialTheme.spacings.gutter
    val paddingEnd = safePadding.end + MaterialTheme.spacings.gutter
    val itemsPadding = PaddingValues(start = paddingStart, end = paddingEnd)

    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        PersonProfileSkeleton(
            topPadding = paddingTop,
            contentPadding = itemsPadding,
            wideLayout = wide,
        )
        PersonBodySkeleton(includeBottomPadding = true)
    }
}

/** Placeholder for the overview and filmography sections under a cached person header. */
@Composable
fun PersonBodySkeleton(
    modifier: Modifier = Modifier,
    includeBottomPadding: Boolean = false,
) {
    val skeleton = rememberSkeletonStyle()
    val safePadding = rememberSafePadding()
    val paddingStart = safePadding.start + MaterialTheme.spacings.gutter
    val paddingEnd = safePadding.end + MaterialTheme.spacings.gutter
    val paddingBottom =
        if (includeBottomPadding) {
            safePadding.bottom + MaterialTheme.spacings.gutter
        } else {
            0.dp
        }
    val itemsPadding = PaddingValues(start = paddingStart, end = paddingEnd)
    val gap = LocalGridGap.current

    Column(modifier = modifier.fillMaxWidth()) {
        // Matches the overview shown between the profile header and the filmography sections.
        Column(
            modifier = Modifier.fillMaxWidth().padding(itemsPadding),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
        ) {
            repeat(OverviewLineWidths.size) { index ->
                SkeletonBox(
                    modifier = Modifier.fillMaxWidth(OverviewLineWidths[index]).height(14.dp),
                    style = skeleton,
                )
            }
        }

        Spacer(Modifier.height(MaterialTheme.spacings.default))

        Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.default)) {
            PersonSectionSkeleton(
                titleWidth = 68.dp,
                thumbnail = false,
                itemsPadding = itemsPadding,
                gap = gap,
                skeleton = skeleton,
            )
            PersonSectionSkeleton(
                titleWidth = 60.dp,
                thumbnail = false,
                itemsPadding = itemsPadding,
                gap = gap,
                skeleton = skeleton,
            )
            PersonSectionSkeleton(
                titleWidth = 88.dp,
                thumbnail = true,
                itemsPadding = itemsPadding,
                gap = gap,
                skeleton = skeleton,
            )
        }

        Spacer(Modifier.height(paddingBottom))
    }
}

/** Mirrors PersonSection: a title line over a full-width grid row of poster/thumbnail cards. */
@Composable
private fun PersonSectionSkeleton(
    titleWidth: Dp,
    thumbnail: Boolean,
    itemsPadding: PaddingValues,
    gap: Dp,
    skeleton: SkeletonStyle,
) {
    val columns =
        gridColumns(if (thumbnail) GridSize.THUMBNAIL else GridSize.POSTER).coerceAtLeast(1)
    Column(modifier = Modifier.fillMaxWidth()) {
        SkeletonBox(
            modifier = Modifier.padding(itemsPadding).width(titleWidth).height(20.dp),
            style = skeleton,
        )
        Spacer(Modifier.height(MaterialTheme.spacings.extraSmall))
        Row(
            modifier = Modifier.fillMaxWidth().padding(itemsPadding),
            horizontalArrangement = Arrangement.spacedBy(gap),
        ) {
            repeat(columns) {
                Column(modifier = Modifier.weight(1f)) {
                    SkeletonBox(
                        modifier =
                            Modifier.fillMaxWidth().aspectRatio(if (thumbnail) 1.7f else 0.66f),
                        style = skeleton,
                        shape = SkeletonCardShape,
                    )
                    Spacer(Modifier.height(MaterialTheme.spacings.extraSmall))
                    SkeletonBox(
                        modifier = Modifier.fillMaxWidth(0.8f).height(14.dp),
                        style = skeleton,
                    )
                    if (thumbnail) {
                        Spacer(Modifier.height(MaterialTheme.spacings.extraSmall))
                        SkeletonBox(
                            modifier = Modifier.fillMaxWidth(0.6f).height(12.dp),
                            style = skeleton,
                        )
                    }
                }
            }
        }
    }
}
