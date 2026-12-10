package dev.hdytrfli.onigiri.feature.film.presentation.components

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import dev.hdytrfli.onigiri.ui.utils.LocalTitleImageConfig

/**
 * Shows the item's title logo, or plain text when the item has no logo. Both use the same 16:9 slot
 * (the configured fraction of the screen's short side), so the facts, badges and actions below
 * always land in the same place and the artwork never resizes or shifts between items. Any
 * transparent padding inside the logo image is left as it is.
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
    // The short side of the screen, so the title has the same width in portrait and landscape.
    val maxWidth =
        (minOf(configuration.screenWidthDp, configuration.screenHeightDp) *
                titleConfig.portraitWidth)
            .dp
    val slotHeight = maxWidth * 9f / 16f

    Box(
        modifier = modifier.width(maxWidth).height(slotHeight),
        contentAlignment = Alignment.Center,
    ) {
        if (logoUri != null) {
            val context = LocalContext.current
            val model =
                remember(context, logoUri) {
                    ImageRequest.Builder(context)
                        .data(logoUri)
                        // Logos are one-off images: served from disk, not the bitmap pool.
                        .memoryCachePolicy(CachePolicy.DISABLED)
                        .build()
                }
            AsyncImage(
                model = model,
                contentDescription = title,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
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
