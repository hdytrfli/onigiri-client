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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import coil3.compose.AsyncImage
import dev.hdytrfli.onigiri.ui.utils.LocalHeaderWide
import dev.hdytrfli.onigiri.ui.utils.titleLogoSize

/**
 * The one title-logo slot used everywhere: hero, detail headers, player overlay and sheets.
 *
 * The transparent border is cropped from all four sides before display. The slot is sized from the
 * cropped aspect ratio, with a minimum width and a maximum height, and the art sits at the bottom
 * of the box (bottom-left in landscape). A title without a logo uses the same box.
 *
 * The ratio and the trimmed bitmap are warmed before the logo is drawn, so the crop and the size
 * are final on the first frame - no jump from an uncropped position, no resize after loading.
 * [compact] is the slightly smaller player/sheet variant.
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
    widthFraction: Float? = null,
    widthDp: androidx.compose.ui.unit.Dp? = null,
    capHeight: Boolean = true,
    /** Let the text-only fallback take its natural height instead of the 16:9 logo box. */
    wrapTextFallback: Boolean = false,
    /** Optional style for the text-only fallback; family and alignment are kept. */
    fallbackTextStyle: TextStyle? = null,
) {
    val size =
        titleLogoSize(compact = compact, widthFraction = widthFraction, widthOverride = widthDp)
    val resolvedAlign = textAlign ?: if (alignStart) TextAlign.Start else TextAlign.Center
    val boxAlignment = if (alignStart) Alignment.BottomStart else Alignment.BottomCenter

    val context = LocalContext.current
    val model =
        remember(context, logoUri) { logoUri?.let { TitleLogoPrefetch.request(context, it) } }
    // A warm cache (from Home, the hero or an earlier visit) means the logo is ready on frame one.
    var ready by
        remember(logoUri) { mutableStateOf(logoUri == null || LogoAspects.ratio(logoUri) != null) }
    var failed by remember(logoUri) { mutableStateOf(false) }
    LaunchedEffect(logoUri, context) {
        if (logoUri != null) {
            TitleLogoPrefetch.warm(context, logoUri)
            ready = true
        }
    }

    val ratio = logoUri?.let { LogoAspects.ratio(it) } ?: DEFAULT_RATIO
    val width = size.minWidth
    // The overlay opts out of the cap so its configured width is honoured exactly; otherwise a
    // tall logo would be narrowed by a height limit meant for the much larger header slots.
    val height = if (capHeight) (width / ratio).coerceAtMost(size.maxHeight) else width / ratio
    val finalWidth = if (capHeight) width.coerceAtMost(height * ratio) else width
    val showFallback = logoUri == null || failed

    Box(
        modifier =
            modifier
                .width(finalWidth)
                .then(if (showFallback && wrapTextFallback) Modifier else Modifier.height(height)),
        contentAlignment = boxAlignment,
    ) {
        when {
            showFallback ->
                Text(
                    text = title,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = maxLines,
                    style =
                        (fallbackTextStyle ?: MaterialTheme.typography.displaySmall).copy(
                            fontFamily = FontFamily.Serif,
                            textAlign = resolvedAlign,
                        ),
                    textAlign = resolvedAlign,
                )
            ready ->
                AsyncImage(
                    model = model,
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    alignment = boxAlignment,
                    modifier = Modifier.fillMaxSize(),
                    onError = { failed = true },
                )
            // Nothing is drawn until the crop is known. This lasts one frame on a cold cache and
            // zero frames when the logo was prefetched with the rest of the list.
            else -> Unit
        }
    }
}

private const val DEFAULT_RATIO = 16f / 9f
