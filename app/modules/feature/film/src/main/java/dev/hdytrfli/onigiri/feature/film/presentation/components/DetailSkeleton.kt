package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.ui.theme.LocalContentSpacingScale
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.GridSize
import dev.hdytrfli.onigiri.ui.utils.HeaderRailHeight
import dev.hdytrfli.onigiri.ui.utils.LocalBackdropRatios
import dev.hdytrfli.onigiri.ui.utils.gridColumns
import dev.hdytrfli.onigiri.ui.utils.pullOverscrollHeight

enum class SkeletonKind {
    MOVIE,
    SHOW,
    SEASON,
    EPISODE,
    BOOK,
}

private val LineShape = RoundedCornerShape(8.dp)
private val CardShape = RoundedCornerShape(10.dp)
private val BadgeShape = RoundedCornerShape(percent = 50)

/**
 * A silhouette of a detail page that mirrors the real layout—header geometry, facts, badges,
 * actions, overview, metadata rows, cast and recommendation rows—so content settles in without
 * jumping. Placeholders are flat and intentionally faint, with no shimmer.
 */
@Composable
fun DetailSkeleton(
    kind: SkeletonKind,
    includeHeader: Boolean = true,
    scrollable: Boolean = true,
) {
    val colors = rememberSkeletonColors()
    val progress = rememberSkeletonProgress()
    val configuration = LocalConfiguration.current
    val wide = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val headerHeight =
        configuration.screenHeightDp.dp * LocalBackdropRatios.current.heightFraction()
    val gutter = MaterialTheme.spacings.gutter
    val spacingScale = LocalContentSpacingScale.current

    Column(
        modifier =
            Modifier.fillMaxWidth()
                .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
    ) {
        if (includeHeader) {
            SkeletonHeader(
                wide = wide,
                headerHeight = headerHeight,
                gutter = gutter,
                colors = colors,
                progress = progress,
            )
        }

        when (kind) {
            SkeletonKind.MOVIE -> {
                SkeletonOverview(
                    colors = colors,
                    progress = progress,
                    gutter = gutter,
                    spacingScale = spacingScale,
                    label = true,
                    lines = 3,
                )
                Spacer(Modifier.height(MaterialTheme.spacings.medium * spacingScale))
                Column(modifier = Modifier.padding(horizontal = gutter)) {
                    SkeletonInfoRows(
                        rows = listOf(64.dp to 140.dp, 76.dp to 120.dp, 64.dp to 160.dp),
                        colors = colors,
                        progress = progress,
                        spacingScale = spacingScale,
                    )
                }
                SkeletonSectionGap(spacingScale)
                SkeletonActorsRow(
                    labelWidth = 150.dp,
                    colors = colors,
                    progress = progress,
                    gutter = gutter,
                )
                SkeletonSectionGap(spacingScale)
                SkeletonPosterRow(
                    labelWidth = 190.dp,
                    colors = colors,
                    progress = progress,
                    gutter = gutter,
                )
            }
            SkeletonKind.SHOW -> {
                SkeletonOverview(
                    colors = colors,
                    progress = progress,
                    gutter = gutter,
                    spacingScale = spacingScale,
                    label = true,
                    lines = 3,
                )
                Spacer(Modifier.height(MaterialTheme.spacings.medium * spacingScale))
                Column(modifier = Modifier.padding(horizontal = gutter)) {
                    SkeletonInfoRows(
                        rows = listOf(64.dp to 140.dp, 76.dp to 120.dp, 64.dp to 160.dp),
                        colors = colors,
                        progress = progress,
                        spacingScale = spacingScale,
                    )
                }
                SkeletonSectionGap(spacingScale)
                SkeletonSeasonsGrid(
                    colors = colors,
                    progress = progress,
                    gutter = gutter,
                )
                SkeletonSectionGap(spacingScale)
                SkeletonActorsRow(
                    labelWidth = 150.dp,
                    colors = colors,
                    progress = progress,
                    gutter = gutter,
                )
                SkeletonSectionGap(spacingScale)
                SkeletonPosterRow(
                    labelWidth = 190.dp,
                    colors = colors,
                    progress = progress,
                    gutter = gutter,
                )
            }
            SkeletonKind.EPISODE -> {
                SkeletonOverview(
                    colors = colors,
                    progress = progress,
                    gutter = gutter,
                    spacingScale = spacingScale,
                    label = true,
                    lines = 3,
                )
                Spacer(Modifier.height(MaterialTheme.spacings.medium * spacingScale))
                Column(modifier = Modifier.padding(horizontal = gutter)) {
                    SkeletonInfoRows(
                        rows = listOf(76.dp to 120.dp, 64.dp to 150.dp),
                        colors = colors,
                        progress = progress,
                        spacingScale = spacingScale,
                    )
                }
                SkeletonSectionGap(spacingScale)
                SkeletonActorsRow(
                    labelWidth = 150.dp,
                    colors = colors,
                    progress = progress,
                    gutter = gutter,
                )
                SkeletonSectionGap(spacingScale)
                SkeletonWideCardsRow(
                    labelWidth = 190.dp,
                    colors = colors,
                    progress = progress,
                    gutter = gutter,
                )
            }
            SkeletonKind.SEASON -> {
                Spacer(Modifier.height(MaterialTheme.spacings.medium * spacingScale))
                Column(modifier = Modifier.padding(horizontal = gutter)) {
                    repeat(3) { index ->
                        Box(
                            modifier =
                                Modifier.fillMaxWidth(if (index == 2) 0.62f else 1f)
                                    .height(16.dp)
                                    .skeleton(LineShape, colors, progress)
                        )
                        if (index < 2) Spacer(Modifier.height(8.dp))
                    }
                }
                SkeletonSectionGap(spacingScale)
                SkeletonEpisodeGrid(
                    colors = colors,
                    progress = progress,
                    gutter = gutter,
                    spacingScale = spacingScale,
                )
            }
            SkeletonKind.BOOK -> {
                Spacer(Modifier.height(MaterialTheme.spacings.small))
                SkeletonOverview(
                    colors = colors,
                    progress = progress,
                    gutter = gutter,
                    spacingScale = spacingScale,
                    label = true,
                    lines = 4,
                )
                Column(
                    modifier =
                        Modifier.padding(horizontal = gutter)
                            .padding(top = MaterialTheme.spacings.medium * spacingScale)
                ) {
                    SkeletonInfoRows(
                        rows = listOf(58.dp to 110.dp, 64.dp to 160.dp, 76.dp to 130.dp),
                        colors = colors,
                        progress = progress,
                        spacingScale = spacingScale,
                    )
                }
                SkeletonSectionGap(spacingScale)
                SkeletonActorsRow(
                    labelWidth = 130.dp,
                    colors = colors,
                    progress = progress,
                    gutter = gutter,
                )
            }
        }
        Spacer(Modifier.height(MaterialTheme.spacings.medium))
    }
}

