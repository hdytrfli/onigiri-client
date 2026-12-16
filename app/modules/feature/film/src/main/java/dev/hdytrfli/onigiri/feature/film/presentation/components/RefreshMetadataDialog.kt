package dev.hdytrfli.onigiri.feature.film.presentation.components

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import dev.hdytrfli.onigiri.ui.components.SheetGroup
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
                    Toast.makeText(context, CoreR.string.refresh_queued, Toast.LENGTH_SHORT).show()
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
        description = stringResource(CoreR.string.refresh_metadata_summary),
        onDismiss = onDismiss,
        negativeButton = {
            AppButton(onClick = onDismiss, variant = AppButtonVariant.Secondary) {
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
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
        ) {
            SheetGroup(label = stringResource(CoreR.string.refresh_mode)) {
                AppOptionRow(
                    text = stringResource(CoreR.string.refresh_mode_scan),
                    onClick = { option = MetadataRefreshOption.SCAN },
                    selected = option == MetadataRefreshOption.SCAN,
                    role = Role.RadioButton,
                )
                AppOptionRow(
                    text = stringResource(CoreR.string.refresh_mode_missing),
                    onClick = { option = MetadataRefreshOption.MISSING },
                    selected = option == MetadataRefreshOption.MISSING,
                    role = Role.RadioButton,
                )
                AppOptionRow(
                    text = stringResource(CoreR.string.refresh_mode_all),
                    onClick = { option = MetadataRefreshOption.ALL },
                    selected = option == MetadataRefreshOption.ALL,
                    role = Role.RadioButton,
                )
            }

            // The image options only apply to a full refresh, matching the web dialog.
            if (fullRefresh) {
                SheetGroup(label = stringResource(CoreR.string.refresh_options_group)) {
                    AppOptionRow(
                        text = stringResource(CoreR.string.refresh_replace_images),
                        onClick = { replaceImages = !replaceImages },
                        selected = replaceImages,
                        showCheck = false,
                        role = Role.Checkbox,
                        trailingContent = {
                            Checkbox(checked = replaceImages, onCheckedChange = null)
                        },
                    )
                    AppOptionRow(
                        text = stringResource(CoreR.string.refresh_replace_trickplay),
                        onClick = { replaceTrickplay = !replaceTrickplay },
                        selected = replaceTrickplay,
                        showCheck = false,
                        role = Role.Checkbox,
                        trailingContent = {
                            Checkbox(checked = replaceTrickplay, onCheckedChange = null)
                        },
                    )
                }
            }
        }
    }
}
