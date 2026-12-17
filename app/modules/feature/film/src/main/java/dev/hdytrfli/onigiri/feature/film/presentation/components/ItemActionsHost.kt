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
import dev.hdytrfli.onigiri.models.FindroidBoxSet
import dev.hdytrfli.onigiri.models.FindroidCollection
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.models.FindroidMovie
import dev.hdytrfli.onigiri.models.FindroidSeason
import dev.hdytrfli.onigiri.models.FindroidShow
import dev.hdytrfli.onigiri.models.FindroidVideo
import dev.hdytrfli.onigiri.models.isDownloaded
import dev.hdytrfli.onigiri.models.isDownloading
import dev.hdytrfli.onigiri.ui.components.AppOptionRow
import dev.hdytrfli.onigiri.ui.components.BaseDialog
import dev.hdytrfli.onigiri.ui.components.SheetGroup
import dev.hdytrfli.onigiri.ui.theme.Red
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
                    item.playbackKind()?.let { kind ->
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
            )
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
) {
    // Local state keeps the menu open and reflects favourite/played changes immediately.
    var isFavorite by remember(item.id) { mutableStateOf(item.favorite) }
    var isPlayed by remember(item.id) { mutableStateOf(item.played) }
    val book = item as? FindroidBook
    val canPlay = item.canPlay && item.playbackKind() != null
    val showPrimaryAction = canPlay || book != null
    val primaryLabel =
        when {
            book != null ->
                stringResource(if (book.isAudiobook) CoreR.string.listen else CoreR.string.read)
            else -> stringResource(CoreR.string.play)
        }
    val primaryIcon =
        when {
            book != null && !book.isAudiobook -> CoreR.drawable.ic_book_open
            book != null -> CoreR.drawable.ic_headphones
            else -> CoreR.drawable.ic_play
        }
    val showId =
        when (item) {
            is FindroidEpisode -> item.seriesId
            is FindroidSeason -> item.seriesId
            else -> null
        }
    val seasonId = (item as? FindroidEpisode)?.seasonId
    val hasNavigation = showId != null || seasonId != null
    val favoriteLabel =
        stringResource(
            if (isFavorite) CoreR.string.remove_from_favorites else CoreR.string.add_to_favorites
        )
    val playedLabel =
        stringResource(
            when {
                book?.isAudiobook == true ->
                    if (isPlayed) CoreR.string.unmark_as_listened else CoreR.string.mark_as_listened
                book != null ->
                    if (isPlayed) CoreR.string.unmark_as_read else CoreR.string.mark_as_read
                else -> if (isPlayed) CoreR.string.unmark_as_played else CoreR.string.mark_as_played
            }
        )
    val downloadLabel =
        stringResource(
            when {
                item.isDownloading() -> CoreR.string.cancel_download
                item.isDownloaded() -> CoreR.string.delete_download
                else -> CoreR.string.download
            }
        )
    val downloadIcon =
        when {
            item.isDownloading() -> CoreR.drawable.ic_x
            item.isDownloaded() -> CoreR.drawable.ic_trash
            else -> CoreR.drawable.ic_arrow_down_to_line
        }

    BaseDialog(
        title = item.name,
        description = stringResource(CoreR.string.menu_options_summary),
        onDismiss = onDismiss,
    ) { _ ->
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
        ) {
            SheetGroup(label = stringResource(CoreR.string.item_actions_group)) {
                if (showPrimaryAction) {
                    AppOptionRow(
                        text = primaryLabel,
                        onClick = {
                            onDismiss()
                            if (book != null) onOpenBook(book) else onPlay()
                        },
                        showCheck = false,
                        iconDrawableId = primaryIcon,
                    )
                }
                AppOptionRow(
                    text = playedLabel,
                    onClick = {
                        val next = !isPlayed
                        isPlayed = next
                        onTogglePlayed(next)
                    },
                    showCheck = false,
                    iconDrawableId = CoreR.drawable.ic_check,
                    iconTint = if (isPlayed) Red else null,
                )
                if (item.canDownload || item.isDownloading() || item.isDownloaded()) {
                    AppOptionRow(
                        text = downloadLabel,
                        onClick = {
                            onDismiss()
                            onDownload()
                        },
                        showCheck = false,
                        iconDrawableId = downloadIcon,
                    )
                }
                // Favorite is always the last action in the group, matching every other menu.
                AppOptionRow(
                    text = favoriteLabel,
                    onClick = {
                        val next = !isFavorite
                        isFavorite = next
                        onToggleFavorite(next)
                    },
                    showCheck = false,
                    iconDrawableId =
                        if (isFavorite) CoreR.drawable.ic_heart_filled else CoreR.drawable.ic_heart,
                    iconTint = if (isFavorite) Red else null,
                )
            }
            if (hasNavigation) {
                SheetGroup(label = stringResource(CoreR.string.item_navigation_group)) {
                    showId?.let { id ->
                        AppOptionRow(
                            text = stringResource(CoreR.string.show_detail),
                            onClick = {
                                onDismiss()
                                onOpenShow(id)
                            },
                            showCheck = false,
                            iconDrawableId = CoreR.drawable.ic_tv,
                        )
                    }
                    seasonId?.let { id ->
                        AppOptionRow(
                            text = stringResource(CoreR.string.season_detail),
                            onClick = {
                                onDismiss()
                                onOpenSeason(id)
                            },
                            showCheck = false,
                            iconDrawableId = CoreR.drawable.ic_tv,
                        )
                    }
                }
            }
        }
    }
}

private fun FindroidItem.playbackKind(): BaseItemKind? =
    when (this) {
        is FindroidMovie -> BaseItemKind.MOVIE
        is FindroidShow -> BaseItemKind.SERIES
        is FindroidSeason -> BaseItemKind.SEASON
        is FindroidEpisode -> BaseItemKind.EPISODE
        is FindroidCollection,
        is FindroidBoxSet -> BaseItemKind.BOX_SET
        is FindroidVideo -> kind ?: BaseItemKind.VIDEO
        else -> null
    }
