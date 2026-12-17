package dev.hdytrfli.onigiri.presentation.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hdytrfli.onigiri.models.FindroidBook
import dev.hdytrfli.onigiri.models.FindroidMusicSong
import dev.hdytrfli.onigiri.player.local.music.MusicPlaybackItem
import dev.hdytrfli.onigiri.player.local.music.MusicPlayerManager
import dev.hdytrfli.onigiri.repository.JellyfinRepository
import dev.hdytrfli.onigiri.settings.domain.AppPreferences
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class MusicPlayerViewModel
@Inject
constructor(
    private val manager: MusicPlayerManager,
    private val repository: JellyfinRepository,
    appPreferences: AppPreferences,
) : ViewModel() {
    val state = manager.state

    val artworkType: kotlinx.coroutines.flow.StateFlow<String> =
        appPreferences
            .observe(appPreferences.musicArtworkType)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = appPreferences.getValue(appPreferences.musicArtworkType),
            )

    val swipeArtwork: kotlinx.coroutines.flow.StateFlow<Boolean> =
        appPreferences
            .observe(appPreferences.musicSwipeArtwork)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = appPreferences.getValue(appPreferences.musicSwipeArtwork),
            )

    val preciseSeeking: kotlinx.coroutines.flow.StateFlow<Boolean> =
        appPreferences
            .observe(appPreferences.musicPreciseSeeking)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = appPreferences.getValue(appPreferences.musicPreciseSeeking),
            )

    /** Changes only when the track changes, so the navigation shell does not tick with progress. */
    val current: kotlinx.coroutines.flow.StateFlow<MusicPlaybackItem?> =
        manager.state
            .map { it.current }
            .distinctUntilChanged()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = manager.state.value.current,
            )

    /**
     * Follow the intent to play rather than the transient isPlaying flag. A track change briefly
     * reports isPlaying=false while the next source is prepared, which must not hide the mini
     * player. Pausing or finishing playback still hides it.
     */
    val miniPlayerVisible: kotlinx.coroutines.flow.StateFlow<Boolean> =
        manager.state
            .map { it.current != null && it.playWhenReady && !it.hasEnded }
            .distinctUntilChanged()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue =
                    manager.state.value.let {
                        it.current != null && it.playWhenReady && !it.hasEnded
                    },
            )

    fun togglePlayPause() = manager.togglePlayPause()

    fun setSpeedBoost(active: Boolean) = manager.setSpeedBoost(active)

    fun pause() = manager.pause()

    fun stop() = manager.stop()

    fun previous() = manager.previous()

    fun next() = manager.next()

    fun seekTo(positionMs: Long) = manager.seekTo(positionMs)

    fun toggleShuffle() = manager.toggleShuffle()

    fun cycleRepeatMode() = manager.cycleRepeatMode()

    fun toggleFavorite() = manager.toggleFavorite()

    fun toggleFavoriteItem(itemId: java.util.UUID) = manager.toggleFavorite(itemId)

    fun playSongById(itemId: java.util.UUID) {
        viewModelScope.launch {
            repository.getMusicSong(itemId)?.let { manager.playSongs(listOf(it)) }
        }
    }

    fun playAudiobook(book: FindroidBook) {
        val authors =
            book.people
                .filter { it.type == org.jellyfin.sdk.model.api.PersonKind.AUTHOR }
                .ifEmpty { book.people }
                .joinToString(", ") { it.name }
                .takeIf { it.isNotBlank() }
        val song =
            FindroidMusicSong(
                id = book.id,
                name = book.name,
                albumId = null,
                artistId = null,
                albumName = null,
                artistName = authors,
                artistImage = null,
                indexNumber = 1,
                productionYear = book.productionYear,
                runtimeTicks = book.runtimeTicks,
                favorite = book.favorite,
                images = book.images,
            )
        manager.playSongs(
            songs = listOf(song),
            isAudiobook = true,
            overview = book.overview,
        )
    }

    fun playQueueItem(index: Int) = manager.playQueueItem(index)

    fun jumpToQueueItem(index: Int) = manager.jumpToQueueItem(index)

    fun removeQueueItem(index: Int) = manager.removeQueueItem(index)

    fun moveQueueItem(fromIndex: Int, toIndex: Int) = manager.moveQueueItem(fromIndex, toIndex)

    fun clearError() = manager.clearError()
}
