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
import coil3.request.crossfade
import coil3.request.transformations
import dev.hdytrfli.onigiri.ui.utils.LocalHeaderWide
import dev.hdytrfli.onigiri.ui.utils.LocalTitleImageConfig

/**
 * Shows the item's title logo, or plain text when the item has no logo.
 *
 * The logo's transparent bounds are measured before it is shown and the slot is sized from that
 * ratio, so only the visible art is displayed and the box never changes after the fact.
 */
@Composable
fun ItemTitle(
    title: String,
    logoUri: Uri?,
    modifier: Modifier = Modifier,
    maxLines: Int = 2,
    textAlign: TextAlign? = null,
) {
    val wide = LocalHeaderWide.current
    val resolvedAlign = textAlign ?: if (wide) TextAlign.Start else TextAlign.Center
    val configuration = LocalConfiguration.current
    val titleConfig = LocalTitleImageConfig.current
    val isTablet = configuration.smallestScreenWidthDp >= TABLET_MIN_WIDTH_DP
    val widthFraction = if (isTablet) titleConfig.tabletWidth else titleConfig.portraitWidth
    // The short side of the screen, so the title has the same width in portrait and landscape.
    val maxWidth =
        (minOf(configuration.screenWidthDp, configuration.screenHeightDp) * widthFraction).dp
    val maxSlotHeight = maxWidth * 0.7f

    if (logoUri != null) {
        val context = LocalContext.current
        val ratio = LogoAspects.ratio(logoUri)
        if (ratio == null) {
            LaunchedEffect(logoUri) { LogoAspects.precompute(context, listOf(logoUri)) }
        }
        val slotHeight =
            ratio?.let { (maxWidth / it).coerceIn(maxWidth / 3f, maxSlotHeight) } ?: maxSlotHeight
        val model =
            remember(context, logoUri) {
                ImageRequest.Builder(context)
                    .data(logoUri)
                    .size(coil3.size.Size(600, 600))
                    .transformations(TrimTransparentTransformation())
                    .crossfade(false)
                    // Warmed by the hero's preload, so the first slide has no decode flash.
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .build()
            }
        Box(
            modifier = modifier.width(maxWidth).height(slotHeight),
            contentAlignment = if (wide) Alignment.CenterStart else Alignment.Center,
        ) {
            if (ratio != null) {
                AsyncImage(
                    model = model,
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    } else {
        Box(
            modifier = modifier.width(maxWidth).height(maxSlotHeight),
            contentAlignment = if (wide) Alignment.CenterStart else Alignment.Center,
        ) {
            Text(
                text = title,
                overflow = TextOverflow.Ellipsis,
                maxLines = maxLines,
                style =
                    MaterialTheme.typography.displaySmall.copy(
                        fontFamily = FontFamily.Serif,
                        textAlign = resolvedAlign,
                    ),
                textAlign = textAlign,
            )
        }
    }
}

private const val TABLET_MIN_WIDTH_DP = 600
