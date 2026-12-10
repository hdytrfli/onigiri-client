package dev.hdytrfli.onigiri.presentation.player

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.semantics.Role
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.player.local.presentation.MpvPlayerOptions
import dev.hdytrfli.onigiri.settings.R as SettingsR
import dev.hdytrfli.onigiri.ui.components.AppOptionRow

/**
 * The decoder list in the player sheet. Only hardware decoding is per item here; video and audio
 * output are app-wide player settings.
 */
@Composable
fun PlayerOptionsTab(
    options: MpvPlayerOptions,
    onHardwareDecodingChange: (String) -> Unit,
) {
    val values = stringArrayResource(SettingsR.array.mpv_hwdec)
    val labels = stringArrayResource(SettingsR.array.mpv_hwdec_options)

    Column(modifier = Modifier.fillMaxWidth()) {
        values.forEachIndexed { index, value ->
            AppOptionRow(
                text = labels.getOrElse(index) { value },
                onClick = { onHardwareDecodingChange(value) },
                selected = value == options.hardwareDecoding,
                iconDrawableId = CoreR.drawable.ic_cpu,
                role = Role.RadioButton,
            )
        }
    }
}
