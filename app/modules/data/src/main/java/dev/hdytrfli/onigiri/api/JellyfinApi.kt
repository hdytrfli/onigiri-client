package dev.hdytrfli.onigiri.api

import android.content.Context
import dev.hdytrfli.onigiri.data.BuildConfig
import dev.hdytrfli.onigiri.settings.domain.Constants
import java.util.UUID
import kotlin.time.DurationUnit
import kotlin.time.toDuration
import org.jellyfin.sdk.android.androidDevice
import org.jellyfin.sdk.api.client.HttpClientOptions
import org.jellyfin.sdk.api.client.extensions.artistsApi
import org.jellyfin.sdk.api.client.extensions.audioApi
import org.jellyfin.sdk.api.client.extensions.brandingApi
import org.jellyfin.sdk.api.client.extensions.devicesApi
import org.jellyfin.sdk.api.client.extensions.genresApi
import org.jellyfin.sdk.api.client.extensions.imageApi
import org.jellyfin.sdk.api.client.extensions.itemLookupApi
import org.jellyfin.sdk.api.client.extensions.itemRefreshApi
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.api.client.extensions.mediaInfoApi
import org.jellyfin.sdk.api.client.extensions.mediaSegmentsApi
import org.jellyfin.sdk.api.client.extensions.moviesApi
import org.jellyfin.sdk.api.client.extensions.playStateApi
import org.jellyfin.sdk.api.client.extensions.quickConnectApi
import org.jellyfin.sdk.api.client.extensions.remoteImageApi
import org.jellyfin.sdk.api.client.extensions.searchApi
import org.jellyfin.sdk.api.client.extensions.sessionApi
import org.jellyfin.sdk.api.client.extensions.subtitleApi
import org.jellyfin.sdk.api.client.extensions.suggestionsApi
import org.jellyfin.sdk.api.client.extensions.systemApi
import org.jellyfin.sdk.api.client.extensions.trickplayApi
import org.jellyfin.sdk.api.client.extensions.tvShowsApi
import org.jellyfin.sdk.api.client.extensions.userApi
import org.jellyfin.sdk.api.client.extensions.userLibraryApi
import org.jellyfin.sdk.api.client.extensions.userViewsApi
import org.jellyfin.sdk.api.client.extensions.videosApi
import org.jellyfin.sdk.createJellyfin
import org.jellyfin.sdk.model.ClientInfo

/**
 * Jellyfin API class using org.jellyfin.sdk:jellyfin-platform-android
 *
 * @param androidContext The context
 * @param socketTimeout The socket timeout
 * @constructor Creates a new [JellyfinApi] instance
 */
class JellyfinApi(
    androidContext: Context,
    requestTimeout: Long = Constants.NETWORK_DEFAULT_REQUEST_TIMEOUT,
    connectTimeout: Long = Constants.NETWORK_DEFAULT_CONNECT_TIMEOUT,
    socketTimeout: Long = Constants.NETWORK_DEFAULT_SOCKET_TIMEOUT,
) {
    // The SDK defaults to Android's ANDROID_ID, which is shared by every app signed with the same
    // key. Installing a second build (e.g. staging alongside hot-reload) then makes both clients
    // claim the same Jellyfin device/session and requests collide on the server. Keep a random id
    // scoped to this app's own storage instead.
    private val deviceInfo =
        androidDevice(androidContext).let { defaultDevice ->
            val prefs =
                androidContext.applicationContext.getSharedPreferences(
                    DEVICE_ID_PREFS,
                    Context.MODE_PRIVATE,
                )
            val deviceId =
                synchronized(prefs) {
                    prefs.getString(DEVICE_ID_KEY, null)
                        ?: UUID.randomUUID().toString().also {
                            prefs.edit().putString(DEVICE_ID_KEY, it).apply()
                        }
                }
            defaultDevice.copy(id = deviceId)
        }

    val jellyfin = createJellyfin {
        clientInfo =
            ClientInfo(
                name =
                    androidContext.applicationInfo
                        .loadLabel(androidContext.packageManager)
                        .toString(),
                version = BuildConfig.VERSION_NAME,
            )
        context = androidContext
        deviceInfo = this@JellyfinApi.deviceInfo
    }
    val api =
        jellyfin.createApi(
            httpClientOptions =
                HttpClientOptions(
                    requestTimeout = requestTimeout.toDuration(DurationUnit.MILLISECONDS),
                    connectTimeout = connectTimeout.toDuration(DurationUnit.MILLISECONDS),
                    socketTimeout = socketTimeout.toDuration(DurationUnit.MILLISECONDS),
                )
        )
    var userId: UUID? = null

    val artistsApi = api.artistsApi
    val audioApi = api.audioApi
    val brandingApi = api.brandingApi
    val devicesApi = api.devicesApi
    val genresApi = api.genresApi
    val imageApi = api.imageApi
    val itemsApi = api.itemsApi
    val libraryApi = api.libraryApi
    val itemLookupApi = api.itemLookupApi
    val itemRefreshApi = api.itemRefreshApi
    val mediaInfoApi = api.mediaInfoApi
    val mediaSegmentsApi = api.mediaSegmentsApi
    val moviesApi = api.moviesApi
    val playStateApi = api.playStateApi
    val quickConnectApi = api.quickConnectApi
    val remoteImageApi = api.remoteImageApi
    val searchApi = api.searchApi
    val sessionApi = api.sessionApi
    val showsApi = api.tvShowsApi
    val subtitleApi = api.subtitleApi
    val suggestionsApi = api.suggestionsApi
    val systemApi = api.systemApi
    val trickplayApi = api.trickplayApi
    val userApi = api.userApi
    val userLibraryApi = api.userLibraryApi
    val videosApi = api.videosApi
    val viewsApi = api.userViewsApi

    private companion object {
        const val DEVICE_ID_PREFS = "jellyfin_device_identity"
        const val DEVICE_ID_KEY = "device_id"
    }
}