@Composable
private fun rememberSkeletonColors(): SkeletonColors {
    val base = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.045f)
    return SkeletonColors(base = base, highlight = base)
}

@Composable private fun rememberSkeletonProgress(): State<Float> = remember { mutableStateOf(0f) }

private data class SkeletonColors(val base: Color, val highlight: Color)

/** A flat, low-contrast placeholder - no moving highlight. */
private fun Modifier.skeleton(
    shape: Shape,
    colors: SkeletonColors,
    @Suppress("UNUSED_PARAMETER") progress: State<Float>,
): Modifier = clip(shape).drawBehind { drawRect(colors.base) }

@Composable
private fun SkeletonHeader(
    wide: Boolean,
    headerHeight: Dp,
    gutter: Dp,
    colors: SkeletonColors,
    progress: State<Float>,
) {
    val small = MaterialTheme.spacings.small
    val default = MaterialTheme.spacings.default
    val alignment = if (wide) Alignment.BottomStart else Alignment.BottomCenter
    val horizontal = if (wide) Alignment.Start else Alignment.CenterHorizontally

    Box(modifier = Modifier.fillMaxWidth().pullOverscrollHeight(headerHeight)) {
        Box(
            modifier =
                Modifier.fillMaxSize().drawBehind {
                    drawRect(
                        brush =
                            Brush.verticalGradient(
                                0f to colors.base,
                                0.55f to colors.base.copy(alpha = colors.base.alpha * 0.55f),
                                1f to Color.Transparent,
                            )
                    )
                }
        )
        Column(
            modifier =
                Modifier.align(alignment)
                    .fillMaxWidth()
                    .padding(start = gutter, end = gutter, bottom = HeaderRailHeight),
            horizontalAlignment = horizontal,
        ) {
            Box(
                modifier =
                    Modifier.fillMaxWidth(0.52f).height(16.dp).skeleton(LineShape, colors, progress)
            )
            Spacer(Modifier.height(small))
            Row(
                horizontalArrangement = Arrangement.spacedBy(small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier =
                        Modifier.width(64.dp).height(24.dp).skeleton(BadgeShape, colors, progress)
                )
                Box(
                    modifier =
                        Modifier.width(46.dp).height(24.dp).skeleton(BadgeShape, colors, progress)
                )
                Box(
                    modifier =
                        Modifier.width(58.dp).height(24.dp).skeleton(BadgeShape, colors, progress)
                )
            }
            Spacer(Modifier.height(default))
            Row(
                horizontalArrangement = Arrangement.spacedBy(small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier =
                        Modifier.width(150.dp).height(48.dp).skeleton(BadgeShape, colors, progress)
                )
                Box(modifier = Modifier.size(48.dp).skeleton(CircleShape, colors, progress))
            }
        }
    }
}

