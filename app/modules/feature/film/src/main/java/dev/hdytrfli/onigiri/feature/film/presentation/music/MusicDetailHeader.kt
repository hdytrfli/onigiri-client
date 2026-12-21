package dev.hdytrfli.onigiri.feature.film.presentation.music

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.hdytrfli.onigiri.feature.film.presentation.components.backdropScrim
import dev.hdytrfli.onigiri.models.FindroidImages
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.HeaderRailHeight
import dev.hdytrfli.onigiri.ui.utils.LocalBackdropRatios
import dev.hdytrfli.onigiri.ui.utils.LocalHeaderWide
import dev.hdytrfli.onigiri.ui.utils.parallaxLayoutModifier
import dev.hdytrfli.onigiri.ui.utils.pullOverscrollHeight
import dev.hdytrfli.onigiri.ui.utils.rememberSafePadding

/**
 * The music detail hero, sharing the same screen-height backdrop, scrim and safe-area treatment as
 * the movie/show headers. Music items are not [dev.hdytrfli.onigiri.models.FindroidItem]s, so this
 * is the small analogue of ItemHeader for their two detail pages.
 */
@Composable
fun MusicDetailHeader(
    images: FindroidImages,
    lazyListState: LazyListState,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    MusicDetailHeaderContent(images = images, modifier = modifier, content = content) {
        imageModifier ->
        imageModifier.parallaxLayoutModifier(lazyListState = lazyListState, rate = 2)
    }
}

@Composable
fun MusicDetailHeader(
    images: FindroidImages,
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    MusicDetailHeaderContent(images = images, modifier = modifier, content = content) {
        imageModifier ->
        imageModifier.parallaxLayoutModifier(scrollState = scrollState, rate = 2)
    }
}

@Composable
private fun MusicDetailHeaderContent(
    images: FindroidImages,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
    imageParallax: (Modifier) -> Modifier,
) {
    val safePadding = rememberSafePadding()
    val backdropRatios = LocalBackdropRatios.current
    val configuration = LocalConfiguration.current
    val headerHeight = configuration.screenHeightDp.dp * backdropRatios.heightFraction()
    val contentTopInset = safePadding.top + MaterialTheme.spacings.gutter
    val wide = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val backgroundColor = MaterialTheme.colorScheme.background
    val image = images.backdrop ?: images.primary

    Box(modifier = modifier.fillMaxWidth().pullOverscrollHeight(headerHeight).clipToBounds()) {
        Box(modifier = Modifier.fillMaxSize().backdropScrim(backgroundColor, wide)) {
            if (image != null) {
                AsyncImage(
                    model = image,
                    contentDescription = null,
                    modifier = imageParallax(Modifier.fillMaxSize()),
                    placeholder = ColorPainter(MaterialTheme.colorScheme.surfaceContainer),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Box(
                    modifier =
                        Modifier.fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                )
            }
        }

        CompositionLocalProvider(LocalHeaderWide provides wide) {
            Box(
                modifier =
                    Modifier.fillMaxSize().padding(top = contentTopInset, bottom = HeaderRailHeight)
            ) {
                content()
            }
        }
    }
}
