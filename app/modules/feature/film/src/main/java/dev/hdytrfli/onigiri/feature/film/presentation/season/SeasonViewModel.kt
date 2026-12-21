package dev.hdytrfli.onigiri.feature.film.presentation.season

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
import dev.hdytrfli.onigiri.models.FindroidSeason
import dev.hdytrfli.onigiri.repository.JellyfinRepository
import dev.hdytrfli.onigiri.swr.SwrStore
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jellyfin.sdk.model.api.ItemFields

@HiltViewModel
class SeasonViewModel
@Inject
constructor(
    private val repository: JellyfinRepository,
    private val swrStore: SwrStore,
    private val mediaStateSync: MediaStateSync,
    private val refresher: ItemContentRefresher,
) : ViewModel() {
    private val _state = MutableStateFlow(SeasonState())
    val state = _state.asStateFlow()

    private val loader = DetailLoadRunner()
    private var loadStartedFor: UUID? = null

    /** Loads once when opened; returning from a child page keeps the existing state. */
    fun ensureLoaded(seasonId: UUID) {
        if (loadStartedFor == seasonId) return
        loadStartedFor = seasonId
        load(seasonId)
    }

    lateinit var seasonId: UUID

    init {
        viewModelScope.launch {
            mediaStateSync.patches.collect { patch ->
                _state.update { s ->
                    val previousSeason = s.season
                    val replacementSeason = patch.replacement as? FindroidSeason
                    val toggledPlayed =
                        when {
                            patch.played != null && patch.itemId == previousSeason?.id ->
                                patch.played
                            replacementSeason != null &&
                                previousSeason != null &&
                                replacementSeason.id == previousSeason.id &&
                                replacementSeason.played != previousSeason.played ->
                                replacementSeason.played
                            else -> null
                        }
                    val episodes =
                        if (toggledPlayed != null) {
                            s.episodes.map { episode ->
                                episode.withPatch(
                                    ItemPatch(
                                        itemId = episode.id,
                                        played = toggledPlayed,
                                        resetPlaybackPosition = toggledPlayed,
                                    )
                                ) as FindroidEpisode
                            }
                        } else {
                            s.episodes.patched(patch)
                        }
                    s.copy(season = s.season.patched(patch), episodes = episodes)
                }
            }
        }
    }

    /** Seed state during composition so cached pages never show the skeleton. */
    fun seed(seasonId: UUID) {
        this.seasonId = seasonId
        val existing = _state.value.season
        if (existing != null) {
            if (existing.id == seasonId) return
            _state.update { SeasonState() }
        }
        DetailPreviewCache.getAs<FindroidSeason>(seasonId)?.let { cached ->
            _state.update { it.copy(season = cached, episodes = cached.episodes) }
        }
    }

    fun load(seasonId: UUID, fromPull: Boolean = false) {
        seed(seasonId)
        loader.launch(
            scope = viewModelScope,
            state = _state,
            fromPull = fromPull,
            hasContent = { it.season != null },
            start = { s, refreshing -> s.copy(error = null, isRefreshing = refreshing) },
            fail = { s, e -> s.copy(error = e, isRefreshing = false) },
        ) {
            val season = repository.getSeason(seasonId)
            // Jellyfin seasons carry no ratings of their own; use the series values.
            var episodesError: Exception? = null
            val (series, episodes) =
                coroutineScope {
                    val seriesDeferred = async {
                        try {
                            repository.getShow(season.seriesId)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            null
                        }
                    }
                    val episodesDeferred = async {
                        try {
                            repository.getEpisodes(
                                seriesId = season.seriesId,
                                seasonId = seasonId,
                                fields = listOf(ItemFields.OVERVIEW),
                            )
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            episodesError = e
                            null
                        }
                    }
                    seriesDeferred.await() to episodesDeferred.await()
                }
            _state.update { s ->
                s.copy(
                    season = season,
                    detailsLoaded = episodes != null || s.detailsLoaded,
                    episodes = episodes ?: s.episodes,
                    seriesOfficialRating = series?.officialRating ?: s.seriesOfficialRating,
                    seriesCommunityRating = series?.communityRating ?: s.seriesCommunityRating,
                    isRefreshing = false,
                    error = episodesError,
                )
            }
            DetailPreviewCache.put(season)
            series?.let { DetailPreviewCache.put(it) }
            episodes?.forEach { DetailPreviewCache.put(it) }
        }
    }

    fun onAction(action: SeasonAction) {
        when (action) {
            is SeasonAction.MarkAsPlayed -> updateSeason(played = true, resetPosition = true)
            is SeasonAction.UnmarkAsPlayed -> updateSeason(played = false)
            is SeasonAction.MarkAsFavorite -> updateSeason(favorite = true)
            is SeasonAction.UnmarkAsFavorite -> updateSeason(favorite = false)
            else -> Unit
        }
    }

    private fun updateSeason(
        played: Boolean? = null,
        favorite: Boolean? = null,
        resetPosition: Boolean = false,
    ) {
        val basePatch =
            ItemPatch(
                itemId = seasonId,
                played = played,
                favorite = favorite,
                resetPlaybackPosition = resetPosition,
            )
        val updated = _state.value.season?.withPatch(basePatch) as? FindroidSeason
        val patch = basePatch.copy(item = updated)
        _state.update { s -> s.copy(season = updated) }
        updated?.let { DetailPreviewCache.put(it) }
        propagateItemUpdate(swrStore, mediaStateSync, patch)
        viewModelScope.launch {
            val result = runCatching {
                when {
                    played == true -> repository.markAsPlayed(seasonId)
                    played == false -> repository.markAsUnplayed(seasonId)
                    favorite == true -> repository.markAsFavorite(seasonId)
                    favorite == false -> repository.unmarkAsFavorite(seasonId)
                }
            }
            if (result.isSuccess) {
                if (played != null) refresher.refreshAfterPlayed(seasonId)
                swrStore.invalidateMediaLists()
            }
        }
    }
}
