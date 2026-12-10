package dev.hdytrfli.onigiri.ui.utils

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp

/**
 * Backdrop sizing. The whole header (artwork + title + facts + badges + actions) takes a share of
 * the screen height, so the sections below always start at the same place. The player sheet keeps
 * an aspect ratio.
 */
data class BackdropRatios(
    /** Share of the screen height used by the whole header in portrait. */
    val portraitHeightFraction: Float = 0.60f,
    /** Share of the screen height used by the whole header in landscape. */
    val landscapeHeightFraction: Float = 0.75f,
    val playerSheet: Float = 1.3333334f,
)

val LocalBackdropRatios = compositionLocalOf { BackdropRatios() }

/**
 * Height available for the title/facts/buttons block inside the current header, after its insets.
 * Titles size themselves against it so the whole block always stays inside the percentage.
 */
val LocalBackdropContentHeight = compositionLocalOf<Dp> { Dp.Infinity }
