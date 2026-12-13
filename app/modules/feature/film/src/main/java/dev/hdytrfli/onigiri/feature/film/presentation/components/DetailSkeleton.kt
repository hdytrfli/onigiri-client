package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.HeaderRailHeight
import dev.hdytrfli.onigiri.ui.utils.LocalBackdropRatios
import dev.hdytrfli.onigiri.ui.utils.LocalTitleImageConfig

enum class SkeletonKind {
    MOVIE,
    SHOW,
    SEASON,
    EPISODE,
    BOOK,
}

/** A silhouette of a detail page, matching the real header geometry so content doesn't jump. */
@Composable
fun DetailSkeleton(kind: SkeletonKind) {
    val transition = rememberInfiniteTransition(label = "detail-skeleton")
    val alpha by
        transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.7f,
            animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
            label = "shimmer",
        )
    val shape = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha)

    val config = LocalConfiguration.current
    val wide = config.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val headerHeight = config.screenHeightDp.dp * LocalBackdropRatios.current.heightFraction()
    val titleConfig = LocalTitleImageConfig.current
    val fraction =
        when {
            config.smallestScreenWidthDp >= 600 -> titleConfig.tabletWidth
            config.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE ->
                titleConfig.landscapeWidth
            else -> titleConfig.portraitWidth
        }
    val titleWidth = (config.screenWidthDp * fraction).dp
    val gutter = MaterialTheme.spacings.gutter

    Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        Box(modifier = Modifier.fillMaxWidth().height(headerHeight)) {
            Box(modifier = Modifier.fillMaxWidth().height(headerHeight).background(shape))
            Column(
                modifier =
                    Modifier.align(if (wide) Alignment.BottomStart else Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(
                            start = gutter,
                            end = gutter,
                            bottom = HeaderRailHeight + 64.dp,
                        ),
                horizontalAlignment = if (wide) Alignment.Start else Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier =
                        Modifier.width(titleWidth)
                            .height(titleWidth * 0.45f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(shape)
                )
                Spacer(Modifier.height(MaterialTheme.spacings.small))
                Box(
                    modifier =
                        Modifier.width(titleWidth * 0.9f)
                            .height(16.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(shape)
                )
                Spacer(Modifier.height(MaterialTheme.spacings.small))
                Row {
                    repeat(3) {
                        Box(
                            modifier =
                                Modifier.width(68.dp)
                                    .height(24.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(shape)
                        )
                        Spacer(Modifier.width(MaterialTheme.spacings.small))
                    }
                }
                Spacer(Modifier.height(MaterialTheme.spacings.default))
                Row {
                    Box(
                        modifier =
                            Modifier.width(150.dp)
                                .height(48.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(shape)
                    )
                    Spacer(Modifier.width(MaterialTheme.spacings.small))
                    Box(modifier = Modifier.size(48.dp).clip(CircleShape).background(shape))
                }
            }
            Row(
                modifier =
                    Modifier.align(if (wide) Alignment.BottomStart else Alignment.BottomCenter)
                        .padding(start = gutter, bottom = 12.dp),
                horizontalArrangement =
                    androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
            ) {
                repeat(6) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(shape))
                }
            }
        }

        Column(modifier = Modifier.padding(gutter)) {
            Box(
                modifier =
                    Modifier.width(120.dp)
                        .height(20.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(shape)
            )
            Spacer(Modifier.height(MaterialTheme.spacings.small))
            repeat(3) {
                Box(
                    modifier =
                        Modifier.fillMaxWidth()
                            .height(16.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(shape)
                )
                Spacer(Modifier.height(8.dp))
            }
        }

        SkeletonSections(kind = kind, shape = shape, gutter = gutter)
    }
}

@Composable
private fun SkeletonSections(
    kind: SkeletonKind,
    shape: androidx.compose.ui.graphics.Color,
    gutter: androidx.compose.ui.unit.Dp,
) {
    when (kind) {
        SkeletonKind.MOVIE,
        SkeletonKind.SHOW,
        SkeletonKind.EPISODE -> {
            Spacer(Modifier.height(MaterialTheme.spacings.medium))
            SkeletonLabel(width = 160.dp, shape = shape, gutter = gutter)
            Row(
                modifier = Modifier.padding(horizontal = gutter),
                horizontalArrangement =
                    androidx.compose.foundation.layout.Arrangement.spacedBy(
                        MaterialTheme.spacings.small
                    ),
            ) {
                repeat(4) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(modifier = Modifier.size(72.dp).clip(CircleShape).background(shape))
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier =
                                Modifier.width(64.dp)
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(shape)
                        )
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier =
                                Modifier.width(48.dp)
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(shape)
                        )
                    }
                    Spacer(Modifier.width(MaterialTheme.spacings.small))
                }
            }
            if (kind == SkeletonKind.MOVIE || kind == SkeletonKind.SHOW) {
                Spacer(Modifier.height(MaterialTheme.spacings.medium))
                SkeletonLabel(width = 200.dp, shape = shape, gutter = gutter)
                Row(
                    modifier = Modifier.padding(horizontal = gutter),
                    horizontalArrangement =
                        androidx.compose.foundation.layout.Arrangement.spacedBy(
                            MaterialTheme.spacings.small
                        ),
                ) {
                    repeat(3) {
                        Box(
                            modifier =
                                Modifier.width(120.dp)
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(shape)
                        )
                        Spacer(Modifier.width(MaterialTheme.spacings.small))
                    }
                }
            }
        }
        SkeletonKind.SEASON -> {
            repeat(2) {
                Spacer(Modifier.height(MaterialTheme.spacings.medium))
                Row(
                    modifier = Modifier.padding(horizontal = gutter),
                    horizontalArrangement =
                        androidx.compose.foundation.layout.Arrangement.spacedBy(
                            MaterialTheme.spacings.small
                        ),
                ) {
                    repeat(2) {
                        Box(
                            modifier =
                                Modifier.width(160.dp)
                                    .height(110.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(shape)
                        )
                        Spacer(Modifier.width(MaterialTheme.spacings.small))
                    }
                }
            }
        }
        SkeletonKind.BOOK -> {
            Spacer(Modifier.height(MaterialTheme.spacings.medium))
            SkeletonLabel(width = 140.dp, shape = shape, gutter = gutter)
            Row(
                modifier = Modifier.padding(horizontal = gutter),
                horizontalArrangement =
                    androidx.compose.foundation.layout.Arrangement.spacedBy(
                        MaterialTheme.spacings.small
                    ),
            ) {
                repeat(4) {
                    Box(modifier = Modifier.size(72.dp).clip(CircleShape).background(shape))
                    Spacer(Modifier.width(MaterialTheme.spacings.small))
                }
            }
        }
    }
    Spacer(Modifier.height(80.dp))
}

@Composable
private fun SkeletonLabel(
    width: androidx.compose.ui.unit.Dp,
    shape: androidx.compose.ui.graphics.Color,
    gutter: androidx.compose.ui.unit.Dp,
) {
    Box(
        modifier =
            Modifier.padding(horizontal = gutter)
                .width(width)
                .height(20.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(shape)
    )
}
