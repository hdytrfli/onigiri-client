package dev.hdytrfli.onigiri.ui.utils

import androidx.compose.runtime.compositionLocalOf

/** Title image sizing (fractions of screen width), applied to detail-page title logos. */
data class TitleImageConfig(
    val portraitWidth: Float = 0.7f,
    /** Title width on tablets, as a fraction of the short side. */
    val tabletWidth: Float = 0.5f,
    val landscapeWidth: Float = 0.3f,
    val playerWidth: Float = 0.2f,
)

val LocalTitleImageConfig = compositionLocalOf { TitleImageConfig() }
