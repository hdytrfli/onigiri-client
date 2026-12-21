package dev.hdytrfli.onigiri.feature.film.presentation.show

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemContentRefresher
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemPatch
import dev.hdytrfli.onigiri.feature.film.presentation.components.MediaStateSync
import dev.hdytrfli.onigiri.feature.film.presentation.components.patched
import dev.hdytrfli.onigiri.feature.film.presentation.components.propagateItemUpdate
import dev.hdytrfli.onigiri.feature.film.presentation.components.withPatch
import dev.hdytrfli.onigiri.feature.film.presentation.detail.DetailLoadRunner
import dev.hdytrfli.onigiri.models.DetailPreviewCache
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.models.FindroidItemPerson
import dev.hdytrfli.onigiri.models.FindroidSeason
import dev.hdytrfli.onigiri.models.FindroidShow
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
class ShowViewModel
@Inject
constructor(
    private val repository: JellyfinRepository,
    private val appPreferences: AppPreferences,
    private val swrStore: SwrStore,
    private val mediaStateSync: MediaStateSync,
    private val refresher: ItemContentRefresher,
) : ViewModel() {
    private val _state = MutableStateFlow(ShowState())
    val state = _state.asStateFlow()

    private val loader = DetailLoadRunner()
    private var loadStartedFor: UUID? = null

    /** Loads once when opened; returning from a child page keeps the existing state. */
    fun ensureLoaded(showId: UUID) {
        if (loadStartedFor == showId) return
        loadStartedFor = showId
        load(showId)
    }

    lateinit var showId: UUID

    init {
        viewModelScope.launch {
            mediaStateSync.patches.collect { patch ->
                _state.update { s ->
                    val previousShow = s.show
                    val replacementShow = patch.replacement as? FindroidShow
                    val showPlayedChange =
                        when {
                            replacementShow != null &&
                                previousShow != null &&
                                replacementShow.id == previousShow.id &&
                                replacementShow.played != previousShow.played ->
                                replacementShow.played
                            patch.played != null && patch.itemId == previousShow?.id -> patch.played
                            else -> null
                        }
                    val seasons =
                        if (showPlayedChange != null) {
                            s.seasons.map { season ->
                                season.withPatch(
                                    ItemPatch(
                                        itemId = season.id,
                                        played = showPlayedChange,
                                        resetPlaybackPosition = showPlayedChange,
                                    )
                                ) as FindroidSeason
                            }
                        } else {
                            s.seasons.patched(patch)
                        }
                    s.copy(
                        show = s.show.patched(patch),
                        nextUp = s.nextUp.patched(patch),
                        seasons = seasons,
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
        loadStartedFor = showId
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
            val showRecommendations = appPreferences.getValue(appPreferences.showRecommendations)
            coroutineScope {
                val nextUpDeferred = async {
                    try {
                        Result.success(getNextUp(showId))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Result.failure(e)
                    }
                }
                val seasonsDeferred = async {
                    try {
                        Result.success(
                            repository.getSeasons(showId).map { season ->
                                season.copy(
                                    communityRating =
                                        season.communityRating ?: show.communityRating,
                                    officialRating = season.officialRating ?: show.officialRating,
                                )
                            }
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Result.failure(e)
                    }
                }
                val recommendationsDeferred = async {
                    if (!showRecommendations) {
                        Result.success(emptyList<FindroidItem>())
                    } else {
                        try {
                            Result.success(repository.getSimilarItems(showId))
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Result.failure(e)
                        }
                    }
                }
                val collectionsDeferred = async {
                    if (!showRecommendations) {
                        Result.success(emptyList<FindroidItem>())
                    } else {
                        try {
                            Result.success(repository.getItemCollections(showId))
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Result.failure(e)
                        }
                    }
                }
                val nextUp = nextUpDeferred.await()
                val seasons = seasonsDeferred.await()
                val recommendations = recommendationsDeferred.await()
                val collections = collectionsDeferred.await()
                val loadedSeasons = seasons.getOrNull()
                // Whole page updates together; stale content stays while refreshing.
                _state.update { s ->
                    s.copy(
                        show = show,
                        detailsLoaded = true,
                        seasons = loadedSeasons ?: s.seasons.ifEmpty { cachedSeasons },
                        seasonsLoaded =
                            s.seasonsLoaded || loadedSeasons != null || cachedSeasons.isNotEmpty(),
                        nextUp = nextUp.getOrNull() ?: if (nextUp.isFailure) s.nextUp else null,
                        actors = actors,
                        guestStars = guestStars,
                        directors = directors,
                        writers = writers,
                        studios = show.studios,
                        originalLanguage =
                            show.originalLanguage ?: nextUp.getOrNull()?.originalLanguage,
                        recommendations =
                            if (showRecommendations) {
                                recommendations.getOrNull() ?: s.recommendations
                            } else {
                                emptyList()
                            },
                        collections =
                            if (showRecommendations) {
                                collections.getOrNull() ?: s.collections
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
                loadedSeasons?.forEach { DetailPreviewCache.put(it) }
                DetailPreviewCache.putShow(show.copy(seasons = loadedSeasons ?: cachedSeasons))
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
                if (played != null) refresher.refreshAfterPlayed(showId)
                swrStore.invalidateMediaLists()
            }
        }
    }
}
