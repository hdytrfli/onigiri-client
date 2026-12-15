package dev.hdytrfli.onigiri.feature.film.presentation.movie

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hdytrfli.onigiri.feature.film.domain.VideoMetadataParser
import dev.hdytrfli.onigiri.models.FindroidItemPerson
import dev.hdytrfli.onigiri.models.FindroidMovie
import dev.hdytrfli.onigiri.models.ItemPreviewCache
import dev.hdytrfli.onigiri.repository.JellyfinRepository
import dev.hdytrfli.onigiri.settings.domain.AppPreferences
import dev.hdytrfli.onigiri.swr.SwrStore
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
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
) : ViewModel() {
    private val _state = MutableStateFlow(MovieState())
    val state = _state.asStateFlow()

    lateinit var movieId: UUID

    /** Seed state during composition so cached pages never show the skeleton. */
    fun seed(movieId: UUID) {
        ItemPreviewCache.getAs<FindroidMovie>(movieId)?.let { cached ->
            _state.value = _state.value.copy(movie = cached)
        }
    }

    fun loadMovie(movieId: UUID, fromPull: Boolean = false) {
        seed(movieId)
        this.movieId = movieId
        viewModelScope.launch {
            _state.emit(
                _state.value.copy(
                    error = null,
                    isRefreshing = fromPull && _state.value.movie != null,
                )
            )
            try {
                val movie = repository.getMovie(movieId)
                val actors = getActors(movie)
                // The header, cast and crew appear as soon as the item itself arrives.
                _state.emit(
                    _state.value.copy(
                        movie = movie,
                        detailsLoaded = true,
                        guestStars = getGuestStars(movie),
                        actors = actors,
                        director = getDirector(movie),
                        writers = getWriters(movie),
                    )
                )
                val source = movie.sources.firstOrNull()
                if (source != null) {
                    val metadata = videoMetadataParser.parse(source)
                    _state.emit(_state.value.copy(videoMetadata = metadata))
                }
                val showRecommendations =
                    appPreferences.getValue(appPreferences.showRecommendations)
                if (!showRecommendations) {
                    _state.emit(_state.value.copy(showRecommendations = false))
                } else {
                    coroutineScope {
                        launch {
                            val recommendations = runCatching {
                                repository.getSimilarItems(movieId)
                            }
                                .getOrDefault(emptyList())
                            _state.emit(
                                _state.value.copy(
                                    recommendations = recommendations,
                                    recommendationsLoaded = true,
                                    showRecommendations = true,
                                )
                            )
                        }
                        launch {
                            val collections = runCatching {
                                repository.getItemCollections(movieId)
                            }
                                .getOrDefault(emptyList())
                            _state.emit(
                                _state.value.copy(
                                    collections = collections,
                                    collectionsLoaded = true,
                                )
                            )
                        }
                    }
                }
                _state.emit(_state.value.copy(isRefreshing = false))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.emit(_state.value.copy(error = e, isRefreshing = false))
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

    private suspend fun getDirector(item: FindroidMovie): FindroidItemPerson? {
        return withContext(Dispatchers.Default) {
            item.people.firstOrNull { it.type == PersonKind.DIRECTOR }
        }
    }

    private suspend fun getWriters(item: FindroidMovie): List<FindroidItemPerson> {
        return withContext(Dispatchers.Default) {
            item.people.filter { it.type == PersonKind.WRITER }
        }
    }

    fun onAction(action: MovieAction) {
        when (action) {
            is MovieAction.MarkAsPlayed -> {
                _state.value =
                    _state.value.copy(
                        movie = _state.value.movie?.copy(played = true, playbackPositionTicks = 0)
                    )
                mutate { repository.markAsPlayed(movieId) }
            }
            is MovieAction.UnmarkAsPlayed -> {
                _state.value = _state.value.copy(movie = _state.value.movie?.copy(played = false))
                mutate { repository.markAsUnplayed(movieId) }
            }
            is MovieAction.MarkAsFavorite -> {
                _state.value = _state.value.copy(movie = _state.value.movie?.copy(favorite = true))
                mutate { repository.markAsFavorite(movieId) }
            }
            is MovieAction.UnmarkAsFavorite -> {
                _state.value = _state.value.copy(movie = _state.value.movie?.copy(favorite = false))
                mutate { repository.unmarkAsFavorite(movieId) }
            }
            else -> Unit
        }
    }

    private fun mutate(block: suspend () -> Unit) {
        viewModelScope.launch {
            if (runCatching { block() }.isSuccess) {
                swrStore.invalidateMediaLists()
            }
        }
    }
}
