package dev.hdytrfli.onigiri.feature.film.presentation.components

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.presentation.mediadetail.RefreshMetadataEvent
import dev.hdytrfli.onigiri.feature.film.presentation.mediadetail.RefreshMetadataViewModel
import dev.hdytrfli.onigiri.models.MetadataRefreshOption
import dev.hdytrfli.onigiri.ui.components.AppButton
import dev.hdytrfli.onigiri.ui.components.AppButtonVariant
import dev.hdytrfli.onigiri.ui.components.AppOptionRow
import dev.hdytrfli.onigiri.ui.components.BaseDialog
import dev.hdytrfli.onigiri.ui.theme.spacings
import java.util.UUID

/**
 * Jellyfin web's refresh-metadata dialog: pick a refresh mode, then optionally replace images and
 * trickplay thumbnails. Only admins can use it, so nothing is drawn until the policy says so.
 */
@Composable
fun RefreshMetadataDialog(
    itemId: UUID,
    onDismiss: () -> Unit,
    viewModel: RefreshMetadataViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var option by remember { mutableStateOf(MetadataRefreshOption.SCAN) }
    var replaceImages by remember { mutableStateOf(false) }
    var replaceTrickplay by remember { mutableStateOf(false) }

    LaunchedEffect(itemId) { viewModel.loadAdmin() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                RefreshMetadataEvent.Queued ->
                    Toast.makeText(context, CoreR.string.refresh_queued, Toast.LENGTH_SHORT)
                        .show()
                is RefreshMetadataEvent.Error ->
                    Toast.makeText(
                            context,
                            event.exception.localizedMessage,
                            Toast.LENGTH_LONG,
                        )
                        .show()
            }
        }
    }

    // Non-admin: the dialog never opens. While the policy is loading, draw nothing.
    if (!state.canManage) return

    val fullRefresh = option != MetadataRefreshOption.SCAN

    BaseDialog(
        title = stringResource(CoreR.string.refresh_metadata),
        onDismiss = onDismiss,
        negativeButton = {
            AppButton(onClick = onDismiss, variant = AppButtonVariant.Ghost) {
                Text(stringResource(CoreR.string.cancel))
            }
        },
        positiveButton = {
            AppButton(
                onClick = {
                    viewModel.refresh(
                        itemId = itemId,
                        option = option,
                        replaceAllImages = replaceImages,
                        regenerateTrickplay = replaceTrickplay,
                    )
                    onDismiss()
                },
                enabled = !state.isRefreshing,
            ) {
                Text(stringResource(CoreR.string.refresh))
            }
        },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.spacings.small),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.extraSmall),
        ) {
            Text(
                text = stringResource(CoreR.string.refresh_mode),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = MaterialTheme.spacings.medium),
            )
            RefreshModeRow(
                text = stringResource(CoreR.string.refresh_mode_scan),
                selected = option == MetadataRefreshOption.SCAN,
                onClick = { option = MetadataRefreshOption.SCAN },
            )
            RefreshModeRow(
                text = stringResource(CoreR.string.refresh_mode_missing),
                selected = option == MetadataRefreshOption.MISSING,
                onClick = { option = MetadataRefreshOption.MISSING },
            )
            RefreshModeRow(
                text = stringResource(CoreR.string.refresh_mode_all),
                selected = option == MetadataRefreshOption.ALL,
                onClick = { option = MetadataRefreshOption.ALL },
            )

            // The image options only apply to a full refresh, matching the web dialog.
            if (fullRefresh) {
                CheckRow(
                    text = stringResource(CoreR.string.refresh_replace_images),
                    checked = replaceImages,
                    onCheckedChange = { replaceImages = it },
                )
                CheckRow(
                    text = stringResource(CoreR.string.refresh_replace_trickplay),
                    checked = replaceTrickplay,
                    onCheckedChange = { replaceTrickplay = it },
                )
            }

            Spacer(Modifier.height(MaterialTheme.spacings.small))
            Text(
                text = stringResource(CoreR.string.refresh_dialog_help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = MaterialTheme.spacings.medium),
            )
        }
    }
}

@Composable
private fun RefreshModeRow(text: String, selected: Boolean, onClick: () -> Unit) {
    AppOptionRow(text = text, onClick = onClick, selected = selected, role = Role.RadioButton)
}

@Composable
private fun CheckRow(text: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    AppOptionRow(
        text = text,
        onClick = { onCheckedChange(!checked) },
        selected = checked,
        showCheck = false,
        role = Role.Checkbox,
        trailingContent = { Checkbox(checked = checked, onCheckedChange = null) },
    )
}
