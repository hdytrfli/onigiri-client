package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.hdytrfli.onigiri.ui.utils.AppMotion

/**
 * Crossfades a detail page from its skeleton/error slot to its loaded content once the item
 * arrives, so the page settles in softly instead of snapping between the two.
 */
@Composable
fun SkeletonCrossfade(
    contentReady: Boolean,
    modifier: Modifier = Modifier,
    placeholder: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    AnimatedContent(
        targetState = contentReady,
        modifier = modifier,
        transitionSpec = { fadeIn(AppMotion.fadeIn) togetherWith fadeOut(AppMotion.fadeOut) },
        label = "skeletonCrossfade",
    ) { ready ->
        if (ready) content() else placeholder()
    }
}
