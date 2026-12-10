package dev.hdytrfli.onigiri.feature.film.presentation.components

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import dev.hdytrfli.onigiri.ui.utils.LocalBackdropContentHeight
import dev.hdytrfli.onigiri.ui.utils.LocalTitleImageConfig

/**
 * Shows the item's title logo image when available, falling back to plain text otherwise.
 *
 * The logo takes the configured fraction of the screen's short side, so it keeps the same width in
 * portrait and landscape, inside a fixed 16:9 box. [logoHeight] can tighten the height for inline
 * uses.
 */
@Composable
fun ItemTitle(
    title: String,
    logoUri: Uri?,
    modifier: Modifier = Modifier,
    maxLines: Int = 3,
    style: TextStyle = MaterialTheme.typography.headlineMedium,
    logoHeight: Dp = Dp.Unspecified,
    alignment: Alignment = Alignment.BottomStart,
    textAlign: TextAlign? = null,
) {
    if (logoUri != null) {
        val configuration = LocalConfiguration.current
        val titleConfig = LocalTitleImageConfig.current
        // The short side of the screen, so the title has the same width in portrait and landscape.
        val maxWidth =
            (minOf(configuration.screenWidthDp, configuration.screenHeightDp) *
                    titleConfig.portraitWidth)
                .dp
        // Clamp the width only: the height follows the logo's own ratio, so the title sits on the
        // same baseline whatever its shape.
        val ratioHeight = maxWidth / (16f / 9f)
        // Keep the title small enough that the facts, badges and actions still fit in the header.
        val contentHeight = LocalBackdropContentHeight.current
        val fittedHeight =
            if (contentHeight.value.isFinite()) contentHeight * TITLE_HEIGHT_SHARE else Dp.Infinity
        val maxHeight =
            minOf(
                if (logoHeight == Dp.Unspecified) ratioHeight else minOf(logoHeight, ratioHeight),
                fittedHeight,
            )
        val context = LocalContext.current
        val model =
            remember(context, logoUri) {
                ImageRequest.Builder(context)
                    .data(logoUri)
                    // Logos are one-off images: served from disk, not the bitmap pool.
                    .memoryCachePolicy(CachePolicy.DISABLED)
                    .build()
            }
        // A fixed-size slot with the artwork pinned to its bottom keeps the title's baseline
        // steady.
        Box(
            modifier = modifier.width(maxWidth).height(maxHeight),
            contentAlignment = alignment,
        ) {
            AsyncImage(
                model = model,
                contentDescription = title,
                contentScale = ContentScale.Fit,
                alignment = alignment,
                modifier = Modifier.fillMaxSize(),
            )
        }
    } else {
        Text(
            text = title,
            overflow = TextOverflow.Ellipsis,
            maxLines = maxLines,
            style = style,
            textAlign = textAlign,
            modifier = modifier,
        )
    }
}

/** Share of the header's content height a title may take. */
private const val TITLE_HEIGHT_SHARE = 0.42f
