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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import coil3.BitmapImage
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.request.transformations
import dev.hdytrfli.onigiri.ui.utils.LocalHeaderWide
import dev.hdytrfli.onigiri.ui.utils.titleLogoSize
import kotlin.math.abs

/**
 * The one title-logo slot used everywhere: hero, detail headers, the player overlay and the sheets.
 *
 * The logo's transparent border is cropped from all four sides, then the art is shown in a slot
 * with a minimum width and a maximum height, sitting at the bottom of its box (bottom-left in
 * landscape). A title with no logo uses the exact same slot, so switching between items never moves
 * or resizes anything. [compact] is the slightly smaller player/sheet variant.
 */
@Composable
fun ItemTitle(
    title: String,
    logoUri: Uri?,
    modifier: Modifier = Modifier,
    maxLines: Int = 2,
    textAlign: TextAlign? = null,
    compact: Boolean = false,
    alignStart: Boolean = LocalHeaderWide.current,
) {
    val size = titleLogoSize(compact = compact)
    val resolvedAlign = textAlign ?: if (alignStart) TextAlign.Start else TextAlign.Center
    val boxAlignment = if (alignStart) Alignment.BottomStart else Alignment.BottomCenter

    // Start from a neutral ratio and take the real one from the cropped bitmap as soon as it
    // loads. Rendering is never gated on a measurement, so a logo can't be blank on first frame.
    var ratio by remember(logoUri) { mutableFloatStateOf(DEFAULT_RATIO) }
    val slotWidth = size.minWidth
    val slotHeight = (slotWidth / ratio).coerceAtMost(size.maxHeight)
    val finalWidth = slotWidth.coerceAtMost(slotHeight * ratio)

    Box(modifier = modifier.width(finalWidth).height(slotHeight), contentAlignment = boxAlignment) {
        if (logoUri != null) {
            val context = LocalContext.current
            val model =
                remember(context, logoUri) {
                    ImageRequest.Builder(context)
                        .data(logoUri)
                        .transformations(TrimTransparentTransformation())
                        .crossfade(false)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .build()
                }
            AsyncImage(
                model = model,
                contentDescription = title,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
                onSuccess = { state ->
                    val bitmap = (state.result.image as? BitmapImage)?.bitmap
                    if (bitmap != null && bitmap.height > 0) {
                        val measured = bitmap.width.toFloat() / bitmap.height
                        if (measured > 0f && abs(measured - ratio) > 0.01f) ratio = measured
                    }
                },
            )
        } else {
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

private const val DEFAULT_RATIO = 16f / 9f
