package dev.hdytrfli.onigiri.ui.utils

import androidx.compose.foundation.layout.height
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * The pull-to-refresh overscroll distance. [PullToRefreshState.distanceFraction] reaches 1 at the
 * refresh threshold, so it can drive real content movement and backdrop growth without a second
 * gesture detector. Beyond the threshold movement continues with heavier resistance.
 */
class AppPullOverscroll
internal constructor(
    private val state: PullToRefreshState,
    private val maxDistance: Dp = 88.dp,
) {
    /** 0 at rest, 1 at the refresh threshold, >1 while pulled past it. */
    val fraction: Float
        get() = state.distanceFraction.coerceAtLeast(0f)

    /** Current pull distance in pixels, damped past the threshold. */
    fun offsetPx(density: Float): Float {
        val f = fraction
        if (f <= 0f) return 0f
        val damped = if (f <= 1f) f else 1f + (f - 1f) * 0.35f
        return damped.coerceAtMost(1.6f) * maxDistance.value * density
    }
}

/** Available inside [AppPullToRefreshBox] so backdrops can grow with the pull. */
val LocalAppPullOverscroll = compositionLocalOf<AppPullOverscroll?> { null }

/**
 * Gives a composable its [baseHeight] plus the current pull overscroll distance, measured in the
 * layout pass so the backdrop re-crops taller and everything below it moves down. Pair with a
 * pull-to-refresh container using `translateContent = false` so the pull isn't applied twice.
 */
@Composable
fun Modifier.pullOverscrollHeight(baseHeight: Dp): Modifier {
    val overscroll = LocalAppPullOverscroll.current ?: return height(baseHeight)
    return layout { measurable, constraints ->
        val target =
            (baseHeight.roundToPx() + overscroll.offsetPx(density).roundToInt()).coerceAtLeast(0)
        val placeable = measurable.measure(constraints.copy(minHeight = target, maxHeight = target))
        layout(placeable.width, target) { placeable.place(0, 0) }
    }
}
