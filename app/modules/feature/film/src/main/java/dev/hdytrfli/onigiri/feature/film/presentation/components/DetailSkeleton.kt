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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.ui.theme.spacings

/**
 * A silhouette of a detail page, shown while its first data arrives. The shapes match the real
 * header so the page doesn't jump when content replaces them.
 */
@Composable
fun DetailSkeleton() {
    val transition = rememberInfiniteTransition(label = "detail-skeleton")
    val alpha by
        transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.7f,
            animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
            label = "shimmer",
        )
    val shape = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha)
    val config = androidx.compose.ui.platform.LocalConfiguration.current
    val headerHeight =
        config.screenHeightDp.dp *
            dev.hdytrfli.onigiri.ui.utils.LocalBackdropRatios.current.heightFraction()

    Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        Box(modifier = Modifier.fillMaxWidth().height(headerHeight).background(shape))
        Column(modifier = Modifier.padding(MaterialTheme.spacings.default)) {
            Box(
                modifier =
                    Modifier.width(220.dp)
                        .height(54.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(shape)
            )
            Spacer(Modifier.height(MaterialTheme.spacings.small))
            Box(
                modifier =
                    Modifier.width(280.dp)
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
            Spacer(Modifier.height(MaterialTheme.spacings.medium))
            Row {
                Box(
                    modifier =
                        Modifier.width(150.dp)
                            .height(48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(shape)
                )
                Spacer(Modifier.width(MaterialTheme.spacings.small))
                Box(
                    modifier =
                        Modifier.size(48.dp).clip(RoundedCornerShape(24.dp)).background(shape)
                )
            }
            Spacer(Modifier.height(MaterialTheme.spacings.large))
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
    }
}
