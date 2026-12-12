package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Masks the artwork into the page background. Portrait uses only the bottom fade; landscape also
 * fades from the left so the bottom-left title area keeps contrast while the top-right stays clear.
 */
fun Modifier.backdropScrim(background: Color, wide: Boolean): Modifier = drawWithContent {
    drawContent()
    if (wide) {
        drawRect(
            brush =
                Brush.horizontalGradient(
                    0f to background,
                    0.35f to background.copy(alpha = 0.65f),
                    1f to Color.Transparent,
                    startX = 0f,
                    endX = size.width,
                )
        )
    }
    drawRect(
        brush =
            Brush.verticalGradient(
                0f to Color.Transparent,
                0.35f to Color.Transparent,
                0.8f to background.copy(alpha = 0.75f),
                1f to background,
                startY = 0f,
                endY = size.height,
            )
    )
}
