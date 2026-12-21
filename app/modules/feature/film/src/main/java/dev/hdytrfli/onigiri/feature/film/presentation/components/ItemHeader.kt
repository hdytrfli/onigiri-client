package dev.hdytrfli.onigiri.feature.film.presentation.components

import android.content.res.Configuration
import android.net.Uri
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.request.transformations
import dev.hdytrfli.onigiri.models.FindroidBook
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.models.FindroidSeason
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.HeaderRailHeight
import dev.hdytrfli.onigiri.ui.utils.LocalBackdropRatios
import dev.hdytrfli.onigiri.ui.utils.LocalEpisodeShowBackdrop
import dev.hdytrfli.onigiri.ui.utils.LocalHeaderWide
import dev.hdytrfli.onigiri.ui.utils.parallaxLayoutModifier
import dev.hdytrfli.onigiri.ui.utils.pullOverscrollHeight
import dev.hdytrfli.onigiri.ui.utils.rememberSafePadding

@Composable
fun ItemHeader(
    item: FindroidItem,
    scrollState: ScrollState,
    showLogo: Boolean = false,
    content: @Composable (BoxScope.() -> Unit) = {},
) {
    val context = LocalContext.current
    val showEpisodeBackdrop = LocalEpisodeShowBackdrop.current
    var backdropUri =
        when (item) {
            is FindroidEpisode ->
                if (showEpisodeBackdrop) item.images.showBackdrop else item.images.primary
            is FindroidSeason -> item.images.showBackdrop
            is FindroidBook -> item.images.backdrop ?: item.images.primary
            else -> item.images.backdrop
        }
    val backdropBlurHash =
        when (item) {
            is FindroidEpisode -> if (showEpisodeBackdrop) null else item.images.primaryBlurHash
            // Local seasons show the series backdrop, which has no stored blur hash.
            is FindroidSeason -> null
            is FindroidBook ->
                if (item.images.backdrop != null) {
                    item.images.backdropBlurHash
                } else {
                    item.images.primaryBlurHash
                }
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
                // Same size and memory cache as the hero prefetch, so a cached backdrop is
                // ready on the first frame of the detail page.
                .size(coil3.size.Size(1600, 900))
                .memoryCachePolicy(CachePolicy.ENABLED)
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
                        .parallaxLayoutModifier(scrollState = scrollState, rate = 2),
                placeholder =
                    placeholder ?: ColorPainter(MaterialTheme.colorScheme.surfaceContainer),
                contentScale = ContentScale.Crop,
            )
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
    val showEpisodeBackdrop = LocalEpisodeShowBackdrop.current
    var backdropUri =
        when (item) {
            is FindroidEpisode ->
                if (showEpisodeBackdrop) item.images.showBackdrop else item.images.primary
            is FindroidSeason -> item.images.showBackdrop
            else -> item.images.backdrop
        }
    val backdropBlurHash =
        when (item) {
            is FindroidEpisode -> if (showEpisodeBackdrop) null else item.images.primaryBlurHash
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
                // Same size and memory cache as the hero prefetch, so a cached backdrop is
                // ready on the first frame of the detail page.
                .size(coil3.size.Size(1600, 900))
                .memoryCachePolicy(CachePolicy.ENABLED)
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
    // The header (artwork + title + facts + badges + actions) is a share of the screen height.
    val headerHeight = configuration.screenHeightDp.dp * backdropRatios.heightFraction()
    val contentTopInset = safePadding.top + MaterialTheme.spacings.gutter
    val wide = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val logoUri =
        when (item) {
            is FindroidEpisode -> item.images.showLogo
            else -> item.images.logo
        }

    Box(modifier = Modifier.fillMaxWidth().pullOverscrollHeight(headerHeight).clipToBounds()) {
        Box(modifier = Modifier.fillMaxSize().backdropScrim(backgroundColor, wide)) {
            backdropImage()
        }
        // Inset the content from the top so taller headers never run under the top bar, and leave
        // the same bottom rail the home hero uses for its page dots.
        CompositionLocalProvider(LocalHeaderWide provides wide) {
            Box(
                modifier =
                    Modifier.fillMaxSize().padding(top = contentTopInset, bottom = HeaderRailHeight)
            ) {
                content()
            }
        }
        if (showLogo && logoUri != null) {
            val context = LocalContext.current
            val logoModel =
                remember(context, logoUri) {
                    ImageRequest.Builder(context)
                        .data(logoUri)
                        .transformations(TrimTransparentTransformation())
                        .crossfade(false)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .build()
                }
            AsyncImage(
                model = logoModel,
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
