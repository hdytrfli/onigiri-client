package dev.hdytrfli.onigiri.feature.film.presentation.show

import dev.hdytrfli.onigiri.feature.film.presentation.detail.DetailUiState
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.models.FindroidItemPerson
import dev.hdytrfli.onigiri.models.FindroidSeason
import dev.hdytrfli.onigiri.models.FindroidShow

data class ShowState(
    val show: FindroidShow? = null,
    /** The cached preview can paint the header; only this marks the lower content as ready. */
    override val detailsLoaded: Boolean = false,
    val seasonsLoaded: Boolean = false,
    val nextUp: FindroidEpisode? = null,
    val seasons: List<FindroidSeason> = emptyList(),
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
