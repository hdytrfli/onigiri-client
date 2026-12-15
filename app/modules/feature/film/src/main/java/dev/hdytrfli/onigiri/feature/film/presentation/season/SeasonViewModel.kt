package dev.hdytrfli.onigiri.feature.film.presentation.season

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hdytrfli.onigiri.models.FindroidSeason
import dev.hdytrfli.onigiri.models.ItemPreviewCache
import dev.hdytrfli.onigiri.repository.JellyfinRepository
import dev.hdytrfli.onigiri.swr.SwrStore
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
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

    lateinit var seasonId: UUID

    /** Seed state during composition so cached pages never show the skeleton. */
    fun seed(seasonId: UUID) {
        ItemPreviewCache.getAs<FindroidSeason>(seasonId)?.let { cached ->
            _state.value = _state.value.copy(season = cached, episodes = cached.episodes)
        }
    }

    fun loadSeason(seasonId: UUID, fromPull: Boolean = false) {
        seed(seasonId)
        this.seasonId = seasonId
        viewModelScope.launch {
            _state.emit(
                _state.value.copy(
                    error = null,
                    isRefreshing = fromPull && _state.value.season != null,
                )
            )
            try {
                val season = repository.getSeason(seasonId)
                // Jellyfin seasons carry no ratings of their own; use the series values.
                val series = runCatching { repository.getShow(season.seriesId) }.getOrNull()
                val episodes =
                    repository.getEpisodes(
                        seriesId = season.seriesId,
                        seasonId = seasonId,
                        fields = listOf(ItemFields.OVERVIEW),
                    )
                _state.emit(
                    _state.value.copy(
                        season = season,
                        detailsLoaded = true,
                        episodes = episodes,
                        seriesOfficialRating = series?.officialRating,
                        seriesCommunityRating = series?.communityRating,
                        isRefreshing = false,
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.emit(_state.value.copy(error = e, isRefreshing = false))
            }
        }
    }

    fun onAction(action: SeasonAction) {
        when (action) {
            is SeasonAction.MarkAsPlayed -> {
                _state.value =
                    _state.value.copy(
                        season = _state.value.season?.copy(played = true, playbackPositionTicks = 0)
                    )
                mutate { repository.markAsPlayed(seasonId) }
            }
            is SeasonAction.UnmarkAsPlayed -> {
                _state.value = _state.value.copy(season = _state.value.season?.copy(played = false))
                mutate { repository.markAsUnplayed(seasonId) }
            }
            is SeasonAction.MarkAsFavorite -> {
                _state.value =
                    _state.value.copy(season = _state.value.season?.copy(favorite = true))
                mutate { repository.markAsFavorite(seasonId) }
            }
            is SeasonAction.UnmarkAsFavorite -> {
                _state.value =
                    _state.value.copy(season = _state.value.season?.copy(favorite = false))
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