@Composable
private fun SkeletonOverview(
    colors: SkeletonColors,
    progress: State<Float>,
    gutter: Dp,
    spacingScale: Float,
    label: Boolean,
    lines: Int,
) {
    Column(modifier = Modifier.padding(horizontal = gutter)) {
        Spacer(Modifier.height(MaterialTheme.spacings.small * spacingScale))
        if (label) {
            Box(
                modifier =
                    Modifier.width(112.dp).height(20.dp).skeleton(LineShape, colors, progress)
            )
            Spacer(Modifier.height(MaterialTheme.spacings.small))
        }
        repeat(lines) { index ->
            Box(
                modifier =
                    Modifier.fillMaxWidth(if (index == lines - 1) 0.62f else 1f)
                        .height(15.dp)
                        .skeleton(LineShape, colors, progress)
            )
            if (index < lines - 1) Spacer(Modifier.height(9.dp))
        }
    }
}

@Composable
private fun SkeletonInfoRows(
    rows: List<Pair<Dp, Dp>>,
    colors: SkeletonColors,
    progress: State<Float>,
    spacingScale: Float,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium * spacingScale)
    ) {
        rows.forEach { (labelWidth, valueWidth) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.width(96.dp)) {
                    Box(
                        modifier =
                            Modifier.width(labelWidth)
                                .height(15.dp)
                                .skeleton(LineShape, colors, progress)
                    )
                }
                Box(
                    modifier =
                        Modifier.width(valueWidth)
                            .height(15.dp)
                            .skeleton(LineShape, colors, progress)
                )
            }
        }
    }
}

@Composable
private fun SkeletonSectionGap(spacingScale: Float) {
    Spacer(Modifier.height(MaterialTheme.spacings.medium * spacingScale))
}

@Composable
private fun SkeletonActorsRow(
    labelWidth: Dp,
    colors: SkeletonColors,
    progress: State<Float>,
    gutter: Dp,
) {
    val small = MaterialTheme.spacings.small
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = gutter)) {
        Box(
            modifier =
                Modifier.width(labelWidth).height(20.dp).skeleton(LineShape, colors, progress)
        )
        Spacer(Modifier.height(small))
        Row(horizontalArrangement = Arrangement.spacedBy(small)) {
            repeat(4) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(modifier = Modifier.size(72.dp).skeleton(CircleShape, colors, progress))
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier =
                            Modifier.width(60.dp)
                                .height(12.dp)
                                .skeleton(LineShape, colors, progress)
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier =
                            Modifier.width(44.dp)
                                .height(11.dp)
                                .skeleton(LineShape, colors, progress)
                    )
                }
            }
        }
    }
}

