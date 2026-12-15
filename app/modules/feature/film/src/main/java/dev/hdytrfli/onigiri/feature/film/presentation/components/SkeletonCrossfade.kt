package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.hdytrfli.onigiri.ui.utils.AppMotion
import kotlinx.coroutines.delay

/** How long a fresh skeleton stays visible before content may fade in. */
private const val MinimumSkeletonMillis = 180L

/**
 * Crossfades a page from its skeleton/error slot to its loaded content. A skeleton that is already
 * on screen gets a very short minimum lifetime, so a fast cache or local server cannot make it
 * disappear before the user can perceive the loading state.
 */
@Composable
fun SkeletonCrossfade(
    contentReady: Boolean,
    modifier: Modifier = Modifier,
    placeholder: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    var showContent by remember { mutableStateOf(contentReady) }
    LaunchedEffect(contentReady) {
        if (contentReady) {
            if (!showContent) delay(MinimumSkeletonMillis)
            showContent = true
        } else {
            showContent = false
        }
    }
    AnimatedContent(
        targetState = showContent,
        modifier = modifier,
        transitionSpec = { fadeIn(AppMotion.fadeIn) togetherWith fadeOut(AppMotion.fadeOut) },
        label = "skeletonCrossfade",
    ) { ready ->
        if (ready) content() else placeholder()
    }
}
