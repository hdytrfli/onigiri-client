package dev.hdytrfli.onigiri.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.ui.utils.AppMotion

/**
 * Shared animated page indicator: the active dot stretches into a pill with a spring, its colour
 * eases in, and it does a small pop when selected. The width change animates the layout too, so the
 * remaining dots glide aside rather than jumping.
 */
@Composable
fun PageDots(
    count: Int,
    current: Int,
    modifier: Modifier = Modifier,
    inactiveSize: Dp = 8.dp,
    activeWidth: Dp = 18.dp,
    spacing: Dp = 6.dp,
    activeColor: Color = MaterialTheme.colorScheme.onBackground,
    inactiveColor: Color = activeColor.copy(alpha = 0.35f),
) {
    if (count <= 1) return
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { index ->
            val selected = index == current
            val width by
                animateDpAsState(
                    targetValue = if (selected) activeWidth else inactiveSize,
                    animationSpec = AppMotion.fastSpatial(),
                    label = "pageDotWidth",
                )
            val dotColor by
                animateColorAsState(
                    targetValue = if (selected) activeColor else inactiveColor,
                    animationSpec = AppMotion.defaultEffects(),
                    label = "pageDotColor",
                )
            val pop = remember { Animatable(1f) }
            LaunchedEffect(selected) {
                if (selected) {
                    pop.snapTo(0.76f)
                    pop.animateTo(1f, animationSpec = AppMotion.defaultSpatial())
                }
            }
            Box(
                modifier =
                    Modifier.graphicsLayer {
                            scaleX = pop.value
                            scaleY = pop.value
                        }
                        .height(inactiveSize)
                        .width(width)
                        .clip(CircleShape)
                        .background(dotColor)
            )
        }
    }
}
