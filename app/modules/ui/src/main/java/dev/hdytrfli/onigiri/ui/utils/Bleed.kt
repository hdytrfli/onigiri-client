package dev.hdytrfli.onigiri.ui.utils

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Width of the floating navigation rail that overlaps the page. Content that must stay readable
 * reserves it ([rememberSafePadding]), while full-bleed artwork simply draws underneath it.
 */
val LocalFloatingRailWidth = compositionLocalOf<Dp> { 0.dp }

/** Whether episode headers use the series backdrop instead of the episode still. */
val LocalEpisodeShowBackdrop = compositionLocalOf { false }
