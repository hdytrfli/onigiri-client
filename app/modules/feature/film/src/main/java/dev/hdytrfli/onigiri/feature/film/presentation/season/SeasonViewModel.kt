package dev.hdytrfli.onigiri.feature.film.presentation.season

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hdytrfli.onigiri.feature.film.presentation.detail.DetailLoadRunner
import dev.hdytrfli.onigiri.models.DetailPreviewCache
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
) : ViewModel() {
    private val _state = MutableStateFlow(SeasonState())
    val state = _state.asStateFlow()

    private val loader = DetailLoadRunner()

    lateinit var seasonId: UUID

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
            is SeasonAction.MarkAsPlayed -> {
                _state.update { s ->
                    s.copy(season = s.season?.copy(played = true, playbackPositionTicks = 0))
                }
                _state.value.season?.let { DetailPreviewCache.put(it) }
                mutate { repository.markAsPlayed(seasonId) }
            }
            is SeasonAction.UnmarkAsPlayed -> {
                _state.update { s -> s.copy(season = s.season?.copy(played = false)) }
                _state.value.season?.let { DetailPreviewCache.put(it) }
                mutate { repository.markAsUnplayed(seasonId) }
            }
            is SeasonAction.MarkAsFavorite -> {
                _state.update { s -> s.copy(season = s.season?.copy(favorite = true)) }
                _state.value.season?.let { DetailPreviewCache.put(it) }
                mutate { repository.markAsFavorite(seasonId) }
            }
            is SeasonAction.UnmarkAsFavorite -> {
                _state.update { s -> s.copy(season = s.season?.copy(favorite = false)) }
                _state.value.season?.let { DetailPreviewCache.put(it) }
                mutate { repository.unmarkAsFavorite(seasonId) }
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
