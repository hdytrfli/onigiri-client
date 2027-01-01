package dev.hdytrfli.onigiri.presentation.settings.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import dev.hdytrfli.onigiri.settings.R as SettingsR
import dev.hdytrfli.onigiri.settings.domain.models.Preference
import dev.hdytrfli.onigiri.settings.presentation.models.OptionIcon
import dev.hdytrfli.onigiri.settings.presentation.models.PreferenceSlider
import dev.hdytrfli.onigiri.ui.components.AppButton
import dev.hdytrfli.onigiri.ui.components.AppButtonVariant
import dev.hdytrfli.onigiri.ui.components.BaseDialog
import dev.hdytrfli.onigiri.ui.components.SteppedSlider
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.AppMotion

/**
 * A scalar setting edited with a stepped slider. The current value reads as a sentence, the
 * endpoints label the range, and the preference's description explains it underneath.
 */
@Composable
fun SettingsSliderDialog(
    preference: PreferenceSlider,
    optionNames: List<String>,
    optionValues: List<String>,
    onUpdate: (String?) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val startIndex = sliderIndex(optionValues, preference.value)
    var index by remember { mutableIntStateOf(startIndex) }
    val currentValue = optionNames.getOrElse(index) { "" }

    BaseDialog(
        title = stringResource(preference.nameStringResource),
        description = preference.descriptionStringRes?.let { stringResource(it) },
        onDismiss = onDismissRequest,
        negativeButton = {
            AppButton(onClick = onDismissRequest, variant = AppButtonVariant.Secondary) {
                Text(text = stringResource(SettingsR.string.cancel))
            }
        },
        positiveButton = {
            AppButton(onClick = { onUpdate(optionValues.getOrNull(index)) }) {
                Text(text = stringResource(SettingsR.string.save))
            }
        },
    ) { contentPadding ->
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .animateContentSize(AppMotion.defaultSpatial())
                    .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
            ) {
                Text(
                    text = stringResource(preference.nameStringResource),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
                ) {
                    AnimatedContent(
                        targetState = currentValue,
                        transitionSpec = {
                            (fadeIn(AppMotion.fastEffects()) +
                                scaleIn(
                                    initialScale = 0.85f,
                                    animationSpec = AppMotion.fastSpatial(),
                                )) togetherWith
                                (fadeOut(AppMotion.fastEffects()) +
                                    scaleOut(
                                        targetScale = 0.85f,
                                        animationSpec = AppMotion.fastSpatial(),
                                    ))
                        },
                        label = "slider-value",
                    ) { value ->
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    SteppedSlider(
                        index = index,
                        count = optionNames.size,
                        onIndexChange = { index = it },
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = optionNames.lastOrNull().orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            preference.descriptionStringRes?.let {
                Text(
                    text = stringResource(it),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            preference.noteStringRes?.let {
                Text(
                    text = stringResource(it),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                )
            }
        }
    }
}

@Preview
@Composable
private fun SettingsSliderDialogPreview() {
    FindroidTheme {
        SettingsSliderDialog(
            preference =
                PreferenceSlider(
                    nameStringResource = SettingsR.string.grid_poster_portrait,
                    descriptionStringRes = SettingsR.string.grid_posters_summary,
                    optionIcon = OptionIcon.Width,
                    backendPreference = Preference("", "0.7"),
                    options = SettingsR.array.grid_columns,
                    optionValues = SettingsR.array.grid_columns,
                ),
            optionNames =
                listOf("0%", "10%", "20%", "30%", "40%", "50%", "60%", "70%", "80%", "90%", "100%"),
            optionValues =
                listOf("0", "0.1", "0.2", "0.3", "0.4", "0.5", "0.6", "0.7", "0.8", "0.9", "1"),
            onUpdate = {},
            onDismissRequest = {},
        )
    }
}
