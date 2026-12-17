package dev.hdytrfli.onigiri.feature.film.presentation.components

import android.os.Environment
import android.os.StatFs
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.presentation.downloader.DownloaderState
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.models.isDownloaded
import dev.hdytrfli.onigiri.ui.components.AppButtonVariant
import dev.hdytrfli.onigiri.ui.components.AppIconButton
import dev.hdytrfli.onigiri.ui.components.AppIconSize
import dev.hdytrfli.onigiri.ui.components.AppRotatingLoader
import dev.hdytrfli.onigiri.ui.utils.AppMotion

private enum class DownloadVisualState {
    Downloading,
    Downloaded,
    Available,
    Hidden,
}

/**
 * The download action in the expanded detail-action row. It is always one icon: an arrow to start,
 * a spinner while downloading (tapping still asks to cancel), and a bin to delete a finished
 * download. Android's notification carries the percentage progress.
 */
@Composable
fun DownloadButton(
    item: FindroidItem,
    downloaderState: DownloaderState?,
    onDownloadClick: (storageIndex: Int) -> Unit,
    onCancelDownloadClick: () -> Unit,
    onDeleteDownloadClick: () -> Unit,
    downloadAvailable: Boolean = item.canDownload,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var storageSelectionDialogOpen by remember { mutableStateOf(false) }
    var cancelDialogOpen by remember { mutableStateOf(false) }
    var deleteDialogOpen by remember { mutableStateOf(false) }
    var selectedStorageIndex by remember { mutableIntStateOf(0) }
    var storageLocations = remember { context.getExternalFilesDirs(null) }

    val visualState =
        when {
            downloaderState?.isDownloading == true -> DownloadVisualState.Downloading
            item.isDownloaded() -> DownloadVisualState.Downloaded
            downloadAvailable -> DownloadVisualState.Available
            else -> DownloadVisualState.Hidden
        }

    AnimatedContent(
        targetState = visualState,
        modifier = modifier,
        transitionSpec = {
            (fadeIn(AppMotion.fastEffects()) +
                scaleIn(
                    initialScale = 0.68f,
                    animationSpec = spring(dampingRatio = 0.52f, stiffness = 520f),
                )) togetherWith
                (fadeOut(AppMotion.fastEffects()) +
                    scaleOut(targetScale = 0.82f, animationSpec = AppMotion.fastEffects()))
        },
        label = "downloadState",
    ) { state ->
        when (state) {
            DownloadVisualState.Downloading ->
                AppIconButton(
                    onClick = { cancelDialogOpen = true },
                    variant = AppButtonVariant.Secondary,
                    content = { AppRotatingLoader() },
                )
            DownloadVisualState.Downloaded ->
                AppIconButton(
                    onClick = { deleteDialogOpen = true },
                    variant = AppButtonVariant.Secondary,
                    content = {
                        Icon(
                            painter = painterResource(CoreR.drawable.ic_trash),
                            contentDescription = stringResource(CoreR.string.delete_download),
                            modifier = Modifier.size(AppIconSize),
                        )
                    },
                )
            DownloadVisualState.Available ->
                AppIconButton(
                    onClick = {
                        storageLocations = context.getExternalFilesDirs(null)
                        if (storageLocations.size > 1) {
                            storageSelectionDialogOpen = true
                        } else {
                            selectedStorageIndex = 0
                            onDownloadClick(selectedStorageIndex)
                        }
                    },
                    variant = AppButtonVariant.Secondary,
                    content = {
                        Icon(
                            painter = painterResource(CoreR.drawable.ic_arrow_down_to_line),
                            contentDescription = stringResource(CoreR.string.download),
                            modifier = Modifier.size(AppIconSize),
                        )
                    },
                )
            DownloadVisualState.Hidden -> Unit
        }
    }

    if (storageSelectionDialogOpen) {
        val locations = remember {
            storageLocations.map { dir ->
                val locationStringRes =
                    if (Environment.isExternalStorageRemovable(dir)) CoreR.string.external
                    else CoreR.string.internal
                val locationString = context.getString(locationStringRes)

                val stat = StatFs(dir.path)
                val availableMegaBytes = stat.availableBytes.div(1000000)
                context.getString(CoreR.string.storage_name, locationString, availableMegaBytes)
            }
        }
        StorageSelectionDialog(
            storageLocations = locations,
            onSelect = { storageIndex ->
                selectedStorageIndex = storageIndex
                onDownloadClick(selectedStorageIndex)
                storageSelectionDialogOpen = false
            },
            onDismiss = { storageSelectionDialogOpen = false },
        )
    }

    if (cancelDialogOpen) {
        CancelDownloadDialog(
            onCancel = {
                onCancelDownloadClick()
                cancelDialogOpen = false
            },
            onDismiss = { cancelDialogOpen = false },
        )
    }

    if (deleteDialogOpen) {
        DeleteDownloadDialog(
            onDelete = {
                onDeleteDownloadClick()
                deleteDialogOpen = false
            },
            onDismiss = { deleteDialogOpen = false },
        )
    }
}
