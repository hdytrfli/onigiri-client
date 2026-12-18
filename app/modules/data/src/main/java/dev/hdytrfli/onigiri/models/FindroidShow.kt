package dev.hdytrfli.onigiri.models

import dev.hdytrfli.onigiri.database.ServerDatabaseDao
import dev.hdytrfli.onigiri.repository.JellyfinRepository
import java.util.UUID
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.jellyfin.sdk.model.DateTime
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.PlayAccess

@Serializable
@SerialName("show")
data class FindroidShow(
    @Serializable(with = UuidSerializer::class) override val id: UUID,
    override val name: String,
    override val originalTitle: String?,
    override val overview: String,
    override val sources: List<FindroidSource>,
    val seasons: List<FindroidSeason>,
    val seasonCount: Int = 0,
    override val played: Boolean,
    override val favorite: Boolean,
    override val canPlay: Boolean,
    override val canDownload: Boolean,
    override val playbackPositionTicks: Long = 0L,
    override val unplayedItemCount: Int?,
    val genres: List<String>,
    val people: List<FindroidItemPerson>,
    override val runtimeTicks: Long,
    val communityRating: Float?,
    val officialRating: String?,
    val status: String,
    val productionYear: Int?,
    @Serializable(with = LocalDateTimeSerializer::class) val premiereDate: DateTime? = null,
    @Serializable(with = LocalDateTimeSerializer::class) val endDate: DateTime?,
    val trailer: String?,
    val originalLanguage: String? = null,
    val episodeCount: Int? = null,
    val studios: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val providerIds: Map<String, String> = emptyMap(),
    val externalUrls: List<FindroidExternalUrl> = emptyList(),
    val productionLocations: List<String> = emptyList(),
    override val images: FindroidImages,
    override val chapters: List<FindroidChapter> = emptyList(),
    @Serializable(with = LocalDateTimeSerializer::class)
    val dateCreated: java.time.LocalDateTime? = null,
    val airTime: String? = null,
    val airDays: List<String> = emptyList(),
    val taglines: List<String> = emptyList(),
) : FindroidItem

fun BaseItemDto.toFindroidShow(jellyfinRepository: JellyfinRepository): FindroidShow {
    return FindroidShow(
        id = id,
        name = name.orEmpty(),
        originalTitle = originalTitle,
        overview = overview.orEmpty(),
        played = userData?.played == true,
        favorite = userData?.isFavorite == true,
        canPlay = playAccess != PlayAccess.NONE,
        canDownload = canDownload == true,
        unplayedItemCount = userData?.unplayedItemCount,
        sources = emptyList(),
        seasons = emptyList(),
        seasonCount = childCount ?: 0,
        genres = genres ?: emptyList(),
        people = people?.map { it.toFindroidPerson(jellyfinRepository) } ?: emptyList(),
        runtimeTicks = runTimeTicks ?: 0,
        communityRating = communityRating,
        officialRating = officialRating,
        status = status ?: "Ended",
        productionYear = productionYear,
        premiereDate = premiereDate,
        endDate = endDate,
        trailer = remoteTrailers?.getOrNull(0)?.url,
        originalLanguage = null,
        episodeCount = recursiveItemCount,
        studios = findroidStudios(),
        tags = findroidTags(),
        providerIds = findroidProviderIds(),
        externalUrls = findroidExternalUrls(),
        productionLocations = findroidProductionLocations(),
        images = toFindroidImages(jellyfinRepository),
        dateCreated = dateCreated.findroidValidDate(),
        airTime = airTime?.takeIf { it.isNotBlank() },
        airDays = airDays.orEmpty().map { it.serialName },
        taglines = taglines.orEmpty().filter { it.isNotBlank() },
    )
}

suspend fun FindroidShowDto.toFindroidShow(
    database: ServerDatabaseDao,
    userId: UUID,
): FindroidShow {
    val userData = database.getUserDataOrCreateNew(id, userId)
    return FindroidShow(
        id = id,
        name = name,
        originalTitle = originalTitle,
        overview = overview,
        played = userData.played,
        favorite = userData.favorite,
        canPlay = true,
        canDownload = false,
        unplayedItemCount = null,
        sources = emptyList(),
        seasons = emptyList(),
        genres = emptyList(),
        people = emptyList(),
        runtimeTicks = runtimeTicks,
        communityRating = communityRating,
        officialRating = officialRating,
        status = status,
        productionYear = productionYear,
        endDate = endDate,
        trailer = null,
        episodeCount = null,
        images = toLocalFindroidImages(itemId = id),
    )
}
