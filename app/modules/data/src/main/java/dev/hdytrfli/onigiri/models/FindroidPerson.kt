package dev.hdytrfli.onigiri.models

import dev.hdytrfli.onigiri.repository.JellyfinRepository
import java.time.LocalDateTime
import java.util.UUID
import kotlinx.serialization.Serializable
import org.jellyfin.sdk.model.api.BaseItemDto

@Serializable
data class FindroidPerson(
    @Serializable(with = UuidSerializer::class) val id: UUID,
    val name: String,
    val overview: String,
    val images: FindroidImages,
    /** Birth date, as Jellyfin stores it in the person's premiere date. */
    @Serializable(with = LocalDateTimeSerializer::class) val birthDate: LocalDateTime? = null,
    /** Death date, as Jellyfin stores it in the person's end date. */
    @Serializable(with = LocalDateTimeSerializer::class) val deathDate: LocalDateTime? = null,
    val birthPlace: String? = null,
)

fun BaseItemDto.toFindroidPerson(repository: JellyfinRepository): FindroidPerson {
    return FindroidPerson(
        id = id,
        name = name.orEmpty(),
        overview = overview.orEmpty(),
        images = toFindroidImages(repository),
        birthDate = premiereDate,
        deathDate = endDate,
        birthPlace = productionLocations?.firstOrNull()?.takeIf { it.isNotBlank() },
    )
}
