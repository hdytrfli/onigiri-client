package dev.hdytrfli.onigiri.feature.film.presentation.components

import android.content.res.Configuration
import android.net.Uri
import androidx.compose.foundation.layout.Box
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
import coil3.request.ImageRequest
import dev.hdytrfli.onigiri.ui.utils.LocalHeaderWide
import dev.hdytrfli.onigiri.ui.utils.LocalTitleImageConfig

/**
 * The item's title logo, or the plain title when it has no logo.
 *
 * Kept deliberately simple: a fixed width from the configured fraction of the screen and a 16:9
 * box, with the image fitted inside it. This is the layout that was used before the backdrop work;
 * measuring and trimming transparent bounds made logos vanish on first composition and resize after
 * they appeared.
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
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val titleConfig = LocalTitleImageConfig.current
    val widthFraction =
        when {
            configuration.smallestScreenWidthDp >= TABLET_MIN_WIDTH_DP -> titleConfig.tabletWidth
            isLandscape -> titleConfig.landscapeWidth
            else -> titleConfig.portraitWidth
        }
    val titleWidth = (configuration.screenWidthDp * widthFraction).dp
    val titleHeight = titleWidth * 9f / 16f

    if (logoUri != null) {
        val context = LocalContext.current
        val model =
            remember(context, logoUri) { ImageRequest.Builder(context).data(logoUri).build() }
        AsyncImage(
            model = model,
            contentDescription = title,
            contentScale = ContentScale.Fit,
            alignment = if (wide) Alignment.CenterStart else Alignment.Center,
            modifier = modifier.width(titleWidth).height(titleHeight),
        )
    } else {
        Box(
            modifier = modifier.width(titleWidth).height(titleHeight),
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
                textAlign = resolvedAlign,
            )
        }
    }
}

private const val TABLET_MIN_WIDTH_DP = 600