@Composable
private fun SkeletonPosterRow(
    labelWidth: Dp,
    colors: SkeletonColors,
    progress: State<Float>,
    gutter: Dp,
) {
    val small = MaterialTheme.spacings.small
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = gutter)) {
        Box(
            modifier =
                Modifier.width(labelWidth).height(20.dp).skeleton(LineShape, colors, progress)
        )
        Spacer(Modifier.height(small))
        Row(horizontalArrangement = Arrangement.spacedBy(small)) {
            repeat(3) {
                Box(
                    modifier =
                        Modifier.width(120.dp)
                            .aspectRatio(0.66f)
                            .skeleton(CardShape, colors, progress)
                )
            }
        }
    }
}

/** A standalone poster-row placeholder for detail sections that stream after the main item. */
@Composable
fun DetailPosterRowSkeleton(
    modifier: Modifier = Modifier,
    gutter: Dp = MaterialTheme.spacings.gutter,
) {
    val colors = rememberSkeletonColors()
    val progress = rememberSkeletonProgress()
    // The row's label is drawn in the same geometry as the real section title.
    SkeletonPosterRow(
        labelWidth = 190.dp,
        colors = colors,
        progress = progress,
        gutter = gutter,
    )
}

@Composable
private fun SkeletonSeasonsGrid(
    colors: SkeletonColors,
    progress: State<Float>,
    gutter: Dp,
) {
    val small = MaterialTheme.spacings.small
    val columns = gridColumns(GridSize.POSTER).coerceAtLeast(1)
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = gutter)) {
        Box(modifier = Modifier.width(96.dp).height(20.dp).skeleton(LineShape, colors, progress))
        Spacer(Modifier.height(small))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(small),
        ) {
            repeat(columns) {
                Box(
                    modifier =
                        Modifier.weight(1f).aspectRatio(0.66f).skeleton(CardShape, colors, progress)
                )
            }
        }
    }
}

@Composable
private fun SkeletonWideCardsRow(
    labelWidth: Dp,
    colors: SkeletonColors,
    progress: State<Float>,
    gutter: Dp,
) {
    val small = MaterialTheme.spacings.small
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = gutter)) {
        Box(
            modifier =
                Modifier.width(labelWidth).height(20.dp).skeleton(LineShape, colors, progress)
        )
        Spacer(Modifier.height(small))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(small),
        ) {
            repeat(2) {
                Column(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier =
                            Modifier.fillMaxWidth()
                                .aspectRatio(1.7f)
                                .skeleton(CardShape, colors, progress)
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier =
                            Modifier.fillMaxWidth(0.85f)
                                .height(14.dp)
                                .skeleton(LineShape, colors, progress)
                    )
                    Spacer(Modifier.height(5.dp))
                    Box(
                        modifier =
                            Modifier.fillMaxWidth(0.65f)
                                .height(12.dp)
                                .skeleton(LineShape, colors, progress)
                    )
                }
            }
        }
    }
}

@Composable
private fun SkeletonEpisodeGrid(
    colors: SkeletonColors,
    progress: State<Float>,
    gutter: Dp,
    spacingScale: Float,
) {
    val small = MaterialTheme.spacings.small
    val columns = gridColumns(GridSize.THUMBNAIL).coerceAtLeast(1)
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = gutter),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.default * spacingScale),
    ) {
        repeat(2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(small),
            ) {
                repeat(columns) {
                    Column(modifier = Modifier.weight(1f)) {
                        Box(
                            modifier =
                                Modifier.fillMaxWidth()
                                    .aspectRatio(1.7f)
                                    .skeleton(CardShape, colors, progress)
                        )
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier =
                                Modifier.fillMaxWidth(0.9f)
                                    .height(14.dp)
                                    .skeleton(LineShape, colors, progress)
                        )
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier =
                                Modifier.fillMaxWidth(0.7f)
                                    .height(12.dp)
                                    .skeleton(LineShape, colors, progress)
                        )
                    }
                }
            }
        }
    }
}
