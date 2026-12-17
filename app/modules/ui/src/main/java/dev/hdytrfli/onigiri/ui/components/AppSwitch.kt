package dev.hdytrfli.onigiri.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.ui.utils.AppMotion

private val SwitchWidth = 42.dp
private val SwitchHeight = 24.dp
private val ThumbSize = 18.dp
private val ThumbInset = 3.dp
private val ThumbTravel = SwitchWidth - ThumbSize - ThumbInset

/**
 * Shared switch with no track outline and a fixed-size thumb in both states, so the animation only
 * moves the thumb and changes colours instead of scaling its circle.
 */
@Composable
fun AppSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val trackColor by
        animateColorAsState(
            targetValue =
                if (checked) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
            animationSpec = AppMotion.defaultEffects(),
            label = "switchTrack",
        )
    val thumbColor by
        animateColorAsState(
            targetValue =
                if (checked) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.outline
                },
            animationSpec = AppMotion.defaultEffects(),
            label = "switchThumb",
        )
    val thumbOffset by
        animateDpAsState(
            targetValue = if (checked) ThumbTravel else ThumbInset,
            animationSpec = AppMotion.defaultSpatial(),
            label = "switchThumbOffset",
        )

    Box(
        modifier =
            modifier
                .minimumInteractiveComponentSize()
                .toggleable(
                    value = checked,
                    onValueChange = { onCheckedChange?.invoke(it) },
                    enabled = enabled && onCheckedChange != null,
                    role = Role.Switch,
                    interactionSource = interactionSource,
                    indication = null,
                ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier.size(SwitchWidth, SwitchHeight)
                    .alpha(if (enabled) 1f else 0.38f)
                    .clip(RoundedCornerShape(50))
                    .background(trackColor)
        ) {
            Box(
                modifier =
                    Modifier.offset(x = thumbOffset)
                        .align(Alignment.CenterStart)
                        .size(ThumbSize)
                        .clip(CircleShape)
                        .background(thumbColor)
            )
        }
    }
}
