package dev.hdytrfli.onigiri.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith

// A gentle fade with a barely-there scale settle for navigation tab switches. The timing stays
// quick so switching tabs still feels immediate.
private const val TAB_TRANSITION_FADE_OUT_MS = 150
private const val TAB_TRANSITION_FADE_IN_MS = 240
private const val TAB_TRANSITION_FADE_IN_DELAY_MS = 30

val TAB_TRANSITION_SPEC =
    (fadeIn(
        tween(
            durationMillis = TAB_TRANSITION_FADE_IN_MS,
            delayMillis = TAB_TRANSITION_FADE_IN_DELAY_MS,
            easing = FastOutSlowInEasing,
        )
    ) +
        scaleIn(
            initialScale = 0.97f,
            animationSpec =
                tween(
                    durationMillis = TAB_TRANSITION_FADE_IN_MS,
                    delayMillis = TAB_TRANSITION_FADE_IN_DELAY_MS,
                    easing = FastOutSlowInEasing,
                ),
        )) togetherWith
        (fadeOut(
            tween(
                durationMillis = TAB_TRANSITION_FADE_OUT_MS,
                easing = FastOutSlowInEasing,
            )
        ) +
            scaleOut(
                targetScale = 0.99f,
                animationSpec =
                    tween(
                        durationMillis = TAB_TRANSITION_FADE_OUT_MS,
                        easing = FastOutSlowInEasing,
                    ),
            ))
