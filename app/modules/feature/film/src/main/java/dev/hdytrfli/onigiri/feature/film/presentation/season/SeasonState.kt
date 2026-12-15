package dev.hdytrfli.onigiri.feature.film.presentation.season

import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidSeason

data class SeasonState(
    val season: FindroidSeason? = null,
    val detailsLoaded: Boolean = false,
    val episodes: List<FindroidEpisode> = emptyList(),
    val seriesOfficialRating: String? = null,
    val seriesCommunityRating: Float? = null,
    val error: Exception? = null,
    val isRefreshing: Boolean = false,
)
