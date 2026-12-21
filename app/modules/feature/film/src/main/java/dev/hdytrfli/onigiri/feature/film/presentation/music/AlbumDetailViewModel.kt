package dev.hdytrfli.onigiri.feature.film.presentation.music

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemPatch
import dev.hdytrfli.onigiri.feature.film.presentation.components.MediaStateSync
import dev.hdytrfli.onigiri.feature.film.presentation.components.propagateItemUpdate
import dev.hdytrfli.onigiri.feature.film.presentation.components.toFindroidMusicFavorite
import dev.hdytrfli.onigiri.feature.film.presentation.detail.DetailLoadRunner
import dev.hdytrfli.onigiri.feature.film.presentation.detail.DetailUiState
import dev.hdytrfli.onigiri.models.DetailPreviewCache
import dev.hdytrfli.onigiri.models.FindroidMusicAlbum
import dev.hdytrfli.onigiri.models.FindroidMusicSong
import dev.hdytrfli.onigiri.player.local.music.MusicPlayerManager
import dev.hdytrfli.onigiri.repository.JellyfinRepository
import dev.hdytrfli.onigiri.settings.domain.AppPreferences
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AlbumDetailState(
    val album: FindroidMusicAlbum? = null,
    val songs: List<FindroidMusicSong> = emptyList(),
    val moreFromArtist: List<FindroidMusicAlbum> = emptyList(),
    val showRecommendations: Boolean = true,
    override val detailsLoaded: Boolean = false,
    override val error: Exception? = null,
    override val isRefreshing: Boolean = false,
) : DetailUiState

