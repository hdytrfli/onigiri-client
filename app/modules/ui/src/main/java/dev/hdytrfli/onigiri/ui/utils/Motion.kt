package dev.hdytrfli.onigiri.ui.utils

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * The app's shared motion vocabulary, using the Material 3 Expressive spring values: bouncy,
 * slightly under-damped springs for things that move or resize, and critically damped springs for
 * fades and colour. Keeping the numbers here means every animation in the app feels related.
 */
object AppMotion {
    /** Default spatial motion: movement, scale and layout. */
    fun <T> defaultSpatial(): SpringSpec<T> = spring(dampingRatio = 0.8f, stiffness = 380f)

    /** Fast spatial motion for press feedback and small state changes. */
    fun <T> fastSpatial(): SpringSpec<T> = spring(dampingRatio = 0.6f, stiffness = 800f)

    /** Slow spatial motion for large surfaces. */
    fun <T> slowSpatial(): SpringSpec<T> = spring(dampingRatio = 0.8f, stiffness = 200f)

    /** Default effects motion: fades and colours. */
    fun <T> defaultEffects(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = 1600f)

    /** Fast effects motion for small fades. */
    fun <T> fastEffects(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = 3800f)

    /** Slow effects motion for larger fades. */
    fun <T> slowEffects(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = 800f)

    /** Shared fade-in curve; quick but soft, without a spring overshoot. */
    val fadeIn: FiniteAnimationSpec<Float> =
        tween(durationMillis = 220, easing = FastOutSlowInEasing)

    /** Shared fade-out curve; a little quicker so exits feel light. */
    val fadeOut: FiniteAnimationSpec<Float> =
        tween(durationMillis = 140, easing = FastOutSlowInEasing)
}

/**
 * Scales a pressable surface down slightly while it is held, using a fast spring applied in the
 * graphics layer so the press never triggers layout or recomposition.
 */
@Composable
fun Modifier.pressScale(
    interactionSource: InteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.95f,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale =
        animateFloatAsState(
            targetValue = if (pressed && enabled) pressedScale else 1f,
            animationSpec = AppMotion.fastSpatial(),
            label = "pressScale",
        )
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}

/**
 * Subtle surface highlight for pressable rows, replacing the ripple: it sits over the row's own
 * background but beneath its content, and fades in/out with the app's effects spring.
 */
@Composable
fun Modifier.pressHighlight(
    interactionSource: InteractionSource,
    enabled: Boolean = true,
    color: Color = LocalContentColor.current,
    pressedAlpha: Float = 0.08f,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val alpha by
        animateFloatAsState(
            targetValue = if (pressed && enabled) pressedAlpha else 0f,
            animationSpec = AppMotion.fastEffects(),
            label = "pressHighlight",
        )
    return drawBehind { if (alpha > 0f) drawRect(color.copy(alpha = alpha)) }
}

/**
 * Fades and lifts an item into place once, with a small stagger driven by [index]. Used for grid
 * cells so a row settles in sequence instead of popping in all at once. The whole animation runs in
 * the graphics layer.
 */
@Composable
fun Modifier.appearOnLoad(index: Int = 0, lift: Dp = 12.dp): Modifier {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        val steps = index.coerceIn(0, 6)
        if (steps > 0) delay(steps * 22L)
        progress.animateTo(1f, animationSpec = AppMotion.defaultSpatial())
    }
    return graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * lift.toPx()
    }
}
