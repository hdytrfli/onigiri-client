package dev.hdytrfli.onigiri.ui.utils

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Title image sizing, shared by the hero, detail headers, the player overlay and the sheets. */
data class TitleImageConfig(
    val portraitWidth: Float = 0.7f,
    /** Title width on tablets, as a fraction of the screen width. */
    val tabletWidth: Float = 0.5f,
    val landscapeWidth: Float = 0.3f,
    /** Width of the logo in the player overlay, as a fraction of the pixel width. */
    val playerWidth: Float = 0.25f,
    /** Tallest title slot, as a fraction of the screen height. */
    val maxHeightFraction: Float = 0.18f,
    /** The player overlay and sheets use the same rule at this scale. */
    val compactScale: Float = 0.65f,
) {
    /** The slot used on the given screen; [compact] is the smaller player/sheet variant. */
    fun size(
        screenWidthDp: Int,
        screenHeightDp: Int,
        isLandscape: Boolean,
        isTablet: Boolean,
        compact: Boolean = false,
        widthFraction: Float? = null,
        widthOverride: Dp? = null,
    ): TitleLogoSize {
        val fraction =
            widthFraction
                ?: when {
                    // A landscape tablet is nearly as wide as the screen; a 50% logo swamps it.
                    isTablet && isLandscape -> minOf(tabletWidth, TABLET_LANDSCAPE_MAX_WIDTH)
                    isTablet -> tabletWidth
                    isLandscape -> landscapeWidth
                    else -> portraitWidth
                }
        val scale = if (compact) compactScale else 1f
        // An explicit fraction is absolute; the compact scale only applies to the presets.
        val width = if (widthFraction != null) fraction else fraction * scale
        return TitleLogoSize(
            minWidth = widthOverride ?: (screenWidthDp * width).dp,
            maxHeight = (screenHeightDp * maxHeightFraction * scale).dp,
        )
    }
}

/** The one geometry used to display every title logo (and its text fallback). */
data class TitleLogoSize(val minWidth: Dp, val maxHeight: Dp)

@Composable
fun titleLogoSize(
    compact: Boolean = false,
    widthFraction: Float? = null,
    widthOverride: Dp? = null,
): TitleLogoSize {
    val configuration = LocalConfiguration.current
    return LocalTitleImageConfig.current.size(
        screenWidthDp = configuration.screenWidthDp,
        screenHeightDp = configuration.screenHeightDp,
        isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE,
        isTablet = configuration.smallestScreenWidthDp >= TABLET_MIN_WIDTH_DP,
        compact = compact,
        widthFraction = widthFraction,
        widthOverride = widthOverride,
    )
}

private const val TABLET_MIN_WIDTH_DP = 600
private const val TABLET_LANDSCAPE_MAX_WIDTH = 0.25f

val LocalTitleImageConfig = compositionLocalOf { TitleImageConfig() }
