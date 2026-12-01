package dev.hdytrfli.onigiri.player.local.presentation

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hdytrfli.onigiri.player.core.domain.models.PlayerChapter
import dev.hdytrfli.onigiri.player.core.domain.models.PlayerItem
import dev.hdytrfli.onigiri.player.core.domain.models.Trickplay
import dev.hdytrfli.onigiri.player.local.R
import dev.hdytrfli.onigiri.player.local.domain.PlayerOptionOverrides
import dev.hdytrfli.onigiri.player.local.domain.PlayerOptionsStore
import dev.hdytrfli.onigiri.player.local.domain.PlayerQueueEntry
import dev.hdytrfli.onigiri.player.local.domain.PlayerQueueKind
import dev.hdytrfli.onigiri.player.local.domain.PlaylistManager
import dev.hdytrfli.onigiri.player.local.domain.StreamInfo
import dev.hdytrfli.onigiri.player.local.domain.TrackSelectionStore
import dev.hdytrfli.onigiri.player.local.mpv.MPVPlayer
import dev.hdytrfli.onigiri.repository.JellyfinRepository
import dev.hdytrfli.onigiri.settings.domain.AppPreferences
import java.util.UUID
import javax.inject.Inject
import kotlin.math.ceil
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.SessionInfoDto
import org.jellyfin.sdk.model.api.TranscodeReason
import timber.log.Timber

/** A position this close to the next chapter is treated as already inside that chapter. */
private const val CHAPTER_SEEK_THRESHOLD_MS = 5_000L

