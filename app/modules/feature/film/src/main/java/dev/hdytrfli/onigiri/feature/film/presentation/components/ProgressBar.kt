package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.ui.preview.dummyMovie
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme
import dev.hdytrfli.onigiri.ui.utils.AppMotion

@Composable
fun ProgressBar(item: FindroidItem, modifier: Modifier = Modifier) {
    val fraction =
        if (item.runtimeTicks > 0) {
            (item.playbackPositionTicks.toFloat() / item.runtimeTicks).coerceIn(0f, 1f)
        } else {
            0f
        }
    val animatedFraction by
        animateFloatAsState(
            targetValue = fraction,
            animationSpec = AppMotion.defaultSpatial(),
            label = "progressFraction",
        )
    Box(modifier = modifier.fillMaxWidth().height(4.dp)) {
        Box(
            modifier =
                Modifier.fillMaxWidth()
                    .height(4.dp)
                    // Scale from the start edge in the graphics layer, so the fill animates without
                    // relayout or recomposition on every frame.
                    .graphicsLayer {
                        scaleX = animatedFraction
                        transformOrigin = TransformOrigin(0f, 0.5f)
                    }
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(MaterialTheme.colorScheme.primary)
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ProgressBarPreview() {
    FindroidTheme { ProgressBar(item = dummyMovie) }
}
