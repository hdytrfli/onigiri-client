package dev.hdytrfli.onigiri.feature.film.presentation.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.net.Uri
import androidx.compose.runtime.mutableStateMapOf
import coil3.BitmapImage
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Size
import coil3.transform.Transformation

/**
 * The opaque aspect ratio of title logos, computed once per image and cached.
 *
 * Logos are often letterboxed inside a transparent canvas, which leaves a large empty band above
 * and below the art. Measuring the visible pixels up front - for every slide before the carousel is
 * used - lets the title hug its content without resizing an image after it appears, which was the
 * source of the jump between slides.
 */
object LogoAspects {
    private val ratios = mutableStateMapOf<String, Float>()

    /** The visible width / height ratio for [logo], or null while it is being measured. */
    fun ratio(logo: Uri): Float? = ratios[logo.toString()]

    /** Measures every logo that has not been measured yet. Safe to call repeatedly. */
    suspend fun precompute(context: Context, logos: Collection<Uri>) {
        val loader = SingletonImageLoader.get(context)
        for (logo in logos) {
            val key = logo.toString()
            if (ratios.containsKey(key)) continue
            val ratio = runCatching {
                val request = ImageRequest.Builder(context).data(logo).size(Size(320, 320)).build()
                val result = loader.execute(request) as? SuccessResult
                val bitmap = (result?.image as? BitmapImage)?.bitmap
                bitmap?.let { alphaAspect(it) }
            }
                .getOrNull()
            ratios[key] = ratio ?: DEFAULT_ASPECT
        }
    }

    private fun alphaAspect(source: Bitmap): Float? {
        val bounds = alphaBounds(source) ?: return null
        return (bounds.width().toFloat() / bounds.height().toFloat()).takeIf { it > 0f }
    }

    /** The opaque pixels of an image, or null when everything is transparent. */
    fun alphaBounds(source: Bitmap): Rect? {
        // Hardware bitmaps cannot be read pixel by pixel, so copy them into software memory first.
        val bitmap =
            if (source.config == Bitmap.Config.HARDWARE) {
                source.copy(Bitmap.Config.ARGB_8888, false) ?: return null
            } else {
                source
            }
        val width = bitmap.width
        val height = bitmap.height
        if (width == 0 || height == 0) return null
        var minX = width
        var minY = height
        var maxX = -1
        var maxY = -1
        val row = IntArray(width)
        for (y in 0 until height) {
            bitmap.getPixels(row, 0, width, 0, y, width, 1)
            for (x in 0 until width) {
                if (Color.alpha(row[x]) > ALPHA_THRESHOLD) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < minX || maxY < minY) return null
        return Rect(minX, minY, maxX + 1, maxY + 1)
    }

    private const val ALPHA_THRESHOLD = 8
    private const val DEFAULT_ASPECT = 16f / 9f
}

/**
 * Crops a logo to the same opaque bounds [LogoAspects] measures, so the displayed bitmap has the
 * ratio the title slot was sized from. Without it, a letterboxed logo (e.g. Fanart's 800x310
 * canvas) is fitted inside a much wider slot and appears smaller than intended.
 */
class TrimTransparentTransformation : Transformation() {
    override val cacheKey: String = "trim-transparent"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val bounds = LogoAspects.alphaBounds(input) ?: return input
        if (bounds.width() <= 0 || bounds.height() <= 0) return input
        return Bitmap.createBitmap(input, bounds.left, bounds.top, bounds.width(), bounds.height())
    }
}