@HiltViewModel
class PlayerViewModel
@Inject
constructor(
    private val application: Application,
    private val playlistManager: PlaylistManager,
    private val repository: JellyfinRepository,
    private val appPreferences: AppPreferences,
    private val trackSelectionStore: TrackSelectionStore,
    private val playerOptionsStore: PlayerOptionsStore,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel(), Player.Listener {
    val player: MPVPlayer

    private val _uiState =
        MutableStateFlow(
            UiState(
                currentItemTitle = "",
                currentTrickplay = null,
                currentChapters = emptyList(),
                fileLoaded = false,
            )
        )
    val uiState = _uiState.asStateFlow()

    private val eventsChannel = Channel<PlayerEvents>()
    val eventsChannelFlow = eventsChannel.receiveAsFlow()

    private val _playerOptions =
        MutableStateFlow(
            MpvPlayerOptions(
                videoOutput = appPreferences.getValue(appPreferences.playerMpvVo),
                audioOutput = appPreferences.getValue(appPreferences.playerMpvAo),
                hardwareDecoding = appPreferences.getValue(appPreferences.playerMpvHwdec),
            )
        )

    /** Effective decoder options for the current item: per-item overrides over the app defaults. */
    val playerOptions = _playerOptions.asStateFlow()

    private var playerOptionsItemId: UUID? = null

    private val _streamInfo = MutableStateFlow<StreamInfo?>(null)

    /** How the server is delivering the current stream, for the stats overlay. */
    val streamInfo = _streamInfo.asStateFlow()

    private var streamInfoJob: Job? = null

    data class UiState(
        val currentItemTitle: String,
        val currentTrickplay: Trickplay?,
        val currentChapters: List<PlayerChapter>,
        val fileLoaded: Boolean,
        val currentItemLogo: String? = null,
        val currentItemOverview: String? = null,
        val currentEpisodeName: String? = null,
        val currentItemId: UUID? = null,
        val currentItemIsEpisode: Boolean = false,
        val currentQueue: List<PlayerQueueEntry> = emptyList(),
        val currentQueueItemId: UUID? = null,
        val queueKind: PlayerQueueKind = PlayerQueueKind.NONE,
    )

    private var items: MutableList<PlayerItem> = mutableListOf()

    var playWhenReady = true
    private var currentMediaItemIndex = savedStateHandle["mediaItemIndex"] ?: 0
    private var playbackPosition: Long = savedStateHandle["position"] ?: 0

    var playbackSpeed: Float = 1f

    /** When on, play any subtitle if none matches the preferred subtitle language. */
    var alwaysPlaySubtitles: Boolean = false

    /** Subtitle timing offset in seconds (positive = subtitles appear later). */
    var subtitleDelaySeconds: Float = 0f
        private set

    fun setSubtitleDelay(seconds: Float) {
        subtitleDelaySeconds = seconds
        player.setSubtitleDelay(seconds.toDouble())
        val itemId = currentItemId()
        val scope = currentTrackScope()
        if (itemId != null && scope != null) {
            trackSelectionStore.setSubtitleOffset(scope, itemId, seconds)
        }
    }

    /** Restores the subtitle offset remembered for the current item, if any. */
    private fun applyRememberedSubtitleOffset() {
        val itemId = currentItemId() ?: return
        val scope = currentTrackScope() ?: return
        val offset = trackSelectionStore.getSubtitleOffset(scope, itemId)
        if (offset.isNaN()) return
        subtitleDelaySeconds = offset
        player.setSubtitleDelay(offset.toDouble())
    }

    /** Restores the playback speed remembered for the current item, if any. */
    private fun applyRememberedSpeed() {
        val itemId = currentItemId() ?: return
        val scope = currentTrackScope() ?: return
        val speed = trackSelectionStore.getSpeed(scope, itemId)
        if (speed.isNaN()) return
        playbackSpeed = speed
        player.setPlaybackSpeed(speed)
    }

    /** The item whose remembered track selection was already applied, so it isn't re-applied. */
    private var appliedSelectionItemId: String? = null

    var isInPictureInPictureMode: Boolean = false

    init {
        alwaysPlaySubtitles = appPreferences.getValue(appPreferences.playerAlwaysPlaySubtitles)

        val audioAttributes =
            AudioAttributes.Builder()
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .setUsage(C.USAGE_MEDIA)
                .build()

        val trackSelectionParameters =
            TrackSelectionParameters.Builder()
                .setPreferredAudioLanguage(
                    appPreferences.getValue(appPreferences.preferredAudioLanguage)
                )
                .setPreferredTextLanguage(
                    appPreferences.getValue(appPreferences.preferredSubtitleLanguage)
                )
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .build()

        val subOptions =
            dev.hdytrfli.onigiri.settings.domain.MpvSubtitleOptions.buildOptions(appPreferences)
        player =
            MPVPlayer.Builder(application)
                .setAudioAttributes(audioAttributes, true)
                .setTrackSelectionParameters(trackSelectionParameters)
                .setSeekBackIncrementMs(
                    appPreferences.getValue(appPreferences.playerSeekBackIncStep).toLongOrNull()
                        ?: 5_000L
                )
                .setSeekForwardIncrementMs(
                    appPreferences.getValue(appPreferences.playerSeekForwardIncStep).toLongOrNull()
                        ?: 5_000L
                )
                .setPauseAtEndOfMediaItems(true)
                .setExactSeeking(appPreferences.getValue(appPreferences.playerSeekMode) == "exact")
                .setVideoOutput(appPreferences.getValue(appPreferences.playerMpvVo))
                .setAudioOutput(appPreferences.getValue(appPreferences.playerMpvAo))
                .setHwDec(appPreferences.getValue(appPreferences.playerMpvHwdec))
                .setSubFont(subOptions.getValue("sub-font"))
                .setSubFontSize(subOptions.getValue("sub-font-size"))
                .setSubColor(subOptions.getValue("sub-color"))
                .setSubPos(subOptions.getValue("sub-pos"))
                .setSubMarginY(subOptions.getValue("sub-margin-y"))
                .setSubUseMargins(subOptions.getValue("sub-use-margins"))
                .setSubBorderSize(subOptions.getValue("sub-outline-size"))
                .setSubBorderColor(subOptions.getValue("sub-outline-color"))
                .setSubBackColor(subOptions.getValue("sub-back-color"))
                .setSubBorderStyle(subOptions.getValue("sub-border-style"))
                .setSubAssOverride(subOptions.getValue("sub-ass-override"))
                .setSubShadowOffset(subOptions.getValue("sub-shadow-offset"))
                .build()

        player.configureSubtitlePosition(
            position = subOptions.getValue("sub-pos").toIntOrNull() ?: 100,
            assOverridden = subOptions.getValue("sub-ass-override") != "no",
        )
    }

    private fun defaultPlayerOptions(): MpvPlayerOptions =
        MpvPlayerOptions(
            videoOutput = appPreferences.getValue(appPreferences.playerMpvVo),
            audioOutput = appPreferences.getValue(appPreferences.playerMpvAo),
            hardwareDecoding = appPreferences.getValue(appPreferences.playerMpvHwdec),
        )

    private fun loadPlayerOptions(itemId: UUID) {
        playerOptionsItemId = itemId
        val defaults = defaultPlayerOptions()
        val overrides = playerOptionsStore.get(currentScopeKey(), itemId)
        val effective =
            MpvPlayerOptions(
                videoOutput = overrides?.videoOutput ?: defaults.videoOutput,
                audioOutput = overrides?.audioOutput ?: defaults.audioOutput,
                hardwareDecoding = overrides?.hardwareDecoding ?: defaults.hardwareDecoding,
            )
        _playerOptions.value = effective
        // The player was built with the app defaults. Re-applying the same vo/ao at runtime makes
        // mpv rebuild those outputs, which can drop the freshly restored track selections, so only
        // switch when this item actually has a different override.
        if (effective.videoOutput != defaults.videoOutput) {
            player.setVideoOutputRuntime(effective.videoOutput)
        }
        if (effective.audioOutput != defaults.audioOutput) {
            player.setAudioOutputRuntime(effective.audioOutput)
        }
        if (effective.hardwareDecoding != defaults.hardwareDecoding) {
            player.setHardwareDecodingRuntime(effective.hardwareDecoding)
        }
    }

    /**
     * Changes a decoder option for the current item and remembers it for the next time the item
     * plays. The app-wide options in Settings stay the defaults for other items.
     */
    fun setPlayerOption(kind: PlayerOptionKind, value: String) {
        val current = _playerOptions.value
        val updated =
            when (kind) {
                PlayerOptionKind.VIDEO_OUTPUT -> current.copy(videoOutput = value)
                PlayerOptionKind.AUDIO_OUTPUT -> current.copy(audioOutput = value)
                PlayerOptionKind.HARDWARE_DECODING -> current.copy(hardwareDecoding = value)
            }
        _playerOptions.value = updated

        when (kind) {
            PlayerOptionKind.VIDEO_OUTPUT -> player.setVideoOutputRuntime(value)
            PlayerOptionKind.AUDIO_OUTPUT -> player.setAudioOutputRuntime(value)
            PlayerOptionKind.HARDWARE_DECODING -> player.setHardwareDecodingRuntime(value)
        }

        // Use the item that is actually playing, so the choice is stored for it even when the
        // queue moved on since the player was created.
        val itemId = currentItemId() ?: playerOptionsItemId ?: return
        // Store the effective values, so reopening the item restores exactly what was chosen.
        playerOptionsStore.set(
            currentScopeKey(),
            itemId,
            PlayerOptionOverrides(
                videoOutput = updated.videoOutput,
                audioOutput = updated.audioOutput,
                hardwareDecoding = updated.hardwareDecoding,
            ),
        )
    }

    private fun currentScopeKey(): String = currentTrackScope() ?: "default"

    fun initializePlayer(
        itemId: UUID,
        itemKind: String,
        startFromBeginning: Boolean,
        shuffle: Boolean = false,
    ) {
        player.addListener(this)
        loadPlayerOptions(itemId)

        // A different item is about to play: drop the previous item's episode list so the episodes
        // sheet can't show stale data (e.g. when replacing the media via PiP).
        _uiState.update {
            it.copy(
                currentQueue = emptyList(),
                currentQueueItemId = null,
                queueKind = PlayerQueueKind.NONE,
                currentItemIsEpisode = false,
            )
        }

        viewModelScope.launch {
            val startItem =
                try {
                    playlistManager.getInitialItem(
                        itemId = itemId,
                        itemKind = BaseItemKind.fromName(itemKind),
                        mediaSourceIndex = null,
                        startFromBeginning = startFromBeginning,
                        shuffle = shuffle,
                    )
                } catch (e: Exception) {
                    Timber.e(e)
                    Toast.makeText(application, e.localizedMessage, Toast.LENGTH_LONG).show()
                    null
                }

            if (startItem == null) {
                Timber.e("No start item, stopping player initialization")
                return@launch
            }

            items = listOfNotNull(startItem).toMutableList()
            currentMediaItemIndex = items.indexOf(startItem)

            val mediaItems = mutableListOf<MediaItem>()
            try {
                for (item in items) {
                    mediaItems.add(item.toMediaItem())
                }
            } catch (e: Exception) {
                Timber.e(e)
            }

            val startPosition =
                if (playbackPosition == 0L) {
                    items.getOrNull(currentMediaItemIndex)?.playbackPosition ?: C.TIME_UNSET
                } else {
                    playbackPosition
                }

            player.setMediaItems(mediaItems, 0, startPosition)
            player.prepare()
            player.play()
        }
    }

    private fun PlayerItem.toMediaItem(): MediaItem {
        val streamUrl = mediaSourceUri
        val mediaSubtitles = externalSubtitles.map { externalSubtitle ->
            MediaItem.SubtitleConfiguration.Builder(externalSubtitle.uri)
                .setLabel(
                    externalSubtitle.title.ifBlank { application.getString(R.string.external) }
                )
                .setMimeType(externalSubtitle.mimeType)
                .setLanguage(externalSubtitle.language)
                .build()
        }

        Timber.d("Stream url: $streamUrl")
        val mediaItem =
            MediaItem.Builder()
                .setMediaId(itemId.toString())
                .setUri(streamUrl)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(name).build())
                .setSubtitleConfigurations(mediaSubtitles)
                .build()

        return mediaItem
    }

    @OptIn(DelicateCoroutinesApi::class)
    private fun releasePlayer() {
        val mediaId = player.currentMediaItem?.mediaId
        val position = player.currentPosition
        val duration = player.duration
        GlobalScope.launch {
            delay(200L)
            try {
                if (mediaId != null && duration != C.TIME_UNSET) {
                    Timber.d("Sending playback stop")
                    repository.postPlaybackStop(
                        UUID.fromString(mediaId),
                        position.times(10000),
                        position.div(duration.toFloat()).times(100).toInt(),
                    )
                }
            } catch (e: Exception) {
                Timber.e(e)
            }
        }

        _uiState.update { it.copy(currentTrickplay = null) }
        playWhenReady = false
        playbackPosition = 0L
        currentMediaItemIndex = 0
        player.removeListener(this)
        player.release()
    }

    /**
     * Refreshes the server's view of our session for the stats overlay. It changes rarely, so this
     * runs on a slow timer while the overlay is open, and a failure keeps the previous reading.
     */
    fun refreshStreamInfo() {
        if (streamInfoJob?.isActive == true) return

        streamInfoJob = viewModelScope.launch {
            _streamInfo.value =
                runCatching { repository.getPlaybackSession() }.getOrNull()?.toStreamInfo()
        }
    }

    /** Reads the session the way Jellyfin Web's own stats panel reads it. */
    private fun SessionInfoDto.toStreamInfo(): StreamInfo {
        val transcode = transcodingInfo

        return StreamInfo(
            playMethod =
                when {
                    transcode == null -> StreamInfo.PlayMethod.DIRECT_PLAY
                    (transcode.isVideoDirect || transcode.videoCodec == null) &&
                        transcode.isAudioDirect -> StreamInfo.PlayMethod.REMUX
                    transcode.isVideoDirect -> StreamInfo.PlayMethod.DIRECT_STREAM
                    else -> StreamInfo.PlayMethod.TRANSCODE
                },
            videoCodec = transcode?.videoCodec,
            audioCodec = transcode?.audioCodec,
            videoIsDirect = transcode?.isVideoDirect == true,
            audioIsDirect = transcode?.isAudioDirect == true,
            bitrate = transcode?.bitrate,
            audioChannels = transcode?.audioChannels,
            framerate = transcode?.framerate,
            reasons = transcode?.transcodeReasons.orEmpty().map { it.toDisplayName() },
        )
    }

    /** `VIDEO_CODEC_NOT_SUPPORTED` reads as "Video codec not supported". */
    private fun TranscodeReason.toDisplayName(): String =
        name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercaseChar() }

    fun updatePlaybackProgress() {
        Timber.d("Updating playback progress")
        viewModelScope.launch(Dispatchers.Main) {
            savedStateHandle["position"] = player.currentPosition
            if (player.currentMediaItem != null && player.currentMediaItem!!.mediaId.isNotEmpty()) {
                val itemId = UUID.fromString(player.currentMediaItem!!.mediaId)
                try {
                    repository.postPlaybackProgress(
                        itemId,
                        player.currentPosition.times(10000),
                        !player.isPlaying,
                    )
                } catch (e: Exception) {
                    Timber.e(e)
                }
            }
        }
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        Timber.d("Playing MediaItem: ${mediaItem?.mediaId}")
        appliedSelectionItemId = null
        subtitleDelaySeconds = 0f
        player.setSubtitleDelay(0.0)
        applyRememberedSubtitleOffset()
        applyRememberedSpeed()
        savedStateHandle["mediaItemIndex"] = player.currentMediaItemIndex
        viewModelScope.launch {
            try {
                items
                    .first { it.itemId.toString() == player.currentMediaItem?.mediaId }
                    .let { item ->
                        val itemTitle =
                            if (item.parentIndexNumber != null && item.indexNumber != null) {
                                if (item.indexNumberEnd == null) {
                                    "S${item.parentIndexNumber}:E${item.indexNumber} - ${item.name}"
                                } else {
                                    "S${item.parentIndexNumber}:E${item.indexNumber}-${item.indexNumberEnd} - ${item.name}"
                                }
                            } else {
                                item.name
                            }
                        val episodeName =
                            if (item.parentIndexNumber != null && item.indexNumber != null) {
                                application.getString(
                                    R.string.episode_name,
                                    item.indexNumber,
                                    item.name,
                                )
                            } else {
                                null
                            }
                        _uiState.update {
                            it.copy(
                                currentItemTitle = itemTitle,
                                currentItemLogo = item.logoUri,
                                currentItemOverview = item.overview,
                                currentEpisodeName = episodeName,
                                currentItemId = item.itemId,
                                currentItemIsEpisode = item.parentIndexNumber != null,
                                // The content sheet lists whatever is playing: the season, the
                                // parts of a multi-part video, or a collection's items.
                                currentQueue = playlistManager.getQueueEntries(),
                                currentQueueItemId = item.itemId,
                                queueKind = playlistManager.getQueueKind(),
                                currentChapters = item.chapters,
                                fileLoaded = false,
                            )
                        }

                        repository.postPlaybackStart(item.itemId)

                        if (appPreferences.getValue(appPreferences.playerTrickplay)) {
                            getTrickplay(item)
                        }

                        playlistManager.setCurrentMediaItemIndex(item.itemId)

                        val previousItem = playlistManager.getPreviousPlayerItem()
                        if (previousItem != null) {
                            items.add(player.currentMediaItemIndex, previousItem)
                            player.addMediaItem(
                                player.currentMediaItemIndex,
                                previousItem.toMediaItem(),
                            )
                        }

                        val nextItem = playlistManager.getNextPlayerItem()
                        if (nextItem != null) {
                            items.add(player.currentMediaItemIndex + 1, nextItem)
                            player.addMediaItem(
                                player.currentMediaItemIndex + 1,
                                nextItem.toMediaItem(),
                            )
                        }

                        Timber.tag("PlayerItems").d(items.map { it.indexNumber }.toString())
                    }
            } catch (e: Exception) {
                Timber.e(e)
            }
        }
    }

    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        // Report playback stopped for current item and transition to the next one
        if (
            !playWhenReady &&
                reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM &&
                player.playbackState == Player.STATE_READY
        ) {
            viewModelScope.launch {
                val mediaId = player.currentMediaItem?.mediaId
                val position = player.currentPosition
                val duration = player.duration
                try {
                    repository.postPlaybackStop(
                        UUID.fromString(mediaId),
                        position.times(10000),
                        position.div(duration.toFloat()).times(100).toInt(),
                    )
                } catch (e: Exception) {
                    Timber.e(e)
                }
                player.seekToNextMediaItem()
                player.play()
            }
        }
    }

    override fun onTracksChanged(tracks: Tracks) {
        applyRememberedTrackSelection(tracks)
        autoSelectSubtitles(tracks)
        updateSubtitleStylePosition(tracks)
        // Some subtitle tracks reset the delay when they load, so restore the remembered offset.
        applyRememberedSubtitleOffset()
    }

    /**
     * Tells the player whether the selected subtitle is ASS/SSA, so the position setting can leave
     * script-styled subtitles untouched unless the user overrides their style.
     */
    private fun updateSubtitleStylePosition(tracks: Tracks) {
        val selectedText =
            tracks.groups.firstOrNull { group ->
                group.type == C.TRACK_TYPE_TEXT && group.isSelected
            }
        val format =
            selectedText?.mediaTrackGroup?.let { group ->
                runCatching { group.getFormat(0) }.getOrNull()
            }
        val isAss =
            format?.sampleMimeType == MimeTypes.TEXT_SSA ||
                format?.codecs?.contains("ass", ignoreCase = true) == true
        player.setSubtitleTrackIsAss(isAss)
    }

    /**
     * When "always play subtitles" is on, selects the first available subtitle if none is selected
     * and the user has no remembered choice for this item.
     */
    private fun autoSelectSubtitles(tracks: Tracks) {
        if (!alwaysPlaySubtitles) return
        val itemId = currentItemId()
        val scope = currentTrackScope()
        if (
            itemId != null &&
                scope != null &&
                trackSelectionStore.getText(scope, itemId) != TrackSelectionStore.UNSET
        ) {
            return
        }
        val hasSelectedText =
            tracks.groups.any { group -> group.type == C.TRACK_TYPE_TEXT && group.isSelected }
        if (hasSelectedText) return
        val textGroup =
            tracks.groups.firstOrNull { group ->
                group.type == C.TRACK_TYPE_TEXT && group.isSupported
            }
        if (textGroup != null) {
            player.trackSelectionParameters =
                player.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .setOverrideForType(TrackSelectionOverride(textGroup.mediaTrackGroup, 0))
                    .build()
        }
    }

    /**
     * Restores the audio/subtitle track the user chose for this item the last time it was played,
     * once per item. An explicit choice wins over the preferred-language defaults.
     */
    private fun applyRememberedTrackSelection(tracks: Tracks) {
        val itemId = currentItemId() ?: return
        if (appliedSelectionItemId == itemId.toString()) return
        val scope = currentTrackScope() ?: return

        val storedAudio = trackSelectionStore.getAudio(scope, itemId)
        val storedText = trackSelectionStore.getText(scope, itemId)
        if (storedAudio == TrackSelectionStore.UNSET && storedText == TrackSelectionStore.UNSET) {
            appliedSelectionItemId = itemId.toString()
            return
        }

        val parameters = player.trackSelectionParameters.buildUpon()

        var allApplied = true
        if (storedAudio != TrackSelectionStore.UNSET) {
            allApplied =
                applyTrackSelection(parameters, tracks, C.TRACK_TYPE_AUDIO, storedAudio) &&
                    allApplied
        }
        if (storedText != TrackSelectionStore.UNSET) {
            allApplied =
                applyTrackSelection(parameters, tracks, C.TRACK_TYPE_TEXT, storedText) && allApplied
        }

        player.trackSelectionParameters = parameters.build()
        // The first tracks-changed event can arrive before every track is reported. Only mark the
        // item as restored once the stored choices were actually found, so a later event retries.
        if (allApplied) appliedSelectionItemId = itemId.toString()
    }

    /**
     * Applies [index] (or [TrackSelectionStore.DISABLED]) for [trackType] to [parameters]. Returns
     * false when the stored track is not in [tracks] yet, so the caller can retry later.
     */
    private fun applyTrackSelection(
        parameters: TrackSelectionParameters.Builder,
        tracks: Tracks,
        trackType: @C.TrackType Int,
        index: Int,
    ): Boolean {
        if (index == TrackSelectionStore.DISABLED) {
            parameters.clearOverridesOfType(trackType).setTrackTypeDisabled(trackType, true)
            return true
        }
        val group =
            tracks.groups.filter { it.type == trackType && it.isSupported }.getOrNull(index)
                ?: return false
        parameters
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0))
            .setTrackTypeDisabled(trackType, false)
        return true
    }

    private fun currentItemId(): UUID? =
        player.currentMediaItem?.mediaId?.let { runCatching { UUID.fromString(it) }.getOrNull() }

    /**
     * Identity of the active server + user, used to scope the remembered track choices so they are
     * dropped when either changes.
     */
    private fun currentTrackScope(): String? {
        val serverId = appPreferences.getValue(appPreferences.currentServer) ?: return null
        val userId = runCatching { repository.getUserId() }.getOrNull() ?: return null
        return "$serverId:$userId"
    }

    override fun onPlaybackStateChanged(state: Int) {
        var stateString = "UNKNOWN_STATE             -"
        when (state) {
            Player.STATE_IDLE -> {
                stateString = "Player.STATE_IDLE      -"
            }
            Player.STATE_BUFFERING -> {
                stateString = "Player.STATE_BUFFERING -"
            }
            Player.STATE_READY -> {
                stateString = "Player.STATE_READY     -"
                _uiState.update { it.copy(fileLoaded = true) }
            }
            Player.STATE_ENDED -> {
                stateString = "Player.STATE_ENDED     -"
                eventsChannel.trySend(PlayerEvents.NavigateBack)
            }
        }
        Timber.d("Changed player state to $stateString")
    }

    override fun onCleared() {
        super.onCleared()
        Timber.d("Clearing Player ViewModel")
        releasePlayer()
    }

    fun switchToTrack(trackType: @C.TrackType Int, index: Int) {
        // Remember the choice for this item so it is restored the next time it plays.
        val scope = currentTrackScope()
        val itemId = currentItemId()
        if (scope != null && itemId != null) {
            when (trackType) {
                C.TRACK_TYPE_AUDIO -> trackSelectionStore.setAudio(scope, itemId, index)
                C.TRACK_TYPE_TEXT -> trackSelectionStore.setText(scope, itemId, index)
            }
        }
        // Index -1 equals disable track
        if (index == -1) {
            player.trackSelectionParameters =
                player.trackSelectionParameters
                    .buildUpon()
                    .clearOverridesOfType(trackType)
                    .setTrackTypeDisabled(trackType, true)
                    .build()
        } else {
            player.trackSelectionParameters =
                player.trackSelectionParameters
                    .buildUpon()
                    .setOverrideForType(
                        TrackSelectionOverride(
                            player.currentTracks.groups
                                .filter { it.type == trackType && it.isSupported }[index]
                                .mediaTrackGroup,
                            0,
                        )
                    )
                    .setTrackTypeDisabled(trackType, false)
                    .build()
        }
    }

    fun selectSpeed(speed: Float) {
        player.setPlaybackSpeed(speed)
        playbackSpeed = speed
        val scope = currentTrackScope() ?: return
        val itemId = currentItemId() ?: return
        trackSelectionStore.setSpeed(scope, itemId, speed)
    }

    fun selectEpisode(itemId: UUID) {
        val existingIndex = items.indexOfFirst { it.itemId == itemId }
        if (existingIndex >= 0) {
            player.seekTo(existingIndex, C.TIME_UNSET)
            return
        }

        // The playlist is built lazily (current item plus its neighbours only), so resolve the
        // requested episode on demand and insert it in season order before seeking to it.
        viewModelScope.launch {
            val playerItem = playlistManager.getPlayerItem(itemId) ?: return@launch
            val targetOrder = playlistManager.getItemIndex(itemId)

            var insertIndex = items.size
            for (i in items.indices) {
                if (playlistManager.getItemIndex(items[i].itemId) > targetOrder) {
                    insertIndex = i
                    break
                }
            }

            items.add(insertIndex, playerItem)
            player.addMediaItem(insertIndex, playerItem.toMediaItem())
            player.seekTo(insertIndex, C.TIME_UNSET)
        }
    }

    private suspend fun getTrickplay(item: PlayerItem) {
        val trickplayInfo = item.trickplayInfo ?: return
        Timber.d("Trickplay Resolution: ${trickplayInfo.width}")

        withContext(Dispatchers.Default) {
            val maxIndex =
                ceil(
                        trickplayInfo.thumbnailCount
                            .toDouble()
                            .div(trickplayInfo.tileWidth * trickplayInfo.tileHeight)
                    )
                    .toInt()
            val bitmaps = mutableListOf<Bitmap>()

            for (i in 0..maxIndex) {
                repository.getTrickplayData(item.itemId, trickplayInfo.width, i)?.let { byteArray ->
                    val fullBitmap = BitmapFactory.decodeByteArray(byteArray, 0, byteArray.size)
                    for (offsetY in
                        0..<trickplayInfo.height * trickplayInfo.tileHeight step
                            trickplayInfo.height) {
                        for (offsetX in
                            0..<trickplayInfo.width * trickplayInfo.tileWidth step
                                trickplayInfo.width) {
                            val bitmap =
                                Bitmap.createBitmap(
                                    fullBitmap,
                                    offsetX,
                                    offsetY,
                                    trickplayInfo.width,
                                    trickplayInfo.height,
                                )
                            bitmaps.add(bitmap)
                        }
                    }
                }
            }
            _uiState.update {
                it.copy(currentTrickplay = Trickplay(trickplayInfo.interval, bitmaps))
            }
        }
    }

    /**
     * Get chapters of current item
     *
     * @return list of [PlayerChapter]
     */
    private fun getChapters(): List<PlayerChapter> {
        return uiState.value.currentChapters
    }

    /**
     * Get the index of the current chapter
     *
     * @return the index of the current chapter
     */
    private fun getCurrentChapterIndex(): Int? {
        val chapters = getChapters()
        // If the player lands a little before a chapter mark, treat it as already being in that
        // chapter. This makes repeated next/previous presses advance instead of targeting the same
        // mark again.
        val position = player.currentPosition + CHAPTER_SEEK_THRESHOLD_MS
        for (i in chapters.indices.reversed()) {
            if (chapters[i].startPosition <= position) {
                return i
            }
        }

        return null
    }

    /**
     * Get the index of the next chapter
     *
     * @return the index of the next chapter
     */
    private fun getNextChapterIndex(): Int? {
        val chapters = getChapters()
        val currentChapterIndex = getCurrentChapterIndex() ?: return null

        return minOf(chapters.size - 1, currentChapterIndex + 1)
    }

    /**
     * Get the index of the previous chapter. Only use this for seeking as it will return the
     * current chapter when player position is more than 5 seconds past the start of the chapter
     *
     * @return the index of the previous chapter
     */
    private fun getPreviousChapterIndex(): Int? {
        val chapters = getChapters()
        val currentChapterIndex = getCurrentChapterIndex() ?: return null

        // Return current chapter when more than 5 seconds past chapter start
        if (player.currentPosition > chapters[currentChapterIndex].startPosition + 5000L) {
            return currentChapterIndex
        }

        return maxOf(0, currentChapterIndex - 1)
    }

    fun isLastChapter(): Boolean =
        getChapters().let { chapters -> getCurrentChapterIndex() == chapters.size - 1 }

    /**
     * Seek to chapter
     *
     * @param [chapterIndex] the index of the chapter to seek to
     * @return the [PlayerChapter] which has been sought to
     */
    private fun seekToChapter(chapterIndex: Int): PlayerChapter? {
        return getChapters().getOrNull(chapterIndex)?.also { chapter ->
            player.seekToChapter(chapter.startPosition)
        }
    }

    /**
     * Seek to the next chapter
     *
     * @return the [PlayerChapter] which has been sought to
     */
    fun seekToNextChapter(): PlayerChapter? {
        return getNextChapterIndex()?.let { seekToChapter(it) }
    }

    /**
     * Seek to the previous chapter Will seek to start of current chapter if player position is more
     * than 5 seconds past start of chapter
     *
     * @return the [PlayerChapter] which has been sought to
     */
    fun seekToPreviousChapter(): PlayerChapter? {
        return getPreviousChapterIndex()?.let { seekToChapter(it) }
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        super.onIsPlayingChanged(isPlaying)
        eventsChannel.trySend(PlayerEvents.IsPlayingChanged(isPlaying))
    }
}

/** The decoder options shown in the player sheet's Player tab. */
data class MpvPlayerOptions(
    val videoOutput: String,
    val audioOutput: String,
    val hardwareDecoding: String,
)

enum class PlayerOptionKind {
    VIDEO_OUTPUT,
    AUDIO_OUTPUT,
    HARDWARE_DECODING,
}

sealed interface PlayerEvents {
    data object NavigateBack : PlayerEvents

    data class IsPlayingChanged(val isPlaying: Boolean) : PlayerEvents
}
