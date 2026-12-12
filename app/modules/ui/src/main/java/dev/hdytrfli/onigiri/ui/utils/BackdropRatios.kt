package dev.hdytrfli.onigiri.ui.utils

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp

/**
 * Backdrop sizing. The whole header (artwork + title + facts + badges + actions) takes a share of
 * the screen height, so the sections below always start at the same place. The player sheet keeps
 * an aspect ratio.
 */
data class BackdropRatios(
    /** Share of the screen height used by the whole header in portrait. */
    val portraitHeightFraction: Float = 0.65f,
    /** Share of the screen height used by the whole header in landscape on a phone. */
    val landscapePhoneHeightFraction: Float = 1f,
    /** Share of the screen height used by the whole header in landscape on a tablet. */
    val landscapeTabletHeightFraction: Float = 0.80f,
    val playerSheet: Float = 1.3333334f,
) {
    /** The height share for the current orientation and screen size. */
    @Composable
    fun heightFraction(): Float {
        val configuration = LocalConfiguration.current
        val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        return when {
            !isLandscape -> portraitHeightFraction
            configuration.smallestScreenWidthDp >= TABLET_MIN_WIDTH_DP ->
                landscapeTabletHeightFraction
            else -> landscapePhoneHeightFraction
        }
    }
}

private const val TABLET_MIN_WIDTH_DP = 600

val LocalBackdropRatios = compositionLocalOf { BackdropRatios() }

/**
 * The gap under the actions in a header, shared by the home hero and detail pages so the action row
 * sits at the same height on both screens.
 */
val HeaderRailHeight = 40.dp

/** Whether the extra media details block is shown on item pages. */
val LocalShowMediaDetails = compositionLocalOf { false }

/** Whether image search includes every language instead of the metadata language only. */
val LocalImageSearchAllLanguages = compositionLocalOf { false }

/** True on landscape headers: title/facts/buttons sit at the bottom-left instead of centred. */
val LocalHeaderWide = compositionLocalOf { false }
