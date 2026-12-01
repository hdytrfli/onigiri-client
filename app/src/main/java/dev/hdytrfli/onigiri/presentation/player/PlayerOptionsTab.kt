package dev.hdytrfli.onigiri.presentation.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import dev.hdytrfli.onigiri.R
import dev.hdytrfli.onigiri.player.local.presentation.MpvPlayerOptions
import dev.hdytrfli.onigiri.player.local.presentation.PlayerOptionKind
import dev.hdytrfli.onigiri.settings.R as SettingsR
import dev.hdytrfli.onigiri.ui.components.AppOptionRow
import dev.hdytrfli.onigiri.ui.theme.spacings

/**
 * The player sheet's Player tab: decoder options for the current video. Choices are stored per
 * item, layered over the app-wide defaults from Settings.
 */
@Composable
fun PlayerOptionsTab(
    options: MpvPlayerOptions,
    onOptionChange: (PlayerOptionKind, String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.spacings.default),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.extraSmall),
    ) {
        Text(
            text = stringResource(R.string.player_tab_options_summary),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OptionGroup(
            title = stringResource(R.string.player_option_hardware_decoding),
            values = stringArrayResource(SettingsR.array.mpv_hwdec),
            labels = stringArrayResource(SettingsR.array.mpv_hwdec_options),
            selected = options.hardwareDecoding,
            onSelect = { onOptionChange(PlayerOptionKind.HARDWARE_DECODING, it) },
        )
        OptionGroup(
            title = stringResource(R.string.player_option_video_output),
            values = stringArrayResource(SettingsR.array.mpv_vos),
            labels = stringArrayResource(SettingsR.array.mpv_vo_options),
            selected = options.videoOutput,
            onSelect = { onOptionChange(PlayerOptionKind.VIDEO_OUTPUT, it) },
        )
        OptionGroup(
            title = stringResource(R.string.player_option_audio_output),
            values = stringArrayResource(SettingsR.array.mpv_aos),
            labels = stringArrayResource(SettingsR.array.mpv_ao_options),
            selected = options.audioOutput,
            onSelect = { onOptionChange(PlayerOptionKind.AUDIO_OUTPUT, it) },
        )
    }
}

@Composable
private fun OptionGroup(
    title: String,
    values: Array<String>,
    labels: Array<String>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(top = MaterialTheme.spacings.small),
    )
    values.forEachIndexed { index, value ->
        AppOptionRow(
            text = labels.getOrElse(index) { value },
            onClick = { onSelect(value) },
            selected = value == selected,
            role = Role.RadioButton,
        )
    }
}
