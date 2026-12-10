package dev.hdytrfli.onigiri.feature.film.presentation.editimages

import org.jellyfin.sdk.model.api.RemoteImageInfo

/**
 * State for the remote-image search screen: the images the server's providers offer for one image
 * type, and whether the search is still running or failed.
 */
data class EditImageSearchState(
    val isSearching: Boolean = true,
    val results: List<RemoteImageInfo> = emptyList(),
    /** Include images from every language, like Jellyfin web's "All languages" checkbox. */
    val allLanguages: Boolean = false,
    val error: Exception? = null,
)
