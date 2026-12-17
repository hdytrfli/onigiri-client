package dev.hdytrfli.onigiri.models

import kotlinx.serialization.Serializable
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.MediaStreamType

@Serializable
data class FindroidExternalUrl(
    val name: String,
    val url: String,
)

internal fun BaseItemDto.findroidTags(): List<String> = tags.orEmpty().filter { it.isNotBlank() }

internal fun BaseItemDto.findroidProviderIds(): Map<String, String> =
    providerIds
        .orEmpty()
        .mapNotNull { (key, value) -> value?.takeIf { it.isNotBlank() }?.let { key to it } }
        .toMap()

internal fun BaseItemDto.findroidExternalUrls(): List<FindroidExternalUrl> =
    externalUrls.orEmpty().mapNotNull { link ->
        val name = link.name.orEmpty().trim()
        val url = link.url.orEmpty().trim()
        if (name.isBlank() && url.isBlank()) {
            null
        } else {
            FindroidExternalUrl(name = name.ifBlank { url }, url = url)
        }
    }

internal fun BaseItemDto.findroidStudios(): List<String> =
    studios.orEmpty().mapNotNull { studio -> studio.name?.takeIf { it.isNotBlank() } }

internal fun BaseItemDto.findroidProductionLocations(): List<String> =
    productionLocations.orEmpty().filter { it.isNotBlank() }

internal fun List<FindroidSource>.findroidOriginalLanguage(): String? =
    firstNotNullOfOrNull { source ->
        source.mediaStreams
            .firstOrNull { it.type == MediaStreamType.AUDIO }
            ?.language
            ?.takeIf { it.isNotBlank() && !it.equals("und", ignoreCase = true) }
    }
