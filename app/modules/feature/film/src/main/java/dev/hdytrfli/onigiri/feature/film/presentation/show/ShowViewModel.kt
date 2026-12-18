package dev.hdytrfli.onigiri.feature.film.presentation.show

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemPatch
import dev.hdytrfli.onigiri.feature.film.presentation.components.MediaStateSync
import dev.hdytrfli.onigiri.feature.film.presentation.components.patched
import dev.hdytrfli.onigiri.feature.film.presentation.components.propagateItemUpdate
import dev.hdytrfli.onigiri.feature.film.presentation.components.withPatch
import dev.hdytrfli.onigiri.feature.film.presentation.detail.DetailLoadRunner
import dev.hdytrfli.onigiri.feature.film.presentation.detail.loadSection
import dev.hdytrfli.onigiri.models.DetailPreviewCache
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidItemPerson
import dev.hdytrfli.onigiri.models.FindroidShow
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
class ShowViewModel
@Inject
constructor(
    private val repository: JellyfinRepository,
    private val appPreferences: AppPreferences,
    private val swrStore: SwrStore,
    private val mediaStateSync: MediaStateSync,
) : ViewModel() {
    private val _state = MutableStateFlow(ShowState())
    val state = _state.asStateFlow()

    private val loader = DetailLoadRunner()

    lateinit var showId: UUID

    init {
        viewModelScope.launch {
            mediaStateSync.patches.collect { patch ->
                _state.update { s ->
                    s.copy(
                        show = s.show.patched(patch),
                        nextUp = s.nextUp.patched(patch),
                        seasons = s.seasons.patched(patch),
                        recommendations = s.recommendations.patched(patch),
                        collections = s.collections.patched(patch),
                    )
                }
            }
        }
    }

    /** Seed state during composition so cached pages never show the skeleton. */
    fun seed(showId: UUID) {
        this.showId = showId
        val existing = _state.value.show
        if (existing != null) {
            if (existing.id == showId) return
            _state.update { ShowState() }
        }
        DetailPreviewCache.getAs<FindroidShow>(showId)?.let { cached ->
            _state.update { s ->
                s.copy(
                    show = cached,
                    seasons = cached.seasons,
                    seasonsLoaded = cached.seasons.isNotEmpty(),
                    nextUp = cached.seasons.firstOrNull()?.episodes?.firstOrNull(),
                )
            }
        }
    }

    fun load(showId: UUID, fromPull: Boolean = false) {
        seed(showId)
        loader.launch(
            scope = viewModelScope,
            state = _state,
            fromPull = fromPull,
            hasContent = { it.show != null },
            start = { s, refreshing -> s.copy(error = null, isRefreshing = refreshing) },
            fail = { s, e -> s.copy(error = e, isRefreshing = false) },
        ) {
            val show = repository.getShow(showId)
            val actors = getActors(show)
            val guestStars = getGuestStars(show)
            val directors = getDirectors(show)
            val writers = getWriters(show)
            // Header and cast appear first; keep any already-loaded seasons in place so
            // returning from an episode never drops the seasons row below the cast.
            val cachedSeasons = _state.value.seasons.ifEmpty { show.seasons }
            _state.update { s ->
                s.copy(
                    show = show,
                    detailsLoaded = true,
                    seasons = cachedSeasons,
                    seasonsLoaded = s.seasonsLoaded || cachedSeasons.isNotEmpty(),
                    actors = actors,
                    guestStars = guestStars,
                    directors = directors,
                    writers = writers,
                    studios = show.studios,
                    originalLanguage = show.originalLanguage,
                    isRefreshing = false,
                    error = null,
                )
            }
            DetailPreviewCache.putShow(show.copy(seasons = cachedSeasons))
            coroutineScope {
                launch {
                    _state.loadSection(
                        fetch = { getNextUp(showId) },
                        apply = { s, nextUp ->
                            s.copy(
                                nextUp = nextUp,
                                originalLanguage = s.originalLanguage ?: nextUp?.originalLanguage,
                            )
                        },
                        onFailure = { it },
                    )
                }
                launch {
                    _state.loadSection(
                        fetch = {
                            repository.getSeasons(showId).map { season ->
                                season.copy(
                                    communityRating =
                                        season.communityRating ?: show.communityRating,
                                    officialRating = season.officialRating ?: show.officialRating,
                                )
                            }
                        },
                        apply = { s, seasons ->
                            seasons.forEach { DetailPreviewCache.put(it) }
                            s.show?.let { DetailPreviewCache.putShow(it.copy(seasons = seasons)) }
                            s.copy(seasons = seasons, seasonsLoaded = true)
                        },
                        onFailure = { s ->
                            if (!s.seasonsLoaded) s.copy(seasonsLoaded = true) else s
                        },
                    )
                }
                val showRecommendations =
                    appPreferences.getValue(appPreferences.showRecommendations)
                if (!showRecommendations) {
                    _state.update { it.copy(showRecommendations = false) }
                } else {
                    launch {
                        _state.loadSection(
                            fetch = { repository.getSimilarItems(showId) },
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
                            fetch = { repository.getItemCollections(showId) },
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

    private suspend fun getDirectors(item: FindroidShow): List<FindroidItemPerson> {
        return withContext(Dispatchers.Default) {
            item.people.filter { it.type == PersonKind.DIRECTOR }
        }
    }

    private suspend fun getWriters(item: FindroidShow): List<FindroidItemPerson> {
        return withContext(Dispatchers.Default) {
            item.people.filter { it.type == PersonKind.WRITER }
        }
    }

    fun onAction(action: ShowAction) {
        when (action) {
            is ShowAction.MarkAsPlayed -> updateShow(played = true, resetPosition = true)
            is ShowAction.UnmarkAsPlayed -> updateShow(played = false)
            is ShowAction.MarkAsFavorite -> updateShow(favorite = true)
            is ShowAction.UnmarkAsFavorite -> updateShow(favorite = false)
            else -> Unit
        }
    }

    private fun updateShow(
        played: Boolean? = null,
        favorite: Boolean? = null,
        resetPosition: Boolean = false,
    ) {
        val basePatch =
            ItemPatch(
                itemId = showId,
                played = played,
                favorite = favorite,
                resetPlaybackPosition = resetPosition,
            )
        val updated = _state.value.show?.withPatch(basePatch) as? FindroidShow
        val patch = basePatch.copy(item = updated)
        _state.update { s -> s.copy(show = updated) }
        updated?.let { DetailPreviewCache.put(it) }
        propagateItemUpdate(swrStore, mediaStateSync, patch)
        viewModelScope.launch {
            val result = runCatching {
                when {
                    played == true -> repository.markAsPlayed(showId)
                    played == false -> repository.markAsUnplayed(showId)
                    favorite == true -> repository.markAsFavorite(showId)
                    favorite == false -> repository.unmarkAsFavorite(showId)
                }
            }
            if (result.isSuccess) {
                swrStore.invalidateMediaLists()
            }
        }
    }
}
