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
import dev.hdytrfli.onigiri.feature.film.presentation.detail.loadSection
import dev.hdytrfli.onigiri.models.DetailPreviewCache
import dev.hdytrfli.onigiri.models.FindroidMusicAlbum
import dev.hdytrfli.onigiri.models.FindroidMusicArtist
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

data class ArtistDetailState(
    val artist: FindroidMusicArtist? = null,
    val albums: List<FindroidMusicAlbum> = emptyList(),
    val similarArtists: List<FindroidMusicArtist> = emptyList(),
    val showRecommendations: Boolean = true,
    override val detailsLoaded: Boolean = false,
    override val error: Exception? = null,
    override val isRefreshing: Boolean = false,
) : DetailUiState

@HiltViewModel
class ArtistDetailViewModel
@Inject
constructor(
    private val repository: JellyfinRepository,
    private val playerManager: MusicPlayerManager,
    private val appPreferences: AppPreferences,
    private val swrStore: dev.hdytrfli.onigiri.swr.SwrStore,
    private val mediaStateSync: MediaStateSync,
) : ViewModel() {
    private val _state = MutableStateFlow(ArtistDetailState())
    val state = _state.asStateFlow()

    private val loader = DetailLoadRunner()

    init {
        viewModelScope.launch {
            mediaStateSync.patches.collect { patch ->
                val favorite = patch.favorite ?: return@collect
                _state.update { s ->
                    s.copy(
                        artist =
                            s.artist?.let {
                                if (it.id == patch.itemId) it.copy(favorite = favorite) else it
                            },
                        albums =
                            s.albums.map {
                                if (it.id == patch.itemId) it.copy(favorite = favorite) else it
                            },
                        similarArtists =
                            s.similarArtists.map {
                                if (it.id == patch.itemId) it.copy(favorite = favorite) else it
                            },
                    )
                }
            }
        }
    }

    /** Seed state during composition so cached pages never show the skeleton. */
    fun seed(artistId: UUID) {
        val current = _state.value.artist
        if (current != null) {
            if (current.id == artistId) return
            _state.update { ArtistDetailState() }
        }
        DetailPreviewCache.getAs<FindroidMusicArtist>(artistId)?.let { cached ->
            _state.update { it.copy(artist = cached) }
        }
    }

    fun load(artistId: UUID, fromPull: Boolean = false) {
        seed(artistId)
        loader.launch(
            scope = viewModelScope,
            state = _state,
            fromPull = fromPull,
            hasContent = { it.artist != null },
            start = { s, refreshing -> s.copy(error = null, isRefreshing = refreshing) },
            fail = { s, e -> s.copy(error = e, isRefreshing = false) },
        ) {
            val artist = repository.getMusicArtist(artistId) ?: error("Artist not found")
            var albumsError: Exception? = null
            val albums =
                try {
                    repository.getMusicAlbums(artistId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    albumsError = e
                    null
                }
            DetailPreviewCache.put(artist)
            albums?.forEach { DetailPreviewCache.put(it) }
            _state.update { s ->
                s.copy(
                    artist = artist,
                    albums = albums ?: s.albums,
                    detailsLoaded = true,
                    isRefreshing = false,
                    error = albumsError,
                )
            }

            val showRecommendations = appPreferences.getValue(appPreferences.showRecommendations)
            _state.loadSection(
                fetch = {
                    if (showRecommendations) {
                        repository.getSimilarArtists(artistId)
                    } else {
                        emptyList()
                    }
                },
                apply = { s, list ->
                    list.forEach { DetailPreviewCache.put(it) }
                    s.copy(
                        similarArtists = list,
                        showRecommendations = showRecommendations,
                    )
                },
                onFailure = { s ->
                    s.copy(
                        similarArtists = if (showRecommendations) s.similarArtists else emptyList(),
                        showRecommendations = showRecommendations,
                    )
                },
            )
        }
    }

    fun play(artistId: UUID, shuffle: Boolean = false) {
        viewModelScope.launch {
            val songs = repository.getMusicSongsByArtist(artistId)
            if (songs.isNotEmpty()) {
                playerManager.playSongs(songs = songs, shuffle = shuffle)
            }
        }
    }

    fun playNext(artistId: UUID) {
        viewModelScope.launch {
            val songs = repository.getMusicSongsByArtist(artistId)
            if (songs.isNotEmpty()) {
                playerManager.playNext(songs)
            }
        }
    }

    fun addToQueue(artistId: UUID) {
        viewModelScope.launch {
            val songs = repository.getMusicSongsByArtist(artistId)
            if (songs.isNotEmpty()) {
                playerManager.addToQueue(songs)
            }
        }
    }

    fun toggleFavorite(artistId: UUID) {
        val artist = _state.value.artist ?: return
        val favorite = !artist.favorite
        val updated = artist.copy(favorite = favorite)
        _state.update { it.copy(artist = updated) }
        DetailPreviewCache.put(updated)
        propagateItemUpdate(
            swrStore,
            mediaStateSync,
            ItemPatch(
                itemId = artistId,
                favorite = favorite,
                item = updated.toFindroidMusicFavorite(),
            ),
        )
        viewModelScope.launch {
            val result = runCatching {
                if (favorite) repository.markAsFavorite(artistId)
                else repository.unmarkAsFavorite(artistId)
            }
            if (result.isSuccess) {
                swrStore.invalidateMediaLists()
            } else {
                val reverted = artist.copy(favorite = !favorite)
                _state.update { it.copy(artist = reverted) }
                DetailPreviewCache.put(reverted)
                propagateItemUpdate(
                    swrStore,
                    mediaStateSync,
                    ItemPatch(
                        itemId = artistId,
                        favorite = !favorite,
                        item = reverted.toFindroidMusicFavorite(),
                    ),
                )
            }
        }
    }

    fun retry(artistId: UUID) = load(artistId, fromPull = true)
}
