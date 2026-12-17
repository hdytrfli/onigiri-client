package dev.hdytrfli.onigiri.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

@Composable
fun FindroidTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkScheme, shapes = shapes, typography = GeistTypography) {
        CompositionLocalProvider(
            LocalContentColor provides contentColorFor(MaterialTheme.colorScheme.background),
            LocalSpacings provides Spacings,
            // The app uses its own press feedback (scale/highlight), never a ripple.
            LocalRippleConfiguration provides null,
        ) {
            content()
        }
    }
}
