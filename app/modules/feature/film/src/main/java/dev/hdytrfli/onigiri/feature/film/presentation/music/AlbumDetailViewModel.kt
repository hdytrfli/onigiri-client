package dev.hdytrfli.onigiri.feature.film.presentation.music

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hdytrfli.onigiri.feature.film.presentation.detail.DetailLoadRunner
import dev.hdytrfli.onigiri.feature.film.presentation.detail.DetailUiState
import dev.hdytrfli.onigiri.feature.film.presentation.detail.loadSection
import dev.hdytrfli.onigiri.models.DetailPreviewCache
import dev.hdytrfli.onigiri.models.FindroidMusicAlbum
import dev.hdytrfli.onigiri.models.FindroidMusicSong
import dev.hdytrfli.onigiri.player.local.music.MusicPlayerManager
import dev.hdytrfli.onigiri.repository.JellyfinRepository
import dev.hdytrfli.onigiri.settings.domain.AppPreferences
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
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
) : ViewModel() {
    private val _state = MutableStateFlow(AlbumDetailState())
    val state = _state.asStateFlow()

    private val loader = DetailLoadRunner()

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
            var songsError: Exception? = null
            val songs =
                try {
                    repository.getMusicSongs(albumId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    songsError = e
                    null
                }
            DetailPreviewCache.put(album)
            _state.update { s ->
                s.copy(
                    album = album,
                    songs =
                        songs?.sortedBy { song -> song.indexNumber ?: Int.MAX_VALUE } ?: s.songs,
                    detailsLoaded = true,
                    isRefreshing = false,
                    error = songsError,
                )
            }

            val showRecommendations = appPreferences.getValue(appPreferences.showRecommendations)
            val artistId = album.artistId
            _state.loadSection(
                fetch = {
                    if (showRecommendations && artistId != null) {
                        repository.getMusicAlbums(artistId).filter { it.id != albumId }
                    } else {
                        emptyList()
                    }
                },
                apply = { s, list ->
                    list.forEach { DetailPreviewCache.put(it) }
                    s.copy(
                        moreFromArtist = list,
                        showRecommendations = showRecommendations,
                    )
                },
                onFailure = { s ->
                    s.copy(
                        moreFromArtist = if (showRecommendations) s.moreFromArtist else emptyList(),
                        showRecommendations = showRecommendations,
                    )
                },
            )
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

    fun addToQueue() {
        val songs = _state.value.songs
        if (songs.isNotEmpty()) {
            playerManager.addToQueue(songs)
        }
    }

    fun toggleFavorite(albumId: UUID) {
        val album = _state.value.album ?: return
        viewModelScope.launch {
            val favorite = !album.favorite
            runCatching {
                if (favorite) {
                    repository.markAsFavorite(albumId)
                } else {
                    repository.unmarkAsFavorite(albumId)
                }
            }
                .onSuccess {
                    _state.update { it.copy(album = it.album?.copy(favorite = favorite)) }
                    _state.value.album?.let { DetailPreviewCache.put(it) }
                    swrStore.invalidateMediaLists()
                }
        }
    }

    fun retry(albumId: UUID) = load(albumId, fromPull = true)
}
