package dev.hdytrfli.onigiri.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.core.R as CoreR

/**
 * The app's only loading symbol for buttons, tiles and other action slots: a compact spinning
 * Lucide loader-circle. Page-level loading always uses skeletons, never a full-page spinner.
 */
@Composable
fun AppRotatingLoader(
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
    contentDescription: String? = null,
) {
    val rotation by
        rememberInfiniteTransition(label = "rotating-loader")
            .animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing)),
                label = "rotating-loader-angle",
            )
    Icon(
        painter = painterResource(CoreR.drawable.ic_loader_circle),
        contentDescription = contentDescription,
        tint = color,
        modifier = modifier.size(22.dp).rotate(rotation),
    )
}
