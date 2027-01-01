package dev.hdytrfli.onigiri

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.cachecontrol.CacheControlCacheStrategy
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.CachePolicy
import coil3.request.crossfade
import coil3.svg.SvgDecoder
import dagger.hilt.android.HiltAndroidApp
import dev.hdytrfli.onigiri.settings.domain.AppPreferences
import dev.hdytrfli.onigiri.work.MpvCleanupWorker
import dev.hdytrfli.onigiri.work.SyncWorker
import javax.inject.Inject
import kotlin.time.ExperimentalTime
import okio.Path.Companion.toOkioPath
import timber.log.Timber

@HiltAndroidApp
class BaseApplication : Application(), Configuration.Provider, SingletonImageLoader.Factory {
    @Inject lateinit var appPreferences: AppPreferences

    @Inject lateinit var onboardingSessionMigration: OnboardingSessionMigration

    @Inject lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()

        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }

        onboardingSessionMigration.run()

        val workManager = WorkManager.getInstance(applicationContext)

        scheduleUserDataSync(workManager)

        if (!appPreferences.getValue(appPreferences.mpvMigrated)) {
            scheduleMpvCleanup(workManager)
        }

        // The single subtitle position slider (0 = top, 100 = bottom) became separate margins from
        // the top and bottom edges, both in percent of the screen height.
        val prefs = appPreferences.sharedPreferences
        val legacyKey = "pref_player_mpv_sub_pos"
        val legacyPosition = prefs.getString(legacyKey, null)
        if (legacyPosition != null) {
            val position = legacyPosition.toIntOrNull() ?: 95
            if (
                !prefs.contains(appPreferences.playerMpvSubMarginTop.backendName) &&
                    !prefs.contains(appPreferences.playerMpvSubMarginBottom.backendName)
            ) {
                if (position < 50) {
                    appPreferences.setValue(
                        appPreferences.playerMpvSubMarginTop,
                        position.coerceIn(0, 50).toString(),
                    )
                } else {
                    appPreferences.setValue(
                        appPreferences.playerMpvSubMarginBottom,
                        (100 - position).coerceIn(0, 50).toString(),
                    )
                }
            }
            prefs.edit().remove(legacyKey).apply()
        }
    }

    @OptIn(ExperimentalCoilApi::class, ExperimentalTime::class)
    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(cacheStrategy = { CacheControlCacheStrategy() }))
                add(SvgDecoder.Factory())
            }
            .diskCachePolicy(
                if (appPreferences.getValue(appPreferences.imageCache)) CachePolicy.ENABLED
                else CachePolicy.DISABLED
            )
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("image_cache").toOkioPath())
                    .maxSizeBytes(
                        appPreferences.getValue(appPreferences.imageCacheSize) * 1024L * 1024
                    )
                    .build()
            }
            // Keep decoded cards around while scrolling. The default cache (25% of the app's heap)
            // is quickly outgrown by a grid of large posters, which made every item that came back
            // into view decode again. This pool is shared by every image (posters, backdrops,
            // logos); 0.45 of this device's 256MB limit is ~115MB, still above the Java heap's
            // own working set.
            .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.45).build() }
            // Coil's default (200ms) felt abrupt; 300ms reads as a smooth fade.
            .crossfade(300)
            .build()
    }

    private fun scheduleUserDataSync(workManager: WorkManager) {
        val constraints =
            Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        val syncWorkRequest =
            OneTimeWorkRequestBuilder<SyncWorker>().setConstraints(constraints).build()

        workManager.enqueueUniqueWork(
            uniqueWorkName = "syncUserData",
            existingWorkPolicy = ExistingWorkPolicy.KEEP,
            request = syncWorkRequest,
        )
    }

    private fun scheduleMpvCleanup(workManager: WorkManager) {
        val cleanupRequest = OneTimeWorkRequestBuilder<MpvCleanupWorker>().build()

        workManager.enqueueUniqueWork(
            uniqueWorkName = "mpv_cleanup",
            existingWorkPolicy = ExistingWorkPolicy.KEEP,
            request = cleanupRequest,
        )
    }
}
