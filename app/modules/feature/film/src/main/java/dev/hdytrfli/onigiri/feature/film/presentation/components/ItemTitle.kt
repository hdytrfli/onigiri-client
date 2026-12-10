package dev.hdytrfli.onigiri.feature.film.presentation.components

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.transformations
import dev.hdytrfli.onigiri.ui.utils.LocalTitleImageConfig

/**
 * Shows the item's title logo, or plain text when the item has no logo.
 *
 * The logo's transparent padding is measured once in [LogoAspects] and the box is sized to the
 * visible art, so the title hugs its content instead of leaving a 16:9 band of empty space. Text
 * titles keep the full 16:9 box so two lines fit.
 */
@Composable
fun ItemTitle(
    title: String,
    logoUri: Uri?,
    modifier: Modifier = Modifier,
    maxLines: Int = 2,
    textAlign: TextAlign = TextAlign.Center,
) {
    val configuration = LocalConfiguration.current
    val titleConfig = LocalTitleImageConfig.current
    val isTablet = configuration.smallestScreenWidthDp >= TABLET_MIN_WIDTH_DP
    val widthFraction = if (isTablet) titleConfig.tabletWidth else titleConfig.portraitWidth
    // The short side of the screen, so the title has the same width in portrait and landscape.
    val maxWidth =
        (minOf(configuration.screenWidthDp, configuration.screenHeightDp) * widthFraction).dp
    val maxSlotHeight = maxWidth * 9f / 16f

    if (logoUri != null) {
        val context = LocalContext.current
        val ratio = LogoAspects.ratio(logoUri)
        LaunchedEffect(logoUri) { LogoAspects.precompute(context, listOf(logoUri)) }
        val slotHeight =
            ratio?.let { (maxWidth / it).coerceIn(maxWidth / 5f, maxSlotHeight) } ?: maxSlotHeight
        val model =
            remember(context, logoUri) {
                ImageRequest.Builder(context)
                    .data(logoUri)
                    .transformations(TrimTransparentTransformation())
                    // Logos are one-off images: served from disk, not the bitmap pool.
                    .memoryCachePolicy(CachePolicy.DISABLED)
                    .build()
            }
        Box(
            modifier = modifier.width(maxWidth).height(slotHeight),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = model,
                contentDescription = title,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    } else {
        Box(
            modifier = modifier.width(maxWidth).height(maxSlotHeight),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = title,
                overflow = TextOverflow.Ellipsis,
                maxLines = maxLines,
                style =
                    MaterialTheme.typography.displaySmall.copy(
                        fontFamily = FontFamily.Serif,
                        textAlign = textAlign,
                    ),
                textAlign = textAlign,
            )
        }
    }
}

private const val TABLET_MIN_WIDTH_DP = 600
