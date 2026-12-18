package dev.hdytrfli.onigiri.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.min

/**
 * Shared animated page indicator: each dot's width and colour follow [position] continuously, so
 * the active pill grows while the page is being dragged or auto-scrolled rather than only after the
 * page commits. [position] may be fractional and wraps around the ends of the row.
 */
@Composable
fun PageDots(
    count: Int,
    position: Float,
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
        horizontalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { index ->
            val rawDistance = abs(position - index)
            val distance = min(rawDistance, count - rawDistance)
            val active = (1f - distance).coerceIn(0f, 1f)
            val width = inactiveSize + (activeWidth - inactiveSize) * active
            val dotColor = lerp(inactiveColor, activeColor, active)
            Box(
                modifier =
                    Modifier.height(inactiveSize)
                        .width(width)
                        .clip(CircleShape)
                        .background(dotColor)
            )
        }
    }
}
