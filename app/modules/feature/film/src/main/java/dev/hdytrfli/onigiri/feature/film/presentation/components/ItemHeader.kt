package dev.hdytrfli.onigiri.feature.film.presentation.components

import android.content.res.Configuration
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import dev.hdytrfli.onigiri.models.FindroidBook
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.models.FindroidSeason
import dev.hdytrfli.onigiri.ui.theme.ScrimLight
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.LocalBackdropContentHeight
import dev.hdytrfli.onigiri.ui.utils.LocalBackdropRatios
import dev.hdytrfli.onigiri.ui.utils.parallaxLayoutModifier
import dev.hdytrfli.onigiri.ui.utils.rememberSafePadding

@Composable
fun ItemHeader(
    item: FindroidItem,
    scrollState: ScrollState,
    showLogo: Boolean = false,
    content: @Composable (BoxScope.() -> Unit) = {},
) {
    val context = LocalContext.current
    var backdropUri =
        when (item) {
            is FindroidEpisode -> item.images.primary
            is FindroidBook -> item.images.primary
            else -> item.images.backdrop
        }
    val backdropBlurHash =
        when (item) {
            is FindroidEpisode -> item.images.primaryBlurHash
            is FindroidBook -> item.images.primaryBlurHash
            else -> item.images.backdropBlurHash
        }

    // Ugly workaround to append the files directory when loading local images
    if (backdropUri?.scheme == null) {
        backdropUri =
            Uri.Builder()
                .appendEncodedPath("${context.filesDir}")
                .appendEncodedPath(backdropUri?.path)
                .build()
    }

    val placeholder =
        rememberBlurHashPainter(
            hash = backdropBlurHash,
            width = BLUR_HASH_LANDSCAPE_WIDTH,
            height = BLUR_HASH_LANDSCAPE_HEIGHT,
        )
    val model =
        remember(context, backdropUri) {
            ImageRequest.Builder(context)
                .data(backdropUri)
                // Backdrops are multi-megabyte bitmaps: let the disk cache serve them instead of
                // keeping them in the shared memory pool.
                .memoryCachePolicy(CachePolicy.DISABLED)
                .build()
        }

    ItemHeaderBase(
        item = item,
        showLogo = showLogo,
        backdropImage = {
            val bookLandscape =
                item is FindroidBook &&
                    LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
            if (bookLandscape) {
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(0.4f).fillMaxHeight().background(Color.Black))
                    Box(modifier = Modifier.weight(0.6f).fillMaxHeight()) {
                        AsyncImage(
                            model = model,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            placeholder =
                                placeholder
                                    ?: ColorPainter(MaterialTheme.colorScheme.surfaceContainer),
                            contentScale = ContentScale.Crop,
                        )
                        // Fade the cover into the black field instead of cutting at a hard edge.
                        Box(
                            modifier =
                                Modifier.fillMaxHeight()
                                    .fillMaxWidth(0.5f)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color.Black, Color.Transparent)
                                        )
                                    )
                        )
                    }
                }
            } else {
                AsyncImage(
                    model = model,
                    contentDescription = null,
                    modifier =
                        Modifier.fillMaxSize()
                            .parallaxLayoutModifier(scrollState = scrollState, rate = 2),
                    placeholder =
                        placeholder ?: ColorPainter(MaterialTheme.colorScheme.surfaceContainer),
                    contentScale = ContentScale.Crop,
                )
            }
        },
        content = content,
    )
}

@Composable
fun ItemHeader(
    item: FindroidItem,
    lazyListState: LazyListState,
    showLogo: Boolean = false,
    content: @Composable (BoxScope.() -> Unit) = {},
) {
    val context = LocalContext.current
    var backdropUri =
        when (item) {
            is FindroidEpisode -> item.images.primary
            is FindroidSeason -> item.images.showBackdrop
            else -> item.images.backdrop
        }
    val backdropBlurHash =
        when (item) {
            is FindroidEpisode -> item.images.primaryBlurHash
            // Local seasons show the series backdrop, which has no stored blur hash.
            is FindroidSeason -> null
            else -> item.images.backdropBlurHash
        }

    // Ugly workaround to append the files directory when loading local images
    if (backdropUri?.scheme == null) {
        backdropUri =
            Uri.Builder()
                .appendEncodedPath("${context.filesDir}")
                .appendEncodedPath(backdropUri?.path)
                .build()
    }

    val placeholder =
        rememberBlurHashPainter(
            hash = backdropBlurHash,
            width = BLUR_HASH_LANDSCAPE_WIDTH,
            height = BLUR_HASH_LANDSCAPE_HEIGHT,
        )
    val model =
        remember(context, backdropUri) {
            ImageRequest.Builder(context)
                .data(backdropUri)
                // Backdrops are multi-megabyte bitmaps: let the disk cache serve them instead of
                // keeping them in the shared memory pool.
                .memoryCachePolicy(CachePolicy.DISABLED)
                .build()
        }

    ItemHeaderBase(
        item = item,
        showLogo = showLogo,
        backdropImage = {
            AsyncImage(
                model = model,
                contentDescription = null,
                modifier =
                    Modifier.fillMaxSize()
                        .parallaxLayoutModifier(lazyListState = lazyListState, rate = 2),
                placeholder =
                    placeholder ?: ColorPainter(MaterialTheme.colorScheme.surfaceContainer),
                contentScale = ContentScale.Crop,
            )
        },
        content = content,
    )
}

@Composable
private fun ItemHeaderBase(
    item: FindroidItem,
    showLogo: Boolean = false,
    backdropImage: @Composable (() -> Unit),
    content: @Composable (BoxScope.() -> Unit) = {},
) {
    val backgroundColor = MaterialTheme.colorScheme.background
    val safePadding = rememberSafePadding()
    val backdropRatios = LocalBackdropRatios.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    // The header (artwork + title + facts + badges + actions) is a share of the screen height.
    val headerHeight =
        configuration.screenHeightDp.dp *
            (if (isLandscape) {
                backdropRatios.landscapeHeightFraction
            } else {
                backdropRatios.portraitHeightFraction
            })
    val contentTopInset = safePadding.top + MaterialTheme.spacings.gutter

    val logoUri =
        when (item) {
            is FindroidEpisode -> item.images.showLogo
            else -> item.images.logo
        }

    Box(modifier = Modifier.fillMaxWidth().height(headerHeight).clipToBounds()) {
        backdropImage()
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(ScrimLight)
            drawRect(
                brush =
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, backgroundColor),
                        startY = 0f,
                    )
            )
        }
        // Inset the content from the top so taller headers never run under the top bar, and tell
        // the title how much room is left so the block stays inside the header.
        Box(modifier = Modifier.fillMaxSize().padding(top = contentTopInset)) {
            CompositionLocalProvider(
                LocalBackdropContentHeight provides (headerHeight - contentTopInset)
            ) {
                content()
            }
        }
        if (showLogo) {
            AsyncImage(
                model = logoUri,
                contentDescription = null,
                modifier =
                    Modifier.align(Alignment.BottomCenter)
                        .padding(MaterialTheme.spacings.default)
                        .height(100.dp)
                        .fillMaxWidth(),
                contentScale = ContentScale.Fit,
            )
        }
    }
}
