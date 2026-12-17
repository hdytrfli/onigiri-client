package dev.hdytrfli.onigiri.models

import java.util.UUID
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.jellyfin.sdk.model.api.BaseItemDto

@Serializable
@SerialName("musicArtist")
data class FindroidMusicArtist(
    @Serializable(with = UuidSerializer::class) val id: UUID,
    val name: String,
    val overview: String,
    val albumCount: Int?,
    val songCount: Int? = null,
    val genres: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val providerIds: Map<String, String> = emptyMap(),
    val externalUrls: List<FindroidExternalUrl> = emptyList(),
    val favorite: Boolean,
    val images: FindroidImages,
    @Serializable(with = LocalDateTimeSerializer::class)
    val dateCreated: java.time.LocalDateTime? = null,
)

fun BaseItemDto.toFindroidMusicArtist(
    repository: dev.hdytrfli.onigiri.repository.JellyfinRepository
): FindroidMusicArtist =
    FindroidMusicArtist(
        id = id,
        name = name.orEmpty(),
        overview = overview.orEmpty(),
        albumCount = albumCount ?: childCount,
        songCount = songCount ?: recursiveItemCount,
        genres = genres.orEmpty(),
        tags = findroidTags(),
        providerIds = findroidProviderIds(),
        externalUrls = findroidExternalUrls(),
        favorite = userData?.isFavorite == true,
        images = toFindroidImages(repository),
        dateCreated = dateCreated.findroidValidDate(),
    )
