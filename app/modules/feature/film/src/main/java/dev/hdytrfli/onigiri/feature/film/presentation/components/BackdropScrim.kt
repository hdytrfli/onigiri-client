package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** Fraction of the backdrop that stays completely clear at the top. */
private const val SCRIM_CLEAR_TOP = 0.26f

/** Samples per curve; enough to make the eased stops visually indistinguishable from a bezier. */
private const val SCRIM_STEPS = 28

/**
 * Soft ease-out bezier: the dark area starts a little earlier and holds towards the bottom, while
 * keeping the mid-tones from getting heavy.
 */
private val ScrimCurve = CubicBezierEasing(0.3f, 0.35f, 0.35f, 1f)

/**
 * Masks the artwork into the page background. Portrait uses only the bottom fade; landscape also
 * fades from the left so the bottom-left title area keeps contrast while the top-right stays clear.
 * The bottom scrim follows an eased bezier curve sampled into gradient stops, so the darker area is
 * taller and smoother for text readability.
 */
fun Modifier.backdropScrim(background: Color, wide: Boolean): Modifier = drawWithCache {
    val verticalBrush =
        Brush.verticalGradient(
            *scrimStops(background, clearTop = SCRIM_CLEAR_TOP, endAlpha = 1f),
            startY = 0f,
            endY = size.height,
        )
    val horizontalBrush =
        if (wide) {
            Brush.horizontalGradient(
                0f to background,
                0.35f to background.copy(alpha = 0.65f),
                1f to Color.Transparent,
                startX = 0f,
                endX = size.width,
            )
        } else {
            null
        }
    onDrawWithContent {
        drawContent()
        if (horizontalBrush != null) {
            drawRect(horizontalBrush, topLeft = Offset.Zero, size = Size(size.width, size.height))
        }
        drawRect(verticalBrush, topLeft = Offset.Zero, size = Size(size.width, size.height))
    }
}

private fun scrimStops(
    background: Color,
    clearTop: Float,
    endAlpha: Float,
): Array<Pair<Float, Color>> {
    val stops = ArrayList<Pair<Float, Color>>(SCRIM_STEPS + 2)
    stops += 0f to Color.Transparent
    stops += clearTop to Color.Transparent
    for (step in 1..SCRIM_STEPS) {
        val t = step.toFloat() / SCRIM_STEPS
        val eased = ScrimCurve.transform(t)
        val alpha = (eased * endAlpha).coerceIn(0f, 1f)
        val position = clearTop + (1f - clearTop) * t
        stops += position to background.copy(alpha = alpha)
    }
    return stops.toTypedArray()
}
