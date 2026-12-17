package dev.hdytrfli.onigiri.models

import java.time.LocalDateTime
import kotlinx.serialization.Serializable
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.MediaStreamType

/** Jellyfin reports unset dates as year 1; hide those instead of rendering them as metadata. */
internal fun LocalDateTime?.findroidValidDate(): LocalDateTime? = this?.takeIf { it.year > 1 }

/**
 * Splits a comma-separated metadata list (e.g. Jellyfin container families such as
 * "mov,mp4,m4a,3gp,3g2,mj2") into trimmed values, respecting quoted values and backslash escapes.
 */
internal fun parseCommaSeparatedValues(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return emptyList()
    val values = mutableListOf<String>()
    val current = StringBuilder()
    var inQuotes = false
    var escaped = false
    for (char in raw) {
        when {
            escaped -> {
                current.append(char)
                escaped = false
            }
            char == '\\' -> escaped = true
            char == '"' -> inQuotes = !inQuotes
            char == ',' && !inQuotes -> {
                current.toString().trim().takeIf { it.isNotEmpty() }?.let(values::add)
                current.clear()
            }
            else -> current.append(char)
        }
    }
    current.toString().trim().takeIf { it.isNotEmpty() }?.let(values::add)
    return values.distinct()
}

/** Picks the real container from a possibly comma-separated Jellyfin container list. */
internal fun resolveContainer(raw: String?, path: String?): String? {
    val values = parseCommaSeparatedValues(raw)
    val extension =
        path?.substringAfterLast('.', "")?.trim()?.lowercase()?.takeIf {
            it.isNotEmpty() && '/' !in it && '\\' !in it
        }
    val lowered = values.map { it.lowercase() }
    return when {
        extension != null &&
            (lowered.isEmpty() ||
                lowered.any {
                    it == extension || it.contains(extension) || extension.contains(it)
                }) -> extension
        values.isNotEmpty() -> values.first()
        else -> extension
    }
}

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
