package dev.hdytrfli.onigiri.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.hdytrfli.onigiri.ui.utils.AppMotion

/**
 * Swaps between two icon states with a quick, springy pop: the outgoing icon shrinks and fades, the
 * incoming one springs up from slightly smaller. Used for watched/favourite/download toggles so
 * state changes read as a deliberate reaction instead of a silent icon flip.
 */
@Composable
fun <T> AnimatedIconSwap(
    targetState: T,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    AnimatedContent(
        targetState = targetState,
        modifier = modifier,
        transitionSpec = {
            (scaleIn(initialScale = 0.6f, animationSpec = AppMotion.fastSpatial()) +
                fadeIn(AppMotion.fadeIn)) togetherWith
                (scaleOut(targetScale = 0.6f, animationSpec = AppMotion.fastEffects()) +
                    fadeOut(AppMotion.fadeOut))
        },
        label = "iconSwap",
    ) { state ->
        content(state)
    }
}
