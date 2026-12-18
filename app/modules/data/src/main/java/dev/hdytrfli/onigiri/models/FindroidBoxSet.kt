package dev.hdytrfli.onigiri.models

import dev.hdytrfli.onigiri.repository.JellyfinRepository
import java.util.UUID
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.jellyfin.sdk.model.api.BaseItemDto

@Serializable
@SerialName("boxset")
data class FindroidBoxSet(
    @Serializable(with = UuidSerializer::class) override val id: UUID,
    override val name: String,
    override val originalTitle: String? = null,
    override val overview: String = "",
    override val played: Boolean = false,
    override val favorite: Boolean = false,
    override val canPlay: Boolean = false,
    override val canDownload: Boolean = false,
    override val sources: List<FindroidSource> = emptyList(),
    override val runtimeTicks: Long = 0L,
    override val playbackPositionTicks: Long = 0L,
    override val unplayedItemCount: Int? = null,
    val itemCount: Int = 0,
    val genres: List<String> = emptyList(),
    val officialRating: String? = null,
    val communityRating: Float? = null,
    override val images: FindroidImages,
    override val chapters: List<FindroidChapter> = emptyList(),
    val productionYear: Int? = null,
    @kotlinx.serialization.Serializable(with = LocalDateTimeSerializer::class)
    val premiereDate: java.time.LocalDateTime? = null,
    val studios: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val providerIds: Map<String, String> = emptyMap(),
    val productionLocations: List<String> = emptyList(),
    @kotlinx.serialization.Serializable(with = LocalDateTimeSerializer::class)
    val dateCreated: java.time.LocalDateTime? = null,
    val taglines: List<String> = emptyList(),
) : FindroidItem

fun BaseItemDto.toFindroidBoxSet(jellyfinRepository: JellyfinRepository): FindroidBoxSet {
    return FindroidBoxSet(
        id = id,
        name = name.orEmpty(),
        overview = overview.orEmpty(),
        played = userData?.played == true,
        favorite = userData?.isFavorite == true,
        canPlay = true,
        runtimeTicks = runTimeTicks ?: 0,
        playbackPositionTicks = userData?.playbackPositionTicks ?: 0,
        itemCount = recursiveItemCount ?: childCount ?: 0,
        genres = genres.orEmpty(),
        officialRating = officialRating,
        communityRating = communityRating,
        images = toFindroidImages(jellyfinRepository),
        productionYear = productionYear,
        premiereDate = premiereDate,
        studios = findroidStudios(),
        tags = findroidTags(),
        providerIds = findroidProviderIds(),
        productionLocations = findroidProductionLocations(),
        dateCreated = dateCreated.findroidValidDate(),
        taglines = taglines.orEmpty().filter { it.isNotBlank() },
    )
}
