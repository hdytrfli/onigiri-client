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
import dev.hdytrfli.onigiri.models.FindroidMusicArtist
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
    private var loadStartedFor: UUID? = null

    /** Loads once when opened; returning from a child page keeps the existing state. */
    fun ensureLoaded(artistId: UUID) {
        if (loadStartedFor == artistId) return
        loadStartedFor = artistId
        load(artistId)
    }

    init {
        viewModelScope.launch {
            mediaStateSync.patches.collect { patch ->
                val artistReplacement = patch.artistReplacement
                val favorite = patch.favorite
                if (artistReplacement == null && favorite == null) return@collect
                _state.update { s ->
                    val artist =
                        when {
                            artistReplacement != null && s.artist?.id == patch.itemId ->
                                artistReplacement
                            favorite != null && s.artist?.id == patch.itemId ->
                                s.artist.copy(favorite = favorite)
                            else -> s.artist
                        }
                    val albums =
                        if (favorite == null) {
                            s.albums
                        } else {
                            s.albums.map {
                                if (it.id == patch.itemId) it.copy(favorite = favorite) else it
                            }
                        }
                    val similarArtists =
                        s.similarArtists.map {
                            when {
                                artistReplacement != null && it.id == patch.itemId ->
                                    artistReplacement
                                favorite != null && it.id == patch.itemId ->
                                    it.copy(favorite = favorite)
                                else -> it
                            }
                        }
                    s.copy(artist = artist, albums = albums, similarArtists = similarArtists)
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
        loadStartedFor = artistId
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
            val showRecommendations = appPreferences.getValue(appPreferences.showRecommendations)
            var albumsError: Exception? = null
            val (albums, similarArtists) =
                coroutineScope {
                    val albumsDeferred = async {
                        try {
                            Result.success(repository.getMusicAlbums(artistId))
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            albumsError = e
                            Result.failure(e)
                        }
                    }
                    val similarDeferred = async {
                        if (!showRecommendations) {
                            Result.success(emptyList<FindroidMusicArtist>())
                        } else {
                            try {
                                Result.success(repository.getSimilarArtists(artistId))
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Result.failure(e)
                            }
                        }
                    }
                    albumsDeferred.await() to similarDeferred.await()
                }
            val loadedAlbums = albums.getOrNull()
            val loadedSimilar = similarArtists.getOrNull()
            // Whole page updates together; stale content stays while refreshing.
            _state.update { s ->
                s.copy(
                    artist = artist,
                    albums = loadedAlbums ?: s.albums,
                    detailsLoaded = true,
                    similarArtists =
                        if (showRecommendations) {
                            loadedSimilar ?: s.similarArtists
                        } else {
                            emptyList()
                        },
                    showRecommendations = showRecommendations,
                    isRefreshing = false,
                    error = albumsError,
                )
            }
            DetailPreviewCache.put(artist)
            loadedAlbums?.forEach { DetailPreviewCache.put(it) }
            loadedSimilar?.forEach { DetailPreviewCache.put(it) }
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
