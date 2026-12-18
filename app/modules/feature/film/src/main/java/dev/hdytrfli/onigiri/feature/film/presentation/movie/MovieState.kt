package dev.hdytrfli.onigiri.feature.film.presentation.movie

import dev.hdytrfli.onigiri.feature.film.presentation.detail.DetailUiState
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.models.FindroidItemPerson
import dev.hdytrfli.onigiri.models.FindroidMovie
import dev.hdytrfli.onigiri.models.VideoMetadata

data class MovieState(
    val movie: FindroidMovie? = null,
    /** The cached preview can paint the header; only this marks the lower content as ready. */
    override val detailsLoaded: Boolean = false,
    val videoMetadata: VideoMetadata? = null,
    val actors: List<FindroidItemPerson> = emptyList(),
    val guestStars: List<FindroidItemPerson> = emptyList(),
    val directors: List<FindroidItemPerson> = emptyList(),
    val writers: List<FindroidItemPerson> = emptyList(),
    val studios: List<String> = emptyList(),
    val originalLanguage: String? = null,
    val recommendations: List<FindroidItem> = emptyList(),
    val collections: List<FindroidItem> = emptyList(),
    val recommendationsLoaded: Boolean = false,
    val collectionsLoaded: Boolean = false,
    val showRecommendations: Boolean = true,
    override val error: Exception? = null,
    override val isRefreshing: Boolean = false,
) : DetailUiState
