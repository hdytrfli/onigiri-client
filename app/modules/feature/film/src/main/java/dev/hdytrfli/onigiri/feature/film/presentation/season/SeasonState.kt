package dev.hdytrfli.onigiri.feature.film.presentation.season

import dev.hdytrfli.onigiri.feature.film.presentation.detail.DetailUiState
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidSeason

data class SeasonState(
    val season: FindroidSeason? = null,
    override val detailsLoaded: Boolean = false,
    val episodes: List<FindroidEpisode> = emptyList(),
    val seriesOfficialRating: String? = null,
    val seriesCommunityRating: Float? = null,
    override val error: Exception? = null,
    override val isRefreshing: Boolean = false,
) : DetailUiState
