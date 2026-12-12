package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import dev.hdytrfli.onigiri.ui.utils.LocalHeaderWide

/** Header content sits bottom-left in landscape and bottom-centre otherwise. */
@Composable
fun BoxScope.headerContentModifier(paddingStart: Dp, paddingEnd: Dp): Modifier =
    Modifier.align(if (LocalHeaderWide.current) Alignment.BottomStart else Alignment.BottomCenter)
        .padding(start = paddingStart, end = paddingEnd)

/** Matching horizontal alignment for the header's content column. */
@Composable
fun headerHorizontalAlignment(): Alignment.Horizontal =
    if (LocalHeaderWide.current) Alignment.Start else Alignment.CenterHorizontally
