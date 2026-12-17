package dev.hdytrfli.onigiri.ui.components

import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Shared label/sublabel typography: a tight line height and one fixed gutter between a primary
 * label and the secondary line beneath it, no matter which screen or component draws the pair.
 */
object LabelSublabelDefaults {
    val Gutter = 2.dp
    val Gap = Modifier.height(Gutter)
}

/** Compact line height for a label sitting directly above a sublabel. */
fun TextStyle.asLabelStyle(): TextStyle = copy(lineHeight = (fontSize.value * 1.25f).sp)

/** Compact line height for a sublabel sitting directly below a label. */
fun TextStyle.asSublabelStyle(): TextStyle = copy(lineHeight = (fontSize.value * 1.25f).sp)
