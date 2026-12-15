package dev.hdytrfli.onigiri.feature.film.presentation.show

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidItemPerson
import dev.hdytrfli.onigiri.models.FindroidShow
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
class ShowViewModel
@Inject
constructor(
    private val repository: JellyfinRepository,
    private val appPreferences: AppPreferences,
    private val swrStore: SwrStore,
) : ViewModel() {
    private val _state = MutableStateFlow(ShowState())
    val state = _state.asStateFlow()

    lateinit var showId: UUID

    /** Seed state during composition so cached pages never show the skeleton. */
    fun seed(showId: UUID) {
        ItemPreviewCache.getAs<FindroidShow>(showId)?.let { cached ->
            _state.value =
                _state.value.copy(
                    show = cached,
                    seasons = cached.seasons,
                    nextUp = cached.seasons.firstOrNull()?.episodes?.firstOrNull(),
                )
        }
    }

    fun loadShow(showId: UUID, fromPull: Boolean = false) {
        seed(showId)
        this.showId = showId
        viewModelScope.launch {
            _state.emit(
                _state.value.copy(
                    error = null,
                    isRefreshing = fromPull && _state.value.show != null,
                )
            )
            try {
                val show = repository.getShow(showId)
                val current = _state.value
                // Header and cast appear first; keep any already-loaded seasons in place so
                // returning from an episode never drops the seasons row below the cast.
                _state.emit(
                    current.copy(
                        show = show,
                        detailsLoaded = true,
                        seasons = current.seasons.ifEmpty { show.seasons },
                        seasonsLoaded = current.seasonsLoaded || show.seasons.isNotEmpty(),
                        actors = getActors(show),
                        guestStars = getGuestStars(show),
                        director = getDirector(show),
                        writers = getWriters(show),
                    )
                )
                coroutineScope {
                    launch {
                        val nextUp = getNextUp(showId)
                        _state.emit(_state.value.copy(nextUp = nextUp))
                    }
                    launch {
                        val seasons = runCatching {
                            repository.getSeasons(showId)
                        }
                            .getOrDefault(emptyList())
                            .map { season ->
                                season.copy(
                                    communityRating =
                                        season.communityRating ?: show.communityRating,
                                    officialRating = season.officialRating ?: show.officialRating,
                                )
                            }
                        _state.emit(_state.value.copy(seasons = seasons, seasonsLoaded = true))
                    }
                }
                val showRecommendations =
                    appPreferences.getValue(appPreferences.showRecommendations)
                if (!showRecommendations) {
                    _state.emit(_state.value.copy(showRecommendations = false))
                } else {
                    coroutineScope {
                        launch {
                            val recommendations = runCatching {
                                repository.getSimilarItems(showId)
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
                                repository.getItemCollections(showId)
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

    private suspend fun getNextUp(showId: UUID): FindroidEpisode? {
        val nextUpItems = repository.getNextUp(showId)
        return nextUpItems.getOrNull(0)
    }

    private suspend fun getActors(item: FindroidShow): List<FindroidItemPerson> {
        return withContext(Dispatchers.Default) {
            item.people.filter { it.type == PersonKind.ACTOR }
        }
    }

    private suspend fun getGuestStars(item: FindroidShow): List<FindroidItemPerson> {
        return withContext(Dispatchers.Default) {
            item.people.filter { it.type == PersonKind.GUEST_STAR }
        }
    }

    private suspend fun getDirector(item: FindroidShow): FindroidItemPerson? {
        return withContext(Dispatchers.Default) {
            item.people.firstOrNull { it.type == PersonKind.DIRECTOR }
        }
    }

    private suspend fun getWriters(item: FindroidShow): List<FindroidItemPerson> {
        return withContext(Dispatchers.Default) {
            item.people.filter { it.type == PersonKind.WRITER }
        }
    }

    fun onAction(action: ShowAction) {
        when (action) {
            is ShowAction.MarkAsPlayed -> {
                _state.value =
                    _state.value.copy(
                        show = _state.value.show?.copy(played = true, playbackPositionTicks = 0)
                    )
                mutate { repository.markAsPlayed(showId) }
            }
            is ShowAction.UnmarkAsPlayed -> {
                _state.value = _state.value.copy(show = _state.value.show?.copy(played = false))
                mutate { repository.markAsUnplayed(showId) }
            }
            is ShowAction.MarkAsFavorite -> {
                _state.value = _state.value.copy(show = _state.value.show?.copy(favorite = true))
                mutate { repository.markAsFavorite(showId) }
            }
            is ShowAction.UnmarkAsFavorite -> {
                _state.value = _state.value.copy(show = _state.value.show?.copy(favorite = false))
                mutate { repository.unmarkAsFavorite(showId) }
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
