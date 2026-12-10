package dev.hdytrfli.onigiri.feature.film.presentation.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PointF
import android.media.FaceDetector
import android.net.Uri
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.BitmapImage
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Size

/**
 * Horizontal focus point (0..1) of each backdrop, taken from the largest face. Measured once and
 * cached, so the hero can precompute every slide before it is drawn and the crop never shifts.
 */
object BackdropFocus {
    /** Where the face sits (0..1) and the source's width / height. */
    data class Focus(val center: Float, val aspect: Float)

    private val focuses = mutableStateMapOf<String, Focus>()

    /** The focus for [uri], or null while it is still being measured. */
    fun focus(uri: Uri): Focus? = focuses[uri.toString()]

    suspend fun precompute(context: Context, uris: Collection<Uri>) {
        val loader = SingletonImageLoader.get(context)
        for (uri in uris) {
            val key = uri.toString()
            if (focuses.containsKey(key)) continue
            focuses[key] =
                runCatching {
                    val request =
                        ImageRequest.Builder(context).data(uri).size(Size(480, 480)).build()
                    val result = loader.execute(request) as? SuccessResult
                    val bitmap = (result?.image as? BitmapImage)?.bitmap ?: return@runCatching null
                    Focus(
                        center = faceCenter(bitmap) ?: 0.5f,
                        aspect = bitmap.width.toFloat() / bitmap.height.toFloat(),
                    )
                }
                    .getOrNull() ?: Focus(center = 0.5f, aspect = 16f / 9f)
        }
    }

    @Suppress("DEPRECATION")
    private fun faceCenter(source: Bitmap): Float? {
        val software =
            if (source.config == Bitmap.Config.HARDWARE) {
                source.copy(Bitmap.Config.ARGB_8888, false) ?: return null
            } else {
                source
            }
        // FaceDetector only accepts RGB_565 bitmaps with an even width.
        val width = software.width and 1.inv()
        if (width < 2) return null
        val bitmap =
            if (software.config == Bitmap.Config.RGB_565 && software.width == width) {
                software
            } else {
                val scaled = Bitmap.createScaledBitmap(software, width, software.height, false)
                scaled.copy(Bitmap.Config.RGB_565, false) ?: return null
            }
        val detector = FaceDetector(bitmap.width, bitmap.height, MAX_FACES)
        val faces = arrayOfNulls<FaceDetector.Face>(MAX_FACES)
        return try {
            val count = detector.findFaces(bitmap, faces)
            val face =
                faces
                    .take(count)
                    .filterNotNull()
                    .filter { it.confidence() >= MIN_FACE_CONFIDENCE }
                    .maxByOrNull { it.confidence() } ?: return null
            val middle = PointF()
            face.getMidPoint(middle)
            (middle.x / bitmap.width).coerceIn(0f, 1f)
        } catch (_: Exception) {
            null
        }
    }

    private const val MAX_FACES = 8

    /** Low-confidence hits are usually posters or text; those keep the centre crop. */
    private const val MIN_FACE_CONFIDENCE = 0.3f
}

/**
 * Draws a backdrop cropped so the face sits in the middle. The shift is done through the crop
 * alignment, not by moving the image, so the artwork always covers the whole area and can never
 * show a hard edge - if the source has no spare horizontal room the crop simply stays centred.
 *
 * The image is only drawn once its focus is known (precomputed for hero slides), so the crop never
 * changes in front of the user.
 */
@Composable
fun FocusedBackdrop(
    uri: Uri?,
    model: Any?,
    placeholder: Painter?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    LaunchedEffect(uri) { uri?.let { BackdropFocus.precompute(context, listOf(it)) } }
    val focus = uri?.let { BackdropFocus.focus(it) }

    BoxWithConstraints(modifier = modifier.fillMaxSize().clipToBounds()) {
        val boxAspect = if (maxHeight > 0.dp) maxWidth / maxHeight else 1f
        val imageAspect = focus?.aspect ?: (16f / 9f)
        // Crop only has horizontal slack when the source is wider than the box.
        val ratio = imageAspect / boxAspect
        val bias =
            if (focus == null || ratio <= 1.01f) {
                0f
            } else {
                // Centre the face; at +/-1 the image edge is flush with the screen edge, so the
                // edge itself is never exposed.
                (ratio * (2f * focus.center - 1f) / (ratio - 1f)).coerceIn(-1f, 1f)
            }

        if (focus != null) {
            AsyncImage(
                model = model,
                contentDescription = null,
                placeholder = null,
                contentScale = ContentScale.Crop,
                // The crop window, not the image, is what moves; Crop always fills the box, so no
                // edge can ever be exposed.
                alignment = BiasAlignment(horizontalBias = bias, verticalBias = 0f),
                modifier = Modifier.fillMaxSize(),
            )
        } else if (placeholder != null) {
            // Waiting for the measurement: show the blur placeholder instead of jumping later.
            androidx.compose.foundation.Image(
                painter = placeholder,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
