package dev.hdytrfli.onigiri.feature.film.presentation.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import dev.hdytrfli.onigiri.models.FindroidBook
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.models.FindroidMovie
import dev.hdytrfli.onigiri.models.FindroidShow

enum class Direction {
    HORIZONTAL,
    VERTICAL,
}

@Composable
fun ItemPoster(
    item: FindroidItem,
    direction: Direction,
    modifier: Modifier = Modifier,
    /** When true the card keeps a 16:9 thumbnail shape even in a vertical grid. */
    thumbnail: Boolean = false,
) {
    val context = LocalContext.current
    var imageUri = item.images.primary
    var blurHash = item.images.primaryBlurHash
    // Only Primary images are worth a heap slot; backdrops are served from the disk cache.
    var useBackdrop = false
    // A thumbnail grid keeps the 16:9 shape; a poster grid keeps the 2:3 shape.
    var landscape = direction == Direction.HORIZONTAL

    when (direction) {
        Direction.HORIZONTAL -> {
            if (item is FindroidMovie) {
                imageUri = item.images.backdrop
                blurHash = item.images.backdropBlurHash
                useBackdrop = true
            }
        }
        Direction.VERTICAL -> {
            if (thumbnail) {
                landscape = true
                when (item) {
                    // An episode's own primary is its still; the series poster is only a fallback
                    // for servers that have no episode image yet.
                    is FindroidEpisode -> {
                        imageUri = item.images.primary ?: item.images.showPrimary
                        blurHash = item.images.primaryBlurHash
                    }
                    // Movies and shows use their backdrop in a 16:9 tile.
                    is FindroidMovie,
                    is FindroidShow -> {
                        imageUri = item.images.backdrop ?: item.images.primary
                        blurHash = item.images.backdropBlurHash
                        useBackdrop = item.images.backdrop != null
                    }
                    else -> Unit
                }
            } else {
                when (item) {
                    is FindroidEpisode -> {
                        imageUri = item.images.showPrimary
                        // Jellyfin does not attach a blur hash for the series primary image.
                        blurHash = null
                    }
                    else -> Unit
                }
            }
        }
    }

    // Ugly workaround to append the files directory when loading local images
    if (imageUri?.scheme == null) {
        imageUri =
            Uri.Builder()
                .appendEncodedPath("${context.filesDir}")
                .appendEncodedPath(imageUri?.path)
                .build()
    }

    val isAudiobook = item is FindroidBook && item.isAudiobook
    val aspectRatio =
        when {
            isAudiobook -> 1f
            landscape -> 1.77f
            else -> 0.66f
        }
    val placeholder =
        rememberBlurHashPainter(
            hash = blurHash,
            width = if (landscape) BLUR_HASH_LANDSCAPE_WIDTH else BLUR_HASH_POSTER_WIDTH,
            height = if (landscape) BLUR_HASH_LANDSCAPE_HEIGHT else BLUR_HASH_POSTER_HEIGHT,
        )
    val model =
        remember(context, imageUri, useBackdrop) {
            ImageRequest.Builder(context)
                .data(imageUri)
                // Only Primary images take a heap slot; the fade duration comes from the loader.
                .memoryCachePolicy(if (useBackdrop) CachePolicy.DISABLED else CachePolicy.ENABLED)
                .build()
        }

    AsyncImage(
        model = model,
        placeholder = placeholder,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier =
            modifier
                .aspectRatio(aspectRatio)
                .background(MaterialTheme.colorScheme.surfaceContainer),
    )
}
