package dev.hdytrfli.onigiri.feature.film.presentation.movie

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hdytrfli.onigiri.feature.film.domain.VideoMetadataParser
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemPatch
import dev.hdytrfli.onigiri.feature.film.presentation.components.MediaStateSync
import dev.hdytrfli.onigiri.feature.film.presentation.components.patched
import dev.hdytrfli.onigiri.feature.film.presentation.components.propagateItemUpdate
import dev.hdytrfli.onigiri.feature.film.presentation.components.withPatch
import dev.hdytrfli.onigiri.feature.film.presentation.detail.DetailLoadRunner
import dev.hdytrfli.onigiri.feature.film.presentation.detail.loadSection
import dev.hdytrfli.onigiri.models.DetailPreviewCache
import dev.hdytrfli.onigiri.models.FindroidItemPerson
import dev.hdytrfli.onigiri.models.FindroidMovie
import dev.hdytrfli.onigiri.repository.JellyfinRepository
import dev.hdytrfli.onigiri.settings.domain.AppPreferences
import dev.hdytrfli.onigiri.swr.SwrStore
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.model.api.PersonKind

@HiltViewModel
class MovieViewModel
@Inject
constructor(
    private val repository: JellyfinRepository,
    private val appPreferences: AppPreferences,
    private val videoMetadataParser: VideoMetadataParser,
    private val swrStore: SwrStore,
    private val mediaStateSync: MediaStateSync,
) : ViewModel() {
    private val _state = MutableStateFlow(MovieState())
    val state = _state.asStateFlow()

    private val loader = DetailLoadRunner()

    lateinit var movieId: UUID

    init {
        viewModelScope.launch {
            mediaStateSync.patches.collect { patch ->
                _state.update { s ->
                    s.copy(
                        movie = s.movie.patched(patch),
                        recommendations = s.recommendations.patched(patch),
                        collections = s.collections.patched(patch),
                    )
                }
            }
        }
    }

    /** Seed state during composition so cached pages never show the skeleton. */
    fun seed(movieId: UUID) {
        this.movieId = movieId
        val existing = _state.value.movie
        if (existing != null) {
            if (existing.id == movieId) return
            _state.update { MovieState() }
        }
        DetailPreviewCache.getAs<FindroidMovie>(movieId)?.let { cached ->
            _state.update { it.copy(movie = cached) }
        }
    }

    fun load(movieId: UUID, fromPull: Boolean = false) {
        seed(movieId)
        loader.launch(
            scope = viewModelScope,
            state = _state,
            fromPull = fromPull,
            hasContent = { it.movie != null },
            start = { s, refreshing -> s.copy(error = null, isRefreshing = refreshing) },
            fail = { s, e -> s.copy(error = e, isRefreshing = false) },
        ) {
            val movie = repository.getMovie(movieId)
            val actors = getActors(movie)
            val guestStars = getGuestStars(movie)
            val directors = getDirectors(movie)
            val writers = getWriters(movie)
            val source = movie.sources.firstOrNull()
            val metadata = source?.let { videoMetadataParser.parse(it) }
            // The header, cast and crew appear as soon as the item itself arrives.
            _state.update { s ->
                s.copy(
                    movie = movie,
                    detailsLoaded = true,
                    guestStars = guestStars,
                    actors = actors,
                    directors = directors,
                    writers = writers,
                    studios = movie.studios,
                    originalLanguage = movie.originalLanguage,
                    videoMetadata = metadata,
                    isRefreshing = false,
                    error = null,
                )
            }
            DetailPreviewCache.put(movie)
            val showRecommendations = appPreferences.getValue(appPreferences.showRecommendations)
            if (!showRecommendations) {
                _state.update { it.copy(showRecommendations = false) }
            } else {
                coroutineScope {
                    launch {
                        _state.loadSection(
                            fetch = { repository.getSimilarItems(movieId) },
                            apply = { s, recommendations ->
                                s.copy(
                                    recommendations = recommendations,
                                    recommendationsLoaded = true,
                                    showRecommendations = true,
                                )
                            },
                            onFailure = { s ->
                                if (!s.recommendationsLoaded) {
                                    s.copy(recommendationsLoaded = true)
                                } else {
                                    s
                                }
                            },
                        )
                    }
                    launch {
                        _state.loadSection(
                            fetch = { repository.getItemCollections(movieId) },
                            apply = { s, collections ->
                                s.copy(
                                    collections = collections,
                                    collectionsLoaded = true,
                                )
                            },
                            onFailure = { s ->
                                if (!s.collectionsLoaded) s.copy(collectionsLoaded = true) else s
                            },
                        )
                    }
                }
            }
        }
    }

    private suspend fun getActors(item: FindroidMovie): List<FindroidItemPerson> {
        return withContext(Dispatchers.Default) {
            item.people.filter { it.type == PersonKind.ACTOR }
        }
    }

    private suspend fun getGuestStars(item: FindroidMovie): List<FindroidItemPerson> {
        return withContext(Dispatchers.Default) {
            item.people.filter { it.type == PersonKind.GUEST_STAR }
        }
    }

    private suspend fun getDirectors(item: FindroidMovie): List<FindroidItemPerson> {
        return withContext(Dispatchers.Default) {
            item.people.filter { it.type == PersonKind.DIRECTOR }
        }
    }

    private suspend fun getWriters(item: FindroidMovie): List<FindroidItemPerson> {
        return withContext(Dispatchers.Default) {
            item.people.filter { it.type == PersonKind.WRITER }
        }
    }

    fun onAction(action: MovieAction) {
        when (action) {
            is MovieAction.MarkAsPlayed -> updateMovie(played = true, resetPosition = true)
            is MovieAction.UnmarkAsPlayed -> updateMovie(played = false)
            is MovieAction.MarkAsFavorite -> updateMovie(favorite = true)
            is MovieAction.UnmarkAsFavorite -> updateMovie(favorite = false)
            else -> Unit
        }
    }

    private fun updateMovie(
        played: Boolean? = null,
        favorite: Boolean? = null,
        resetPosition: Boolean = false,
    ) {
        val basePatch =
            ItemPatch(
                itemId = movieId,
                played = played,
                favorite = favorite,
                resetPlaybackPosition = resetPosition,
            )
        val updated = _state.value.movie?.withPatch(basePatch) as? FindroidMovie
        val patch = basePatch.copy(item = updated)
        _state.update { s -> s.copy(movie = updated) }
        updated?.let { DetailPreviewCache.put(it) }
        propagateItemUpdate(swrStore, mediaStateSync, patch)
        viewModelScope.launch {
            val result = runCatching {
                when {
                    played == true -> repository.markAsPlayed(movieId)
                    played == false -> repository.markAsUnplayed(movieId)
                    favorite == true -> repository.markAsFavorite(movieId)
                    favorite == false -> repository.unmarkAsFavorite(movieId)
                }
            }
            if (result.isSuccess) {
                swrStore.invalidateMediaLists()
            }
        }
    }
}
