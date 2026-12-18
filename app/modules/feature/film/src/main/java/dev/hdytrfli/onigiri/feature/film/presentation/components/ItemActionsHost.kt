package dev.hdytrfli.onigiri.feature.film.presentation.components

import android.os.Environment
import android.os.StatFs
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.presentation.downloader.DownloaderAction
import dev.hdytrfli.onigiri.feature.film.presentation.downloader.DownloaderViewModel
import dev.hdytrfli.onigiri.models.FindroidBook
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.models.isDownloaded
import dev.hdytrfli.onigiri.models.isDownloading
import dev.hdytrfli.onigiri.ui.components.BaseDialog
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.LocalPlaybackLauncher
import java.util.UUID
import org.jellyfin.sdk.model.api.BaseItemKind

/** Long-pressing a media card opens quick actions for that item. */
val LocalItemActionsRequest = compositionLocalOf<(FindroidItem) -> Unit> { {} }

/**
 * Long-press request for lightweight cards (e.g. search results) that only know an id or kind. The
 * host resolves the full item before opening the same quick-actions dialog.
 */
val LocalItemActionsByIdRequest = compositionLocalOf<(UUID, BaseItemKind?) -> Unit> { { _, _ -> } }

@Composable
fun ItemActionsHost(
    onOpenShow: (UUID) -> Unit = {},
    onOpenSeason: (UUID) -> Unit = {},
    onOpenBook: (FindroidBook) -> Unit = {},
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val playbackLauncher = LocalPlaybackLauncher.current
    val actionsViewModel: ItemActionsViewModel = hiltViewModel()
    val downloaderViewModel: DownloaderViewModel = hiltViewModel()
    var target by remember { mutableStateOf<FindroidItem?>(null) }
    var mediaDetailTarget by remember { mutableStateOf<FindroidItem?>(null) }
    var storageTarget by remember { mutableStateOf<FindroidItem?>(null) }
    var cancelTarget by remember { mutableStateOf<FindroidItem?>(null) }
    var deleteTarget by remember { mutableStateOf<FindroidItem?>(null) }

    LaunchedEffect(downloaderViewModel) {
        downloaderViewModel.events.collect { actionsViewModel.refreshMediaLists() }
    }

    val requestActionsById: (UUID, BaseItemKind?) -> Unit = { itemId, _ ->
        actionsViewModel.loadItemForActions(itemId) { item -> if (item != null) target = item }
    }
    CompositionLocalProvider(
        LocalItemActionsRequest provides { target = it },
        LocalItemActionsByIdRequest provides requestActionsById,
    ) {
        content()

        target?.let { item ->
            ItemActionsDialog(
                item = item,
                onDismiss = { target = null },
                onPlay = {
                    target = null
                    item.quickPlaybackKind()?.let { kind ->
                        playbackLauncher.launch(item.id, kind, false)
                    }
                },
                onToggleFavorite = { favorite -> actionsViewModel.setFavorite(item, favorite) },
                onTogglePlayed = { played -> actionsViewModel.setPlayed(item, played) },
                onDownload = {
                    target = null
                    when {
                        item.isDownloading() -> cancelTarget = item
                        item.isDownloaded() -> deleteTarget = item
                        item.canDownload -> {
                            val storageLocations = context.getExternalFilesDirs(null)
                            if (storageLocations.size > 1) {
                                storageTarget = item
                            } else {
                                downloaderViewModel.onAction(DownloaderAction.Download(item, 0))
                                actionsViewModel.refreshMediaLists()
                            }
                        }
                    }
                },
                onOpenShow = { seriesId ->
                    target = null
                    onOpenShow(seriesId)
                },
                onOpenSeason = { seasonId ->
                    target = null
                    onOpenSeason(seasonId)
                },
                onOpenBook = { book ->
                    target = null
                    onOpenBook(book)
                },
                onShowMediaDetails = {
                    target = null
                    mediaDetailTarget = item
                },
            )
        }

        mediaDetailTarget?.toMediaDetailInfoOrNull()?.let { info ->
            MediaDetailDialog(info = info, onDismiss = { mediaDetailTarget = null })
        }

        storageTarget?.let { item ->
            val storageLocations =
                remember(item) {
                    context.getExternalFilesDirs(null).map { dir ->
                        val locationString =
                            context.getString(
                                if (Environment.isExternalStorageRemovable(dir)) {
                                    CoreR.string.external
                                } else {
                                    CoreR.string.internal
                                }
                            )
                        val availableMegaBytes = StatFs(dir.path).availableBytes.div(1000000)
                        context.getString(
                            CoreR.string.storage_name,
                            locationString,
                            availableMegaBytes,
                        )
                    }
                }
            StorageSelectionDialog(
                storageLocations = storageLocations,
                onSelect = { storageIndex ->
                    downloaderViewModel.onAction(DownloaderAction.Download(item, storageIndex))
                    actionsViewModel.refreshMediaLists()
                    storageTarget = null
                },
                onDismiss = { storageTarget = null },
            )
        }

        cancelTarget?.let { item ->
            CancelDownloadDialog(
                onCancel = {
                    downloaderViewModel.onAction(DownloaderAction.CancelDownload(item))
                    actionsViewModel.refreshMediaLists()
                    cancelTarget = null
                },
                onDismiss = { cancelTarget = null },
            )
        }

        deleteTarget?.let { item ->
            DeleteDownloadDialog(
                onDelete = {
                    downloaderViewModel.onAction(DownloaderAction.DeleteDownload(item))
                    actionsViewModel.refreshMediaLists()
                    deleteTarget = null
                },
                onDismiss = { deleteTarget = null },
            )
        }
    }
}

@Composable
private fun ItemActionsDialog(
    item: FindroidItem,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onToggleFavorite: (Boolean) -> Unit,
    onTogglePlayed: (Boolean) -> Unit,
    onDownload: () -> Unit,
    onOpenShow: (UUID) -> Unit,
    onOpenSeason: (UUID) -> Unit,
    onOpenBook: (FindroidBook) -> Unit,
    onShowMediaDetails: () -> Unit,
) {
    // Local state keeps the menu open and reflects favourite/played changes immediately.
    var isFavorite by remember(item.id) { mutableStateOf(item.favorite) }
    var isPlayed by remember(item.id) { mutableStateOf(item.played) }
    val actions =
        itemQuickActions(
            item = item,
            isFavorite = isFavorite,
            isPlayed = isPlayed,
            includeDownload = true,
            onPlay = {
                onDismiss()
                val book = item as? FindroidBook
                if (book != null) onOpenBook(book) else onPlay()
            },
            onTogglePlayed = { next ->
                isPlayed = next
                onTogglePlayed(next)
            },
            onDownload = {
                onDismiss()
                onDownload()
            },
            onToggleFavorite = { next ->
                isFavorite = next
                onToggleFavorite(next)
            },
            onMediaDetails =
                if (item.toMediaDetailInfoOrNull() != null) {
                    {
                        onDismiss()
                        onShowMediaDetails()
                    }
                } else {
                    null
                },
            onOpenShow = { id ->
                onDismiss()
                onOpenShow(id)
            },
            onOpenSeason = { id ->
                onDismiss()
                onOpenSeason(id)
            },
        )

    BaseDialog(
        title = item.name,
        description = stringResource(CoreR.string.menu_options_summary),
        onDismiss = onDismiss,
    ) { _ ->
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
        ) {
            QuickActionSheetGroups(actions)
        }
    }
}
