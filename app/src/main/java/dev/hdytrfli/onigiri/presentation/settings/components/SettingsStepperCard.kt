package dev.hdytrfli.onigiri.presentation.settings.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.settings.R as SettingsR
import dev.hdytrfli.onigiri.settings.domain.models.Preference
import dev.hdytrfli.onigiri.settings.presentation.models.PreferenceStepper
import dev.hdytrfli.onigiri.ui.components.AppButtonSize
import dev.hdytrfli.onigiri.ui.components.AppButtonVariant
import dev.hdytrfli.onigiri.ui.components.AppIconButton
import dev.hdytrfli.onigiri.ui.components.AppIconSize
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme
import dev.hdytrfli.onigiri.ui.utils.AppMotion

/**
 * A settings row with the title/description on the left and the current value between minus and
 * plus steppers on the right. The value is clamped to [PreferenceStepper.valueRange]; minus is
 * disabled at the lower bound and plus at the upper bound.
 */
@Composable
fun SettingsStepperCard(
    preference: PreferenceStepper,
    onUpdate: (value: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val range = preference.valueRange
    val value = preference.value?.toIntOrNull()?.coerceIn(range) ?: range.first

    SettingsBaseCard(
        preference = preference,
        modifier = modifier,
        trailing = {
            AppIconButton(
                onClick = { onUpdate((value - 1).coerceAtLeast(range.first).toString()) },
                enabled = preference.enabled && value > range.first,
                size = AppButtonSize.Decorator,
                variant = AppButtonVariant.Ghost,
                content = {
                    Icon(
                        painter = painterResource(CoreR.drawable.ic_minus_fat),
                        contentDescription = null,
                        modifier = Modifier.size(AppIconSize),
                    )
                },
            )
            AnimatedContent(
                targetState = value,
                transitionSpec = {
                    val forward = targetState >= initialState
                    val enter =
                        slideInVertically(animationSpec = AppMotion.defaultSpatial()) { height ->
                            if (forward) height / 2 else -height / 2
                        } + fadeIn(AppMotion.fadeIn)
                    val exit =
                        slideOutVertically(animationSpec = AppMotion.fastSpatial()) { height ->
                            if (forward) -height / 2 else height / 2
                        } + fadeOut(AppMotion.fastEffects())
                    (enter togetherWith exit).using(SizeTransform(clip = false))
                },
                contentAlignment = Alignment.Center,
                label = "stepper-value",
            ) { currentValue ->
                Text(
                    text = currentValue.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(min = 24.dp),
                )
            }
            AppIconButton(
                onClick = { onUpdate((value + 1).coerceAtMost(range.last).toString()) },
                enabled = preference.enabled && value < range.last,
                size = AppButtonSize.Decorator,
                variant = AppButtonVariant.Ghost,
                content = {
                    Icon(
                        painter = painterResource(CoreR.drawable.ic_plus),
                        contentDescription = null,
                        modifier = Modifier.size(AppIconSize),
                    )
                },
            )
        },
    )
}

@Preview
@Composable
private fun SettingsStepperCardPreview() {
    FindroidTheme {
        SettingsStepperCard(
            preference =
                PreferenceStepper(
                    nameStringResource = SettingsR.string.grid_poster_portrait,
                    descriptionStringRes = SettingsR.string.grid_posters_summary,
                    backendPreference = Preference("", "2"),
                    value = "2",
                ),
            onUpdate = {},
        )
    }
}
