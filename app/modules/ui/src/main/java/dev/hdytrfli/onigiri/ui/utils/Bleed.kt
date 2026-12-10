package dev.hdytrfli.onigiri.ui.utils

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The width the navigation rail reserves beside the page. Headers use it to bleed under the rail,
 * so their artwork still centres on the whole screen while the rest of the page stays clear of it.
 */
val LocalContentStartBleed = compositionLocalOf { 0.dp }

/**
 * Expands this element to the left by [bleed], keeping its right edge where it was. The element
 * draws underneath whatever sits on that edge (the floating navigation rail).
 */
fun Modifier.bleedStart(bleed: Dp): Modifier {
    if (bleed <= 0.dp) return this
    return layout { measurable, constraints ->
        val extra = bleed.roundToPx()
        val placeable =
            measurable.measure(constraints.copy(maxWidth = constraints.maxWidth + extra))
        layout(constraints.maxWidth, placeable.height) { placeable.place(-extra, 0) }
    }
}
