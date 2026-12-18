package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hdytrfli.onigiri.models.FindroidMusicAlbum
import dev.hdytrfli.onigiri.models.FindroidMusicArtist
import dev.hdytrfli.onigiri.models.FindroidMusicSong
import dev.hdytrfli.onigiri.player.local.music.MusicPlayerManager
import dev.hdytrfli.onigiri.repository.JellyfinRepository
import dev.hdytrfli.onigiri.swr.SwrStore
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.launch

/** Identifies a music item for the shared long-press menu. */
sealed interface MusicActionTarget {
    val id: UUID

    data class Song(override val id: UUID) : MusicActionTarget

    data class Album(override val id: UUID) : MusicActionTarget

    data class Artist(override val id: UUID) : MusicActionTarget
}

/** A loaded music model plus the common fields the action sheet needs. */
sealed interface LoadedMusicTarget {
    val id: UUID
    val name: String
    val favorite: Boolean

    data class Song(val item: FindroidMusicSong) : LoadedMusicTarget {
        override val id: UUID
            get() = item.id

        override val name: String
            get() = item.name

        override val favorite: Boolean
            get() = item.favorite
    }

    data class Album(val item: FindroidMusicAlbum) : LoadedMusicTarget {
        override val id: UUID
            get() = item.id

        override val name: String
            get() = item.name

        override val favorite: Boolean
            get() = item.favorite
    }

    data class Artist(val item: FindroidMusicArtist) : LoadedMusicTarget {
        override val id: UUID
            get() = item.id

        override val name: String
            get() = item.name

        override val favorite: Boolean
            get() = item.favorite
    }
}

@HiltViewModel
class MusicActionsViewModel
@Inject
constructor(
    private val repository: JellyfinRepository,
    private val playerManager: MusicPlayerManager,
    private val swrStore: SwrStore,
    private val mediaStateSync: MediaStateSync,
) : ViewModel() {
    fun loadTarget(target: MusicActionTarget, onLoaded: (LoadedMusicTarget?) -> Unit) {
        viewModelScope.launch {
            val loaded =
                when (target) {
                    is MusicActionTarget.Song ->
                        repository.getMusicSong(target.id)?.let(LoadedMusicTarget::Song)
                    is MusicActionTarget.Album ->
                        repository.getMusicAlbum(target.id)?.let(LoadedMusicTarget::Album)
                    is MusicActionTarget.Artist ->
                        repository.getMusicArtist(target.id)?.let(LoadedMusicTarget::Artist)
                }
            if (loaded != null) onLoaded(loaded)
        }
    }

    fun playSong(song: FindroidMusicSong) {
        playerManager.playSongs(listOf(song))
    }

    fun playSongNext(song: FindroidMusicSong) {
        playerManager.playNext(listOf(song))
    }

    fun addSongToQueue(song: FindroidMusicSong) {
        playerManager.addToQueue(listOf(song))
    }

    fun playAlbum(albumId: UUID, shuffle: Boolean = false) {
        viewModelScope.launch {
            val songs = repository.getMusicSongs(albumId)
            if (songs.isNotEmpty()) {
                playerManager.playSongs(songs = songs, shuffle = shuffle)
            }
        }
    }

    fun playAlbumNext(albumId: UUID) {
        viewModelScope.launch {
            val songs = repository.getMusicSongs(albumId)
            if (songs.isNotEmpty()) {
                playerManager.playNext(songs)
            }
        }
    }

    fun addAlbumToQueue(albumId: UUID) {
        viewModelScope.launch {
            val songs = repository.getMusicSongs(albumId)
            if (songs.isNotEmpty()) {
                playerManager.addToQueue(songs)
            }
        }
    }

    fun playArtist(artistId: UUID, shuffle: Boolean = false) {
        viewModelScope.launch {
            val songs = repository.getMusicSongsByArtist(artistId)
            if (songs.isNotEmpty()) {
                playerManager.playSongs(songs = songs, shuffle = shuffle)
            }
        }
    }

    fun playArtistNext(artistId: UUID) {
        viewModelScope.launch {
            val songs = repository.getMusicSongsByArtist(artistId)
            if (songs.isNotEmpty()) {
                playerManager.playNext(songs)
            }
        }
    }

    fun addArtistToQueue(artistId: UUID) {
        viewModelScope.launch {
            val songs = repository.getMusicSongsByArtist(artistId)
            if (songs.isNotEmpty()) {
                playerManager.addToQueue(songs)
            }
        }
    }

    fun setSongFavorite(song: FindroidMusicSong, favorite: Boolean) {
        val updated = song.copy(favorite = favorite)
        propagateItemUpdate(
            swrStore,
            mediaStateSync,
            ItemPatch(
                itemId = song.id,
                favorite = favorite,
                item = updated.toFindroidMusicFavorite(),
            ),
        )
        viewModelScope.launch {
            val result = runCatching {
                if (favorite) repository.markAsFavorite(song.id)
                else repository.unmarkAsFavorite(song.id)
            }
            if (result.isSuccess) {
                swrStore.invalidateMediaLists()
            } else {
                propagateItemUpdate(
                    swrStore,
                    mediaStateSync,
                    ItemPatch(
                        itemId = song.id,
                        favorite = !favorite,
                        item = song.toFindroidMusicFavorite(),
                    ),
                )
            }
        }
    }

    fun setAlbumFavorite(album: FindroidMusicAlbum, favorite: Boolean) {
        val updated = album.copy(favorite = favorite)
        propagateItemUpdate(
            swrStore,
            mediaStateSync,
            ItemPatch(
                itemId = album.id,
                favorite = favorite,
                item = updated.toFindroidMusicFavorite(),
            ),
        )
        viewModelScope.launch {
            val result = runCatching {
                if (favorite) repository.markAsFavorite(album.id)
                else repository.unmarkAsFavorite(album.id)
            }
            if (result.isSuccess) {
                swrStore.invalidateMediaLists()
            } else {
                propagateItemUpdate(
                    swrStore,
                    mediaStateSync,
                    ItemPatch(
                        itemId = album.id,
                        favorite = !favorite,
                        item = album.toFindroidMusicFavorite(),
                    ),
                )
            }
        }
    }

    fun setArtistFavorite(artist: FindroidMusicArtist, favorite: Boolean) {
        val updated = artist.copy(favorite = favorite)
        propagateItemUpdate(
            swrStore,
            mediaStateSync,
            ItemPatch(
                itemId = artist.id,
                favorite = favorite,
                item = updated.toFindroidMusicFavorite(),
            ),
        )
        viewModelScope.launch {
            val result = runCatching {
                if (favorite) repository.markAsFavorite(artist.id)
                else repository.unmarkAsFavorite(artist.id)
            }
            if (result.isSuccess) {
                swrStore.invalidateMediaLists()
            } else {
                propagateItemUpdate(
                    swrStore,
                    mediaStateSync,
                    ItemPatch(
                        itemId = artist.id,
                        favorite = !favorite,
                        item = artist.toFindroidMusicFavorite(),
                    ),
                )
            }
        }
    }
}
