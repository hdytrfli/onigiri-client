package dev.hdytrfli.onigiri.presentation.player

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.semantics.Role
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.player.local.presentation.MpvPlayerOptions
import dev.hdytrfli.onigiri.player.local.presentation.PlayerOptionKind
import dev.hdytrfli.onigiri.settings.R as SettingsR
import dev.hdytrfli.onigiri.ui.components.AppOptionRow

/**
 * One decoder option list in the player sheet. Each option gets its own tab, and the choice is
 * stored per item, layered over the app-wide defaults from Settings.
 */
@Composable
fun PlayerOptionsTab(
    kind: PlayerOptionKind,
    options: MpvPlayerOptions,
    onOptionChange: (PlayerOptionKind, String) -> Unit,
) {
    val values: Array<String>
    val labels: Array<String>
    val selected: String
    val iconRes: Int
    when (kind) {
        PlayerOptionKind.HARDWARE_DECODING -> {
            values = stringArrayResource(SettingsR.array.mpv_hwdec)
            labels = stringArrayResource(SettingsR.array.mpv_hwdec_options)
            selected = options.hardwareDecoding
            iconRes = CoreR.drawable.ic_cpu
        }
        PlayerOptionKind.VIDEO_OUTPUT -> {
            values = stringArrayResource(SettingsR.array.mpv_vos)
            labels = stringArrayResource(SettingsR.array.mpv_vo_options)
            selected = options.videoOutput
            iconRes = CoreR.drawable.ic_monitor
        }
        PlayerOptionKind.AUDIO_OUTPUT -> {
            values = stringArrayResource(SettingsR.array.mpv_aos)
            labels = stringArrayResource(SettingsR.array.mpv_ao_options)
            selected = options.audioOutput
            iconRes = CoreR.drawable.ic_speaker
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        values.forEachIndexed { index, value ->
            AppOptionRow(
                text = labels.getOrElse(index) { value },
                onClick = { onOptionChange(kind, value) },
                selected = value == selected,
                iconDrawableId = iconRes,
                role = Role.RadioButton,
            )
        }
    }
}
