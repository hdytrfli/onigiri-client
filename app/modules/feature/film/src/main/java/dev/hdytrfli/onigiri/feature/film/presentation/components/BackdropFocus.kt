package dev.hdytrfli.onigiri.feature.film.presentation.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PointF
import android.media.FaceDetector
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import coil3.BitmapImage
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Size

/**
 * Horizontal focus point (0..1) of each backdrop, taken from the largest face when one is found.
 * Measured once per image and cached, so the hero can precompute every slide before it is shown.
 */
object BackdropFocus {
    private val centers = mutableStateMapOf<String, Float>()

    /** The face centre for [uri], or null while it is being measured. */
    fun center(uri: Uri): Float? = centers[uri.toString()]

    suspend fun precompute(context: Context, uris: Collection<Uri>) {
        val loader = SingletonImageLoader.get(context)
        for (uri in uris) {
            val key = uri.toString()
            if (centers.containsKey(key)) continue
            centers[key] =
                runCatching {
                    val request =
                        ImageRequest.Builder(context).data(uri).size(Size(480, 480)).build()
                    val result = loader.execute(request) as? SuccessResult
                    val bitmap = (result?.image as? BitmapImage)?.bitmap
                    bitmap?.let { faceCenter(it) }
                }
                    .getOrNull() ?: 0.5f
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
                Bitmap.createScaledBitmap(software, width, software.height, false).let { scaled ->
                    scaled.copy(Bitmap.Config.RGB_565, false) ?: return null
                }
            }
        val detector = FaceDetector(bitmap.width, bitmap.height, MAX_FACES)
        val faces = arrayOfNulls<FaceDetector.Face>(MAX_FACES)
        return try {
            val count = detector.findFaces(bitmap, faces)
            val face =
                faces.take(count).filterNotNull().maxByOrNull { it.confidence() } ?: return null
            val middle = PointF()
            face.getMidPoint(middle)
            (middle.x / bitmap.width).coerceIn(0f, 1f)
        } catch (_: Exception) {
            null
        }
    }

    private const val MAX_FACES = 8
}

/** Extra width on each backdrop so the focus and the drag can pan without exposing an edge. */
const val BACKDROP_OVERSCAN = 0.4f

/** The most the crop may move either way, as a fraction of the viewport width. */
private const val MAX_FOCUS_SHIFT = BACKDROP_OVERSCAN / 2f

/**
 * Draws a backdrop with the crop shifted so the face is centred, keeping the same vertical framing
 * as before. At rest with no face detected it is exactly the old centre crop.
 */
@Composable
fun FocusedBackdrop(
    uri: Uri?,
    model: Any?,
    placeholder: Painter?,
    modifier: Modifier = Modifier,
    dragShift: Float = 0f,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(uri) { uri?.let { BackdropFocus.precompute(context, listOf(it)) } }

    val faceCenter = uri?.let { BackdropFocus.center(it) }
    val target = ((0.5f - (faceCenter ?: 0.5f)).coerceIn(-MAX_FOCUS_SHIFT, MAX_FOCUS_SHIFT))
    val focusShift by animateFloatAsState(target, label = "backdrop-focus-shift")

    Box(modifier = modifier.fillMaxSize().clipToBounds()) {
        AsyncImage(
            model = model,
            contentDescription = null,
            placeholder = placeholder,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier.align(Alignment.Center)
                    .fillMaxHeight()
                    .fillMaxWidth(1f + BACKDROP_OVERSCAN)
                    .graphicsLayer {
                        val shift =
                            (focusShift + dragShift).coerceIn(-MAX_FOCUS_SHIFT, MAX_FOCUS_SHIFT)
                        translationX = shift * size.width / (1f + BACKDROP_OVERSCAN)
                    },
        )
    }
}
