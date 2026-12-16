package dev.hdytrfli.onigiri.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * The app-wide skeleton material. It is intentionally quiet: a flat, very low-contrast tone with no
 * shimmer, morphing or gradient, so placeholders are visible without drawing attention.
 */
@Immutable class SkeletonStyle internal constructor(val base: androidx.compose.ui.graphics.Color)

/** Creates the plain, low-contrast skeleton tone for the current theme. */
@Composable
fun rememberSkeletonStyle(): SkeletonStyle =
    SkeletonStyle(base = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.045f))

/** The default rounded-rectangle skeleton shape. */
val SkeletonLineShape = RoundedCornerShape(8.dp)

/** The rounded shape used for poster/card placeholders. */
val SkeletonCardShape = RoundedCornerShape(10.dp)

/** A flat, low-contrast placeholder clipped to [shape]. */
fun Modifier.skeleton(shape: Shape, style: SkeletonStyle): Modifier =
    clip(shape).background(style.base)

/** The same quiet tone as [skeleton], but as a top-to-bottom backdrop gradient. */
fun Modifier.skeletonBackdrop(style: SkeletonStyle): Modifier = drawBehind {
    drawRect(
        brush =
            Brush.verticalGradient(
                0f to style.base,
                0.55f to style.base.copy(alpha = style.base.alpha * 0.55f),
                1f to Color.Transparent,
            )
    )
}

/** A rectangular skeleton placeholder using the flat shared tone. */
@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    style: SkeletonStyle,
    shape: Shape = SkeletonLineShape,
) {
    Box(modifier = modifier.skeleton(shape, style))
}
