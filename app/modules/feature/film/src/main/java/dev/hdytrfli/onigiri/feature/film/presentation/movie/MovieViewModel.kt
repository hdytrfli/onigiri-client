package dev.hdytrfli.onigiri.feature.film.presentation.movie

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hdytrfli.onigiri.feature.film.domain.VideoMetadataParser
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemContentRefresher
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemPatch
import dev.hdytrfli.onigiri.feature.film.presentation.components.MediaStateSync
import dev.hdytrfli.onigiri.feature.film.presentation.components.patched
import dev.hdytrfli.onigiri.feature.film.presentation.components.propagateItemUpdate
import dev.hdytrfli.onigiri.feature.film.presentation.components.withPatch
import dev.hdytrfli.onigiri.feature.film.presentation.detail.DetailLoadRunner
import dev.hdytrfli.onigiri.models.DetailPreviewCache
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.models.FindroidItemPerson
import dev.hdytrfli.onigiri.models.FindroidMovie
import dev.hdytrfli.onigiri.repository.JellyfinRepository
import dev.hdytrfli.onigiri.settings.domain.AppPreferences
import dev.hdytrfli.onigiri.swr.SwrStore
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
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
    private val refresher: ItemContentRefresher,
) : ViewModel() {
    private val _state = MutableStateFlow(MovieState())
    val state = _state.asStateFlow()

    private val loader = DetailLoadRunner()
    private var loadStartedFor: UUID? = null

    /** Loads once when opened; returning from a child page keeps the existing state. */
    fun ensureLoaded(movieId: UUID) {
        if (loadStartedFor == movieId) return
        loadStartedFor = movieId
        load(movieId)
    }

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
        loadStartedFor = movieId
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
            val showRecommendations = appPreferences.getValue(appPreferences.showRecommendations)
            val (recommendations, collections) =
                if (!showRecommendations) {
                    emptyList<FindroidItem>() to emptyList<FindroidItem>()
                } else {
                    coroutineScope {
                        val recommendationsDeferred = async {
                            try {
                                repository.getSimilarItems(movieId)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                null
                            }
                        }
                        val collectionsDeferred = async {
                            try {
                                repository.getItemCollections(movieId)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                null
                            }
                        }
                        recommendationsDeferred.await() to collectionsDeferred.await()
                    }
                }
            // Whole page updates together; stale content stays while refreshing.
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
                    recommendations =
                        if (showRecommendations) {
                            recommendations ?: s.recommendations
                        } else {
                            emptyList()
                        },
                    collections =
                        if (showRecommendations) {
                            collections ?: s.collections
                        } else {
                            emptyList()
                        },
                    recommendationsLoaded = true,
                    collectionsLoaded = true,
                    showRecommendations = showRecommendations,
                    isRefreshing = false,
                    error = null,
                )
            }
            DetailPreviewCache.put(movie)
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
        val original = _state.value.movie
        val basePatch =
            ItemPatch(
                itemId = movieId,
                played = played,
                favorite = favorite,
                resetPlaybackPosition = resetPosition,
            )
        val updated = original?.withPatch(basePatch) as? FindroidMovie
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
                if (played != null) refresher.refreshAfterPlayed(movieId)
                swrStore.invalidateMediaLists()
            } else if (original != null) {
                propagateItemUpdate(
                    swrStore,
                    mediaStateSync,
                    ItemPatch(itemId = movieId, replacement = original),
                )
            }
        }
    }
}
