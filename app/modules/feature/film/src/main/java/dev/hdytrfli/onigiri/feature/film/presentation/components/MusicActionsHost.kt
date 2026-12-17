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
import dev.hdytrfli.onigiri.feature.film.R as FilmR
import dev.hdytrfli.onigiri.models.FindroidMusicSong
import dev.hdytrfli.onigiri.ui.components.AppOptionRow
import dev.hdytrfli.onigiri.ui.components.BaseDialog
import dev.hdytrfli.onigiri.ui.components.SheetGroup
import dev.hdytrfli.onigiri.ui.theme.Red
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
                viewModel = viewModel,
            )
        }
    }
}

@Composable
private fun MusicActionsDialog(
    loaded: LoadedMusicTarget,
    onDismiss: () -> Unit,
    onOpenAlbum: (UUID) -> Unit,
    onOpenArtist: (UUID) -> Unit,
    viewModel: MusicActionsViewModel,
) {
    var isFavorite by remember(loaded) { mutableStateOf(loaded.favorite) }
    BaseDialog(
        title = loaded.name,
        description = stringResource(CoreR.string.menu_options_summary),
        onDismiss = onDismiss,
    ) { _ ->
        Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small)) {
            SheetGroup(label = stringResource(CoreR.string.item_actions_group)) {
                when (loaded) {
                    is LoadedMusicTarget.Song ->
                        SongActionRows(
                            song = loaded.item,
                            viewModel = viewModel,
                            onDismiss = onDismiss,
                            isFavorite = isFavorite,
                            onToggleFavorite = {
                                val next = !isFavorite
                                isFavorite = next
                                viewModel.setSongFavorite(loaded.item, next)
                            },
                        )
                    is LoadedMusicTarget.Album ->
                        AlbumArtistActionRows(
                            onPlay = { viewModel.playAlbum(loaded.item.id) },
                            onShuffle = { viewModel.playAlbum(loaded.item.id, shuffle = true) },
                            onDismiss = onDismiss,
                            isFavorite = isFavorite,
                            onToggleFavorite = {
                                val next = !isFavorite
                                isFavorite = next
                                viewModel.setAlbumFavorite(loaded.item, next)
                            },
                        )
                    is LoadedMusicTarget.Artist ->
                        AlbumArtistActionRows(
                            onPlay = { viewModel.playArtist(loaded.item.id) },
                            onShuffle = { viewModel.playArtist(loaded.item.id, shuffle = true) },
                            onDismiss = onDismiss,
                            isFavorite = isFavorite,
                            onToggleFavorite = {
                                val next = !isFavorite
                                isFavorite = next
                                viewModel.setArtistFavorite(loaded.item, next)
                            },
                        )
                }
            }

            val navigationRows =
                buildList<@Composable () -> Unit> {
                    when (loaded) {
                        is LoadedMusicTarget.Song -> {
                            loaded.item.albumId?.let { albumId ->
                                add {
                                    AppOptionRow(
                                        text = stringResource(FilmR.string.music_view_album),
                                        onClick = {
                                            onDismiss()
                                            onOpenAlbum(albumId)
                                        },
                                        showCheck = false,
                                        iconDrawableId = CoreR.drawable.ic_lucide_disc,
                                    )
                                }
                            }
                            loaded.item.artistId?.let { artistId ->
                                add {
                                    AppOptionRow(
                                        text = stringResource(FilmR.string.music_view_artist),
                                        onClick = {
                                            onDismiss()
                                            onOpenArtist(artistId)
                                        },
                                        showCheck = false,
                                        iconDrawableId = CoreR.drawable.ic_user,
                                    )
                                }
                            }
                        }
                        is LoadedMusicTarget.Album -> {
                            add {
                                AppOptionRow(
                                    text = stringResource(FilmR.string.music_view_album),
                                    onClick = {
                                        onDismiss()
                                        onOpenAlbum(loaded.item.id)
                                    },
                                    showCheck = false,
                                    iconDrawableId = CoreR.drawable.ic_lucide_disc,
                                )
                            }
                            loaded.item.artistId?.let { artistId ->
                                add {
                                    AppOptionRow(
                                        text = stringResource(FilmR.string.music_view_artist),
                                        onClick = {
                                            onDismiss()
                                            onOpenArtist(artistId)
                                        },
                                        showCheck = false,
                                        iconDrawableId = CoreR.drawable.ic_user,
                                    )
                                }
                            }
                        }
                        is LoadedMusicTarget.Artist -> {
                            add {
                                AppOptionRow(
                                    text = stringResource(FilmR.string.music_view_artist),
                                    onClick = {
                                        onDismiss()
                                        onOpenArtist(loaded.item.id)
                                    },
                                    showCheck = false,
                                    iconDrawableId = CoreR.drawable.ic_user,
                                )
                            }
                        }
                    }
                }
            if (navigationRows.isNotEmpty()) {
                SheetGroup(label = stringResource(CoreR.string.item_navigation_group)) {
                    navigationRows.forEach { row -> row() }
                }
            }
        }
    }
}

@Composable
private fun SongActionRows(
    song: FindroidMusicSong,
    viewModel: MusicActionsViewModel,
    onDismiss: () -> Unit,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
) {
    AppOptionRow(
        text = stringResource(CoreR.string.play),
        onClick = {
            onDismiss()
            viewModel.playSong(song)
        },
        showCheck = false,
        iconDrawableId = CoreR.drawable.ic_play,
    )
    AppOptionRow(
        text = stringResource(FilmR.string.music_play_next),
        onClick = {
            onDismiss()
            viewModel.playSongNext(song)
        },
        showCheck = false,
        iconDrawableId = CoreR.drawable.ic_skip_forward,
    )
    AppOptionRow(
        text = stringResource(FilmR.string.music_add_to_queue),
        onClick = {
            onDismiss()
            viewModel.addSongToQueue(song)
        },
        showCheck = false,
        iconDrawableId = CoreR.drawable.ic_plus,
    )
    FavoriteOptionRow(isFavorite = isFavorite, onClick = onToggleFavorite)
}

@Composable
private fun AlbumArtistActionRows(
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onDismiss: () -> Unit,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
) {
    AppOptionRow(
        text = stringResource(CoreR.string.play),
        onClick = {
            onDismiss()
            onPlay()
        },
        showCheck = false,
        iconDrawableId = CoreR.drawable.ic_play,
    )
    AppOptionRow(
        text = stringResource(CoreR.string.shuffle),
        onClick = {
            onDismiss()
            onShuffle()
        },
        showCheck = false,
        iconDrawableId = CoreR.drawable.ic_shuffle,
    )
    FavoriteOptionRow(isFavorite = isFavorite, onClick = onToggleFavorite)
}

@Composable
private fun FavoriteOptionRow(isFavorite: Boolean, onClick: () -> Unit) {
    AppOptionRow(
        text =
            stringResource(
                if (isFavorite) CoreR.string.remove_from_favorites
                else CoreR.string.add_to_favorites
            ),
        onClick = onClick,
        showCheck = false,
        iconDrawableId =
            if (isFavorite) CoreR.drawable.ic_heart_filled else CoreR.drawable.ic_heart,
        iconTint = if (isFavorite) Red else null,
    )
}
