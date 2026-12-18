package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.ui.components.BaseDialog
import dev.hdytrfli.onigiri.ui.theme.spacings
import java.util.UUID

/** Long-press action request for music cards and song rows, handled by [MusicActionsHost]. */
val LocalMusicActionsRequest = compositionLocalOf<(MusicActionTarget) -> Unit> { {} }

/**
 * Bakes the music album/artist/song long-press menu into the shared music cards and rows. Any
 * screen that hosts [MusicActionsHost] gets the same actions and live favourite state without
 * wiring its own dialog.
 */
@Composable
fun MusicActionsHost(
    onOpenAlbum: (UUID) -> Unit = {},
    onOpenArtist: (UUID) -> Unit = {},
    content: @Composable () -> Unit,
) {
    val viewModel: MusicActionsViewModel = hiltViewModel()
    var loadedTarget by remember { mutableStateOf<LoadedMusicTarget?>(null) }
    var detailTarget by remember { mutableStateOf<LoadedMusicTarget?>(null) }
    CompositionLocalProvider(
        LocalMusicActionsRequest provides
            { target ->
                viewModel.loadTarget(target) { loaded -> if (loaded != null) loadedTarget = loaded }
            }
    ) {
        content()
        loadedTarget?.let { loaded ->
            MusicActionsDialog(
                loaded = loaded,
                onDismiss = { loadedTarget = null },
                onOpenAlbum = onOpenAlbum,
                onOpenArtist = onOpenArtist,
                onShowMediaDetails = {
                    detailTarget = loaded
                    loadedTarget = null
                },
                viewModel = viewModel,
            )
        }
        detailTarget?.let { target ->
            val info =
                when (target) {
                    is LoadedMusicTarget.Song -> target.item.toMediaDetailInfo()
                    is LoadedMusicTarget.Album -> target.item.toMediaDetailInfo()
                    is LoadedMusicTarget.Artist -> target.item.toMediaDetailInfo()
                }
            MediaDetailDialog(info = info, onDismiss = { detailTarget = null })
        }
    }
}

@Composable
private fun MusicActionsDialog(
    loaded: LoadedMusicTarget,
    onDismiss: () -> Unit,
    onOpenAlbum: (UUID) -> Unit,
    onOpenArtist: (UUID) -> Unit,
    onShowMediaDetails: () -> Unit,
    viewModel: MusicActionsViewModel,
) {
    var isFavorite by remember(loaded) { mutableStateOf(loaded.favorite) }
    val actions =
        when (loaded) {
            is LoadedMusicTarget.Song ->
                musicQuickActions(
                    favorite = isFavorite,
                    onPlay = {
                        onDismiss()
                        viewModel.playSong(loaded.item)
                    },
                    onPlayNext = {
                        onDismiss()
                        viewModel.playSongNext(loaded.item)
                    },
                    onAddToQueue = {
                        onDismiss()
                        viewModel.addSongToQueue(loaded.item)
                    },
                    onFavorite = { next ->
                        isFavorite = next
                        viewModel.setSongFavorite(loaded.item, next)
                    },
                    onMediaDetails = {
                        onDismiss()
                        onShowMediaDetails()
                    },
                    onOpenAlbum =
                        loaded.item.albumId?.let { albumId ->
                            {
                                onDismiss()
                                onOpenAlbum(albumId)
                            }
                        },
                    onOpenArtist =
                        loaded.item.artistId?.let { artistId ->
                            {
                                onDismiss()
                                onOpenArtist(artistId)
                            }
                        },
                )
            is LoadedMusicTarget.Album ->
                musicQuickActions(
                    favorite = isFavorite,
                    onPlay = {
                        onDismiss()
                        viewModel.playAlbum(loaded.item.id)
                    },
                    onPlayNext = {
                        onDismiss()
                        viewModel.playAlbumNext(loaded.item.id)
                    },
                    onShuffle = {
                        onDismiss()
                        viewModel.playAlbum(loaded.item.id, shuffle = true)
                    },
                    onAddToQueue = {
                        onDismiss()
                        viewModel.addAlbumToQueue(loaded.item.id)
                    },
                    onFavorite = { next ->
                        isFavorite = next
                        viewModel.setAlbumFavorite(loaded.item, next)
                    },
                    onMediaDetails = {
                        onDismiss()
                        onShowMediaDetails()
                    },
                    onOpenAlbum = {
                        onDismiss()
                        onOpenAlbum(loaded.item.id)
                    },
                    onOpenArtist =
                        loaded.item.artistId?.let { artistId ->
                            {
                                onDismiss()
                                onOpenArtist(artistId)
                            }
                        },
                )
            is LoadedMusicTarget.Artist ->
                musicQuickActions(
                    favorite = isFavorite,
                    onPlay = {
                        onDismiss()
                        viewModel.playArtist(loaded.item.id)
                    },
                    onPlayNext = {
                        onDismiss()
                        viewModel.playArtistNext(loaded.item.id)
                    },
                    onShuffle = {
                        onDismiss()
                        viewModel.playArtist(loaded.item.id, shuffle = true)
                    },
                    onAddToQueue = {
                        onDismiss()
                        viewModel.addArtistToQueue(loaded.item.id)
                    },
                    onFavorite = { next ->
                        isFavorite = next
                        viewModel.setArtistFavorite(loaded.item, next)
                    },
                    onMediaDetails = {
                        onDismiss()
                        onShowMediaDetails()
                    },
                    onOpenArtist = {
                        onDismiss()
                        onOpenArtist(loaded.item.id)
                    },
                )
        }

    BaseDialog(
        title = loaded.name,
        description = stringResource(CoreR.string.menu_options_summary),
        onDismiss = onDismiss,
    ) { _ ->
        Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small)) {
            QuickActionSheetGroups(actions)
        }
    }
}
