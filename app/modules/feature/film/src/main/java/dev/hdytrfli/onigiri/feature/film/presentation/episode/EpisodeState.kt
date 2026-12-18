package dev.hdytrfli.onigiri.feature.film.presentation.episode

import dev.hdytrfli.onigiri.feature.film.presentation.detail.DetailUiState
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidItemPerson
import dev.hdytrfli.onigiri.models.VideoMetadata

data class EpisodeState(
    val episode: FindroidEpisode? = null,
    override val detailsLoaded: Boolean = false,
    val videoMetadata: VideoMetadata? = null,
    val actors: List<FindroidItemPerson> = emptyList(),
    val guestStars: List<FindroidItemPerson> = emptyList(),
    val directors: List<FindroidItemPerson> = emptyList(),
    val writers: List<FindroidItemPerson> = emptyList(),
    val studios: List<String> = emptyList(),
    val originalLanguage: String? = null,
    val moreFromSeason: List<FindroidEpisode> = emptyList(),
    val seasonName: String? = null,
    val showRecommendations: Boolean = true,
    override val error: Exception? = null,
    override val isRefreshing: Boolean = false,
) : DetailUiState
