package dev.hdytrfli.onigiri.feature.film.presentation.components

import android.content.Context
import android.net.Uri
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.request.transformations
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Warms everything a title logo needs before it is drawn: the cropped aspect ratio and the trimmed
 * bitmap in Coil's memory cache. Drawing only after this finishes is what stops a logo from first
 * appearing at its uncropped position and then jumping into place.
 */
object TitleLogoPrefetch {
    fun request(context: Context, logo: Uri): ImageRequest =
        ImageRequest.Builder(context)
            .data(logo)
            // Decode at the source resolution: without this, Coil sizes the decode to whatever
            // the first composable measured, which made a slider logo look soft until the detail
            // page requested the same image at a different, sharper size.
            .size(coil3.size.Size.ORIGINAL)
            .transformations(TrimTransparentTransformation())
            .crossfade(false)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .build()

    suspend fun warm(context: Context, logo: Uri) =
        withContext(Dispatchers.Default) {
            LogoAspects.precompute(context, listOf(logo))
            runCatching { SingletonImageLoader.get(context).execute(request(context, logo)) }
        }

    suspend fun warmAll(context: Context, logos: Collection<Uri>) =
        withContext(Dispatchers.Default) {
            LogoAspects.precompute(context, logos)
            for (logo in logos) {
                runCatching { SingletonImageLoader.get(context).execute(request(context, logo)) }
            }
        }
}