@HiltViewModel
class AlbumDetailViewModel
@Inject
constructor(
    private val repository: JellyfinRepository,
    private val playerManager: MusicPlayerManager,
    private val appPreferences: AppPreferences,
    private val swrStore: dev.hdytrfli.onigiri.swr.SwrStore,
    private val mediaStateSync: MediaStateSync,
) : ViewModel() {
    private val _state = MutableStateFlow(AlbumDetailState())
    val state = _state.asStateFlow()

    private val loader = DetailLoadRunner()
    private var loadStartedFor: UUID? = null

    /** Loads once when opened; returning from a child page keeps the existing state. */
    fun ensureLoaded(albumId: UUID) {
        if (loadStartedFor == albumId) return
        loadStartedFor = albumId
        load(albumId)
    }

    init {
        viewModelScope.launch {
            mediaStateSync.patches.collect { patch ->
                val albumReplacement = patch.albumReplacement
                val favorite = patch.favorite
                if (albumReplacement == null && favorite == null) return@collect
                _state.update { s ->
                    val album =
                        when {
                            albumReplacement != null && s.album?.id == patch.itemId ->
                                albumReplacement
                            favorite != null && s.album?.id == patch.itemId ->
                                s.album.copy(favorite = favorite)
                            else -> s.album
                        }
                    val songs =
                        if (s.album?.id == patch.itemId) {
                            s.songs
                        } else if (favorite != null) {
                            s.songs.map {
                                if (it.id == patch.itemId) it.copy(favorite = favorite) else it
                            }
                        } else {
                            s.songs
                        }
                    val moreFromArtist =
                        s.moreFromArtist.map {
                            when {
                                albumReplacement != null && it.id == patch.itemId ->
                                    albumReplacement
                                favorite != null && it.id == patch.itemId ->
                                    it.copy(favorite = favorite)
                                else -> it
                            }
                        }
                    s.copy(album = album, songs = songs, moreFromArtist = moreFromArtist)
                }
            }
        }
    }

    /** Seed state during composition so cached pages never show the skeleton. */
    fun seed(albumId: UUID) {
        val current = _state.value.album
        if (current != null) {
            if (current.id == albumId) return
            _state.update { AlbumDetailState() }
        }
        DetailPreviewCache.getAs<FindroidMusicAlbum>(albumId)?.let { cached ->
            _state.update { it.copy(album = cached) }
        }
    }

    fun load(albumId: UUID, fromPull: Boolean = false) {
        loadStartedFor = albumId
        seed(albumId)
        loader.launch(
            scope = viewModelScope,
            state = _state,
            fromPull = fromPull,
            hasContent = { it.album != null },
            start = { s, refreshing -> s.copy(error = null, isRefreshing = refreshing) },
            fail = { s, e -> s.copy(error = e, isRefreshing = false) },
        ) {
            val album = repository.getMusicAlbum(albumId) ?: error("Album not found")
            val showRecommendations = appPreferences.getValue(appPreferences.showRecommendations)
            val artistId = album.artistId
            var songsError: Exception? = null
            val (songs, moreFromArtist) =
                coroutineScope {
                    val songsDeferred = async {
                        try {
                            Result.success(repository.getMusicSongs(albumId))
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            songsError = e
                            Result.failure(e)
                        }
                    }
                    val moreFromArtistDeferred = async {
                        if (!showRecommendations || artistId == null) {
                            Result.success(emptyList<FindroidMusicAlbum>())
                        } else {
                            try {
                                Result.success(
                                    repository.getMusicAlbums(artistId).filter { it.id != albumId }
                                )
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Result.failure(e)
                            }
                        }
                    }
                    songsDeferred.await() to moreFromArtistDeferred.await()
                }
            val loadedSongs = songs.getOrNull()
            val loadedAlbums = moreFromArtist.getOrNull()
            // Whole page updates together; stale content stays while refreshing.
            _state.update { s ->
                s.copy(
                    album = album,
                    songs =
                        loadedSongs?.sortedBy { song -> song.indexNumber ?: Int.MAX_VALUE }
                            ?: s.songs,
                    detailsLoaded = true,
                    moreFromArtist =
                        if (showRecommendations) {
                            loadedAlbums ?: s.moreFromArtist
                        } else {
                            emptyList()
                        },
                    showRecommendations = showRecommendations,
                    isRefreshing = false,
                    error = songsError,
                )
            }
            DetailPreviewCache.put(album)
            loadedAlbums?.forEach { DetailPreviewCache.put(it) }
        }
    }

    fun play(songId: UUID? = null, shuffle: Boolean = false) {
        val songs = _state.value.songs
        if (songs.isEmpty()) return
        val index = songId?.let { id -> songs.indexOfFirst { it.id == id } } ?: 0
        playerManager.playSongs(
            songs = songs,
            startIndex = index.coerceAtLeast(0),
            shuffle = shuffle,
        )
    }

    fun playNext() {
        val songs = _state.value.songs
        if (songs.isNotEmpty()) {
            playerManager.playNext(songs)
        }
    }

    fun playNextSong(song: FindroidMusicSong) {
        playerManager.playNext(listOf(song))
    }

    fun addToQueue() {
        val songs = _state.value.songs
        if (songs.isNotEmpty()) {
            playerManager.addToQueue(songs)
        }
    }

    fun addSongToQueue(song: FindroidMusicSong) {
        playerManager.addToQueue(listOf(song))
    }

    fun toggleSongFavorite(song: FindroidMusicSong) {
        val current = _state.value.songs.firstOrNull { it.id == song.id } ?: song
        val favorite = !current.favorite
        val updated = current.copy(favorite = favorite)
        _state.update { s -> s.copy(songs = s.songs.map { if (it.id == song.id) updated else it }) }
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
                _state.update { s ->
                    s.copy(songs = s.songs.map { if (it.id == song.id) current else it })
                }
                propagateItemUpdate(
                    swrStore,
                    mediaStateSync,
                    ItemPatch(
                        itemId = song.id,
                        favorite = !favorite,
                        item = current.toFindroidMusicFavorite(),
                    ),
                )
            }
        }
    }

    fun toggleFavorite(albumId: UUID) {
        val album = _state.value.album ?: return
        val favorite = !album.favorite
        val updated = album.copy(favorite = favorite)
        _state.update { it.copy(album = updated) }
        DetailPreviewCache.put(updated)
        propagateItemUpdate(
            swrStore,
            mediaStateSync,
            ItemPatch(
                itemId = albumId,
                favorite = favorite,
                item = updated.toFindroidMusicFavorite(),
            ),
        )
        viewModelScope.launch {
            val result = runCatching {
                if (favorite) repository.markAsFavorite(albumId)
                else repository.unmarkAsFavorite(albumId)
            }
            if (result.isSuccess) {
                swrStore.invalidateMediaLists()
            } else {
                val reverted = album.copy(favorite = !favorite)
                _state.update { it.copy(album = reverted) }
                DetailPreviewCache.put(reverted)
                propagateItemUpdate(
                    swrStore,
                    mediaStateSync,
                    ItemPatch(
                        itemId = albumId,
                        favorite = !favorite,
                        item = reverted.toFindroidMusicFavorite(),
                    ),
                )
            }
        }
    }

    fun retry(albumId: UUID) = load(albumId, fromPull = true)
}
