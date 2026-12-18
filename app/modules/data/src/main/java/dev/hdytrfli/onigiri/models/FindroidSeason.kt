package dev.hdytrfli.onigiri.models

import dev.hdytrfli.onigiri.database.ServerDatabaseDao
import dev.hdytrfli.onigiri.repository.JellyfinRepository
import java.util.UUID
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.PlayAccess

@Serializable
@SerialName("season")
data class FindroidSeason(
    @Serializable(with = UuidSerializer::class) override val id: UUID,
    override val name: String,
    @Serializable(with = UuidSerializer::class) val seriesId: UUID,
    val seriesName: String,
    val productionYear: Int? = null,
    @Serializable(with = LocalDateTimeSerializer::class)
    val premiereDate: java.time.LocalDateTime? = null,
    @Serializable(with = LocalDateTimeSerializer::class)
    val endDate: java.time.LocalDateTime? = null,
    override val originalTitle: String?,
    override val overview: String,
    override val sources: List<FindroidSource>,
    val indexNumber: Int,
    val episodes: List<FindroidEpisode>,
    override val played: Boolean,
    override val favorite: Boolean,
    override val canPlay: Boolean,
    override val canDownload: Boolean,
    override val runtimeTicks: Long = 0L,
    override val playbackPositionTicks: Long = 0L,
    override val unplayedItemCount: Int?,
    override val images: FindroidImages,
    override val chapters: List<FindroidChapter> = emptyList(),
    val communityRating: Float? = null,
    val officialRating: String? = null,
    val genres: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val studios: List<String> = emptyList(),
    val providerIds: Map<String, String> = emptyMap(),
    val externalUrls: List<FindroidExternalUrl> = emptyList(),
    val productionLocations: List<String> = emptyList(),
    val episodeCount: Int? = null,
    val originalLanguage: String? = null,
    val status: String? = null,
    @Serializable(with = LocalDateTimeSerializer::class)
    val dateCreated: java.time.LocalDateTime? = null,
    val taglines: List<String> = emptyList(),
) : FindroidItem

fun BaseItemDto.toFindroidSeason(jellyfinRepository: JellyfinRepository): FindroidSeason {
    return FindroidSeason(
        id = id,
        name = name.orEmpty(),
        originalTitle = originalTitle,
        overview = overview.orEmpty(),
        played = userData?.played == true,
        favorite = userData?.isFavorite == true,
        canPlay = playAccess != PlayAccess.NONE,
        canDownload = canDownload == true,
        unplayedItemCount = userData?.unplayedItemCount,
        indexNumber = indexNumber ?: 0,
        sources = emptyList(),
        episodes = emptyList(),
        seriesId = seriesId!!,
        seriesName = seriesName.orEmpty(),
        productionYear = productionYear,
        premiereDate = premiereDate,
        endDate = endDate,
        images = toFindroidImages(jellyfinRepository),
        communityRating = communityRating,
        officialRating = officialRating,
        genres = genres.orEmpty(),
        tags = findroidTags(),
        studios =
            findroidStudios().ifEmpty { listOfNotNull(seriesStudio?.takeIf { it.isNotBlank() }) },
        providerIds = findroidProviderIds(),
        externalUrls = findroidExternalUrls(),
        productionLocations = findroidProductionLocations(),
        episodeCount = recursiveItemCount ?: childCount,
        status = status,
        dateCreated = dateCreated.findroidValidDate(),
        taglines = taglines.orEmpty().filter { it.isNotBlank() },
    )
}

suspend fun FindroidSeasonDto.toFindroidSeason(
    database: ServerDatabaseDao,
    userId: UUID,
): FindroidSeason {
    val userData = database.getUserDataOrCreateNew(id, userId)
    return FindroidSeason(
        id = id,
        name = name,
        originalTitle = null,
        overview = overview,
        played = userData.played,
        favorite = userData.favorite,
        canPlay = true,
        canDownload = false,
        unplayedItemCount = null,
        indexNumber = indexNumber,
        sources = emptyList(),
        episodes = emptyList(),
        seriesId = seriesId,
        seriesName = seriesName,
        images = toLocalFindroidImages(itemId = id),
    )
}
