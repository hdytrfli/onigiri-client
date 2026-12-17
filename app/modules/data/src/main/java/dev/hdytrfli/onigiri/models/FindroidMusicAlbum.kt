package dev.hdytrfli.onigiri.models

import java.util.UUID
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.jellyfin.sdk.model.api.BaseItemDto

@Serializable
@SerialName("musicAlbum")
data class FindroidMusicAlbum(
    @Serializable(with = UuidSerializer::class) val id: UUID,
    val name: String,
    val overview: String,
    @Serializable(with = UuidSerializer::class) val artistId: UUID?,
    val artistName: String?,
    val productionYear: Int?,
    @Serializable(with = LocalDateTimeSerializer::class)
    val premiereDate: java.time.LocalDateTime? = null,
    val genres: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val studios: List<String> = emptyList(),
    val providerIds: Map<String, String> = emptyMap(),
    val externalUrls: List<FindroidExternalUrl> = emptyList(),
    val songCount: Int?,
    val runtimeTicks: Long,
    val favorite: Boolean,
    val images: FindroidImages,
    @Serializable(with = LocalDateTimeSerializer::class)
    val dateCreated: java.time.LocalDateTime? = null,
)

fun BaseItemDto.toFindroidMusicAlbum(
    repository: dev.hdytrfli.onigiri.repository.JellyfinRepository
): FindroidMusicAlbum =
    FindroidMusicAlbum(
        id = id,
        name = name.orEmpty(),
        overview = overview.orEmpty(),
        artistId = albumArtists?.firstOrNull()?.id ?: artistItems?.firstOrNull()?.id,
        artistName =
            albumArtist
                ?: albumArtists?.firstOrNull()?.name
                ?: artistItems?.firstOrNull()?.name
                ?: artists?.joinToString(", "),
        productionYear = productionYear,
        premiereDate = premiereDate,
        genres = genres.orEmpty(),
        tags = findroidTags(),
        studios = findroidStudios(),
        providerIds = findroidProviderIds(),
        externalUrls = findroidExternalUrls(),
        songCount = songCount ?: childCount,
        runtimeTicks = runTimeTicks ?: 0,
        favorite = userData?.isFavorite == true,
        images = toFindroidImages(repository),
        dateCreated = dateCreated.findroidValidDate(),
    )
