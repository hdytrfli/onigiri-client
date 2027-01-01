package dev.hdytrfli.onigiri.player.local.mpv

import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.TextureView
import androidx.core.content.getSystemService
import androidx.media3.common.AdPlaybackState
import androidx.media3.common.AudioAttributes
import androidx.media3.common.BasePlayer
import androidx.media3.common.C
import androidx.media3.common.DeviceInfo
import androidx.media3.common.FlagSet
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Player.Commands
import androidx.media3.common.Timeline
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.audio.AudioFocusRequestCompat
import androidx.media3.common.audio.AudioManagerCompat
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.Clock
import androidx.media3.common.util.ListenerSet
import androidx.media3.common.util.Size
import androidx.media3.common.util.Util
import dev.hdytrfli.onigiri.settings.domain.MpvSubtitleOptions
import dev.hdytrfli.onigiri.settings.domain.SubtitleFonts
import `is`.xyz.mpv.MPVLib
import `is`.xyz.mpv.MPVLib.MpvEvent
import `is`.xyz.mpv.MPVLib.MpvFormat
import `is`.xyz.mpv.MPVNode
import java.io.File
import java.io.IOException
import java.util.concurrent.CopyOnWriteArraySet
import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import timber.log.Timber

/**
 * Audio follows the video rather than the other way round. In mpv's default "audio" mode the video
 * is re-timed against the audio clock and frames are dropped whenever that clock moves - most
 * visibly when a speed boost drops back to normal and the scaletempo2 filter leaves the audio
 * chain. display-resample bends the audio to the video instead, so the transition costs no frames.
 */
private const val VIDEO_SYNC = "display-resample"

/** How far dynamic zoom goes: 1.585 in mpv's log2 scale is three times the fitted size. */
private const val DYNAMIC_ZOOM_MAX = 1.585

/** mpv's neutral subtitle position: ASS subtitles render exactly as their script says. */
private const val ASS_NEUTRAL_SUB_POS = 100

/** Zooming out below the fit is allowed, as far as half size. */
private const val DYNAMIC_ZOOM_MIN = -1.0

/** Finger movement is amplified a little, which is what makes the pinch feel responsive. */
private const val DYNAMIC_ZOOM_GAIN = 1.2

/** The hair of a relative seek used to walk one keyframe; the demuxer snaps it to the boundary. */
private const val KEYFRAME_JUMP_SECONDS = "0.001"

/**
 * How far back a backward step reaches. Playback moves on between a landing and the next seek
 * command, so a one-frame target would snap to the keyframe it started from again.
 */
private const val KEYFRAME_BACK_STEP_SECONDS = "0.3"

/** How close the position has to be to a keyframe to count as sitting on it. */
private const val KEYFRAME_LANDING_TOLERANCE_MS = 40L

/** How many keyframe presses can pile up while the previous step is still landing. */
private const val KEYFRAME_STEP_QUEUE_LIMIT = 3

class MPVPlayer(
    context: Context,
    private val audioAttributes: AudioAttributes = AudioAttributes.DEFAULT,
    private val handleAudioFocus: Boolean = true,
    private var trackSelectionParameters: TrackSelectionParameters =
        TrackSelectionParameters.DEFAULT,
    private val seekBackIncrement: Long = C.DEFAULT_SEEK_BACK_INCREMENT_MS,
    private val seekForwardIncrement: Long = C.DEFAULT_SEEK_FORWARD_INCREMENT_MS,
    private val pauseAtEndOfMediaItems: Boolean = false,
    private val exactSeeking: Boolean = true,
    videoOutput: String = "gpu-next",
    audioOutput: String = "aaudio",
    hwDec: String = "mediacodec",
    private val subFont: String = "sans-serif",
    private val subFontSize: String = "28",
    private val subColor: String = "#FFFFFFFF",
    private val subPos: String = "100",
    private val subMarginY: String = "34",
    private val subUseMargins: String = "yes",
    private val subBorderSize: String = "0",
    private val subBorderColor: String = "#FF000000",
    private val subBackColor: String = "#FF000000",
    private val subBorderStyle: String = "background-box",
    private val subAssOverride: String = "scale",
    private val subShadowOffset: String = "0",
) : BasePlayer(), MPVLib.EventObserver, AudioManager.OnAudioFocusChangeListener {
    private val audioManager: AudioManager by lazy { context.getSystemService()!! }
    private var audioFocusCallback: () -> Unit = {}
    private lateinit var audioFocusRequest: AudioFocusRequestCompat
    private val handler: Handler = Handler(context.mainLooper)

    /** Free zoom, in mpv's log2 scale; 0 is the fitted size. */
    private var dynamicZoom = 0.0

    private constructor(
        builder: Builder
    ) : this(
        context = builder.context,
        audioAttributes = builder.audioAttributes,
        handleAudioFocus = builder.handleAudioFocus,
        trackSelectionParameters = builder.trackSelectionParameters,
        seekBackIncrement = builder.seekBackIncrementMs,
        seekForwardIncrement = builder.seekForwardIncrementMs,
        pauseAtEndOfMediaItems = builder.pauseAtEndOfMediaItems,
        exactSeeking = builder.exactSeeking,
        videoOutput = builder.videoOutput,
        audioOutput = builder.audioOutput,
        hwDec = builder.hwDec,
        subFont = builder.subFont,
        subFontSize = builder.subFontSize,
        subColor = builder.subColor,
        subPos = builder.subPos,
        subMarginY = builder.subMarginY,
        subUseMargins = builder.subUseMargins,
        subBorderSize = builder.subBorderSize,
        subBorderColor = builder.subBorderColor,
        subBackColor = builder.subBackColor,
        subBorderStyle = builder.subBorderStyle,
        subAssOverride = builder.subAssOverride,
        subShadowOffset = builder.subShadowOffset,
    )

    class Builder(val context: Context) {
        var audioAttributes: AudioAttributes = AudioAttributes.DEFAULT
            private set

        var handleAudioFocus: Boolean = true
            private set

        var trackSelectionParameters: TrackSelectionParameters = TrackSelectionParameters.DEFAULT
            private set

        var seekBackIncrementMs: Long = C.DEFAULT_SEEK_BACK_INCREMENT_MS
            private set

        var seekForwardIncrementMs: Long = C.DEFAULT_SEEK_FORWARD_INCREMENT_MS
            private set

        var pauseAtEndOfMediaItems: Boolean = false
            private set

        var exactSeeking: Boolean = true
            private set

        var videoOutput: String = "gpu-next"
            private set

        var audioOutput: String = "aaudio"
            private set

        var hwDec: String = "mediacodec"
            private set

        var subFont: String = "sans-serif"
        var subFontSize: String = "28"
            private set

        var subColor: String = "#FFFFFFFF"
            private set

        var subPos: String = "100"
            private set

        var subMarginY: String = "34"
            private set

        var subUseMargins: String = "yes"
            private set

        var subBorderSize: String = "0"
            private set

        var subBorderColor: String = "#FF000000"
            private set

        var subBackColor: String = "#FF000000"
            private set

        var subBorderStyle: String = "background-box"
            private set

        var subAssOverride: String = "scale"
            private set

        var subShadowOffset: String = "0"
            private set

        fun setAudioAttributes(audioAttributes: AudioAttributes, handleAudioFocus: Boolean) =
            apply {
                this.audioAttributes = audioAttributes
                this.handleAudioFocus = handleAudioFocus
            }

        fun setTrackSelectionParameters(trackSelectionParameters: TrackSelectionParameters) =
            apply {
                this.trackSelectionParameters = trackSelectionParameters
            }

        fun setSeekBackIncrementMs(seekBackIncrementMs: Long) = apply {
            this.seekBackIncrementMs = seekBackIncrementMs
        }

        fun setSeekForwardIncrementMs(seekForwardIncrementMs: Long) = apply {
            this.seekForwardIncrementMs = seekForwardIncrementMs
        }

        fun setPauseAtEndOfMediaItems(pauseAtEndOfMediaItems: Boolean) = apply {
            this.pauseAtEndOfMediaItems = pauseAtEndOfMediaItems
        }

        fun setExactSeeking(exactSeeking: Boolean) = apply { this.exactSeeking = exactSeeking }

        fun setVideoOutput(videoOutput: String) = apply { this.videoOutput = videoOutput }

        fun setAudioOutput(audioOutput: String) = apply { this.audioOutput = audioOutput }

        fun setHwDec(hwDec: String) = apply { this.hwDec = hwDec }

        fun setSubFont(subFont: String) = apply { this.subFont = subFont }

        fun setSubFontSize(subFontSize: String) = apply { this.subFontSize = subFontSize }

        fun setSubColor(subColor: String) = apply { this.subColor = subColor }

        fun setSubPos(subPos: String) = apply { this.subPos = subPos }

        fun setSubMarginY(subMarginY: String) = apply { this.subMarginY = subMarginY }

        fun setSubUseMargins(subUseMargins: String) = apply { this.subUseMargins = subUseMargins }

        fun setSubBorderSize(subBorderSize: String) = apply { this.subBorderSize = subBorderSize }

        fun setSubBorderColor(subBorderColor: String) = apply {
            this.subBorderColor = subBorderColor
        }

        fun setSubBackColor(subBackColor: String) = apply { this.subBackColor = subBackColor }

        fun setSubBorderStyle(subBorderStyle: String) = apply {
            this.subBorderStyle = subBorderStyle
        }

        fun setSubAssOverride(subAssOverride: String) = apply {
            this.subAssOverride = subAssOverride
        }

        fun setSubShadowOffset(subShadowOffset: String) = apply {
            this.subShadowOffset = subShadowOffset
        }

        fun build() = MPVPlayer(this)
    }

    init {
        val configDir = SubtitleFonts.configDir(context)
        val cacheDir = File(context.cacheDir, "mpv")

        setupDirectories(context, configDir, cacheDir)

        // mpv-android's MPVLib is a process-wide singleton: create() installs the app context and
        // the options below are set on the shared instance before init() starts it.
        MPVLib.create(context)

        // General
        MPVLib.setOptionString("config", "yes")
        MPVLib.setOptionString("config-dir", configDir.path)
        for (opt in arrayOf("gpu-shader-cache-dir", "icc-cache-dir")) MPVLib.setOptionString(
            opt,
            cacheDir.path,
        )
        MPVLib.setOptionString("profile", "fast")
        MPVLib.setOptionString("vo", videoOutput)
        MPVLib.setOptionString("ao", audioOutput)
        MPVLib.setOptionString("gpu-context", "android")
        MPVLib.setOptionString("opengl-es", "yes")

        // Dynamic zoom pans from the centre unless told otherwise.
        MPVLib.setOptionString("video-align-x", "0")
        MPVLib.setOptionString("video-align-y", "0")

        MPVLib.setOptionString("video-sync", VIDEO_SYNC)

        // Hardware video decoding
        MPVLib.setOptionString("hwdec", hwDec)
        MPVLib.setOptionString("hwdec-codecs", "h264,hevc,mpeg4,mpeg2video,vp8,vp9,av1")

        // Audio
        // mpv reads its audio clock as "position minus speed times the audio output delay", so that
        // delay is exactly how much A/V error it invents for itself whenever the playback speed
        // changes - and it answers an invented error by dropping frames. Half the 200 ms default;
        // the demuxer cache is deep enough that the audio decoder never runs dry for it.
        MPVLib.setOptionString("audio-buffer", "0.1")

        // TLS
        MPVLib.setOptionString("tls-verify", "no")

        // Cache
        MPVLib.setOptionString("cache", "yes")
        MPVLib.setOptionString("cache-pause-initial", "yes")
        MPVLib.setOptionString("demuxer-max-bytes", "64MiB")
        MPVLib.setOptionString("demuxer-max-back-bytes", "32MiB")

        // Subs
        MPVLib.setOptionString("sub-scale-with-window", "yes")
        // Only set when a font is chosen: mpv's own default goes through the sans-serif alias.
        if (subFont.isNotBlank()) MPVLib.setOptionString("sub-font", subFont)
        MPVLib.setOptionString("sub-font-size", subFontSize)
        MPVLib.setOptionString("sub-color", subColor)
        MPVLib.setOptionString("sub-pos", subPos)
        // Plain text subtitles are anchored by the top edge in the upper half of the position
        // range, see MpvSubtitleOptions.alignY.
        MPVLib.setOptionString(
            "sub-align-y",
            MpvSubtitleOptions.alignY(subPos.toIntOrNull() ?: 100),
        )
        MPVLib.setOptionString("sub-margin-y", subMarginY)
        MPVLib.setOptionString("sub-use-margins", subUseMargins)
        MPVLib.setOptionString("sub-ass-force-margins", subUseMargins)
        MPVLib.setOptionString("sub-outline-size", subBorderSize)
        MPVLib.setOptionString("sub-outline-color", subBorderColor)
        MPVLib.setOptionString("sub-back-color", subBackColor)
        MPVLib.setOptionString("sub-border-style", subBorderStyle)
        MPVLib.setOptionString("sub-ass-override", subAssOverride)
        MPVLib.setOptionString("sub-shadow-offset", subShadowOffset)

        // Language
        // Split on "-" and use last part because media3 does some weird mapping
        // See
        // https://github.com/androidx/media/blob/1.4.0/libraries/common/src/main/java/androidx/media3/common/util/Util.java#L3742
        trackSelectionParameters.preferredAudioLanguages.firstOrNull()?.let {
            MPVLib.setOptionString("alang", it.split("-").last())
        }
        // A preferred subtitle language means subtitles should play in that language. With no
        // preference (the "None" option) mpv keeps its default and shows no subtitles.
        trackSelectionParameters.preferredTextLanguages.firstOrNull()?.let {
            MPVLib.setOptionString("slang", it.split("-").last())
            MPVLib.setOptionString("sub-auto", "all")
            MPVLib.setOptionString("sid", "auto")
        }

        // Other options
        MPVLib.setOptionString("force-window", "no")
        MPVLib.setOptionString("keep-open", "always")
        MPVLib.setOptionString("save-position-on-quit", "no")
        MPVLib.setOptionString("ytdl", "no")
        MPVLib.setOptionString("audio-set-media-role", "yes")

        MPVLib.init()

        MPVLib.addObserver(this)

        // Observe properties
        data class Property(val name: String, val format: Int)
        arrayOf(
                Property("track-list", MpvFormat.MPV_FORMAT_STRING),
                Property("paused-for-cache", MpvFormat.MPV_FORMAT_FLAG),
                Property("eof-reached", MpvFormat.MPV_FORMAT_FLAG),
                Property("seekable", MpvFormat.MPV_FORMAT_FLAG),
                Property("time-pos", MpvFormat.MPV_FORMAT_INT64),
                Property("duration", MpvFormat.MPV_FORMAT_INT64),
                Property("demuxer-cache-time", MpvFormat.MPV_FORMAT_INT64),
                Property("speed", MpvFormat.MPV_FORMAT_DOUBLE),
                Property("playlist-count", MpvFormat.MPV_FORMAT_INT64),
                Property("playlist-current-pos", MpvFormat.MPV_FORMAT_INT64),
            )
            .forEach { (name, format) -> MPVLib.observeProperty(name, format) }

        val audioSessionId = audioManager.generateAudioSessionId()
        if (audioSessionId != AudioManager.ERROR) {
            MPVLib.setPropertyInt("audiotrack-session-id", audioSessionId)
            MPVLib.setPropertyInt("aaudio-session-id", audioSessionId)
        }

        if (handleAudioFocus) {
            audioFocusRequest =
                AudioFocusRequestCompat.Builder(AudioManagerCompat.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(audioAttributes)
                    .setOnAudioFocusChangeListener(this)
                    .build()
            val res = AudioManagerCompat.requestAudioFocus(audioManager, audioFocusRequest)
            if (res != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                MPVLib.setPropertyBoolean("pause", true)
            }
        }
    }

    private fun setupDirectories(context: Context, configDir: File, cacheDir: File) {
        Timber.i("mpv config dir: $configDir")
        Timber.i("mpv cache dir: $cacheDir")

        if (!configDir.exists()) configDir.mkdirs()
        if (!cacheDir.exists()) cacheDir.mkdirs()

        // Unpack the bundled subtitle fonts before mpv (and libass) starts.
        SubtitleFonts.ensureBundled(context)
        writeFontsConf(context, configDir)
    }

    /**
     * Writes the fontconfig configuration mpv is pointed at: the directories to scan, the aliases
     * for the generic families, then one rewrite per weight the font picker can ask for. mpv has no
     * weight option, and fontconfig only carries a weight on its lookup pattern, so the names
     * [SubtitleFonts] builds become "family + weight" here.
     */
    private fun writeFontsConf(context: Context, configDir: File) {
        val cacheDir = File(context.cacheDir, "fontconfig")
        if (!cacheDir.exists()) cacheDir.mkdirs()

        val config = buildList {
            add("<fontconfig>")
            add("    <dir>/system/fonts/</dir>")
            add("    <dir>/product/fonts/</dir>")
            add("    <dir>${SubtitleFonts.fontsDir(context).path}</dir>")
            add("")
            add("    <cachedir>${cacheDir.path}</cachedir>")
            add("")
            add("    <alias>")
            add("        <family>serif</family>")
            add("        <prefer><family>Noto Serif</family></prefer>")
            add("    </alias>")
            add("")
            add("    <alias>")
            add("        <family>sans-serif</family>")
            add("        <prefer>")
            add("            <family>Roboto</family>")
            add("            <family>Noto Sans</family>")
            add("        </prefer>")
            add("    </alias>")
            add("")
            add("    <alias>")
            add("        <family>monospace</family>")
            add("        <prefer><family>Droid Sans Mono</family></prefer>")
            add("    </alias>")
            add("")
            for (alias in SubtitleFonts.weightAliases(context)) {
                add("    <match target=\"pattern\">")
                add("        <test name=\"family\"><string>${alias.alias}</string></test>")
                add(
                    "        <edit name=\"family\" mode=\"assign\" binding=\"strong\">" +
                        "<string>${alias.family}</string></edit>"
                )
                add(
                    "        <edit name=\"weight\" mode=\"assign\" binding=\"strong\">" +
                        "<const>${alias.fontconfigWeight}</const></edit>"
                )
                add("    </match>")
            }
            add("</fontconfig>")
        }
            .joinToString("\n")

        // Rewrite whenever the contents change, so installs created by an older version still pick
        // up the subtitle font directory and a changed set of weight aliases.
        val configFile = File(configDir, "fonts.conf")
        try {
            if (!configFile.exists() || configFile.readText() != config) {
                configFile.writeText(config)
            }
        } catch (e: IOException) {
            Timber.w("Failed to write fonts.conf: $e")
        }
    }

    // Listeners and notification.
    private val listeners: ListenerSet<Player.Listener> =
        ListenerSet(context.mainLooper, Clock.DEFAULT) { listener: Player.Listener, flags: FlagSet
            ->
            listener.onEvents(this, Player.Events(flags))
        }
    private val videoListeners = CopyOnWriteArraySet<Player.Listener>()

    // Internal state.
    private var internalMediaItems = mutableListOf<MediaItem>()

    @Player.State private var playbackState: Int = STATE_IDLE
    private var currentPlayWhenReady: Boolean = false

    @Player.RepeatMode private val repeatMode: Int = REPEAT_MODE_OFF
    private var currentTracks: Tracks = Tracks.EMPTY
    private var playbackParameters: PlaybackParameters = PlaybackParameters.DEFAULT

    // MPV Custom
    private var isPlayerReady: Boolean = false
    private var isReleased: Boolean = false
    private var isSeekable: Boolean = false
    private var currentMediaItemIndex: Int = 0
    private var currentPositionMs: Long? = null
    private var currentDurationMs: Long? = null
    private var currentCacheDurationMs: Long? = null
    private var initialCommands = mutableListOf<Array<String>>()
    private var initialIndex: Int = 0
    private var initialSeekTo: Long = 0L
    private var oldMediaItem: MediaItem? = null

    /** Keyframe the player last landed on, so a backward step knows where it starts. */
    private var lastKeyframeMs: Long = -1L

    /** Keyframe presses still to walk, counted per direction. */
    private var keyframeBackSteps = 0
    private var keyframeForwardSteps = 0

    /** True while the keyframe seek that starts the next walk is still landing. */
    private var keyframeSeekInFlight = false

    /** True when the next backward walk has to snap onto the current GOP's keyframe first. */
    private var keyframeSnapPending = false

    // mpv events
    override fun eventProperty(property: String) {
        // Nothing to do...
    }

    override fun eventProperty(property: String, value: String) {
        handler.post {
            when (property) {
                "track-list" -> {
                    val newTracks = getTracks(value)
                    currentTracks = newTracks
                    listeners.sendEvent(EVENT_TRACKS_CHANGED) { listener ->
                        listener.onTracksChanged(currentTracks)
                    }
                }
            }
        }
    }

    override fun eventProperty(property: String, value: Boolean) {
        handler.post {
            when (property) {
                "eof-reached" -> {
                    if (value && isPlayerReady) {
                        if (currentMediaItemIndex < (internalMediaItems.size - 1)) {
                            if (pauseAtEndOfMediaItems) {
                                setPlayerStateAndNotifyIfChanged(
                                    playWhenReady = false,
                                    playWhenReadyChangeReason =
                                        PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM,
                                    playbackState = STATE_READY,
                                )
                            } else {
                                prepareMediaItem(currentMediaItemIndex + 1)
                                play()
                            }
                        } else {
                            setPlayerStateAndNotifyIfChanged(
                                playWhenReady = false,
                                playWhenReadyChangeReason =
                                    PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM,
                                playbackState = STATE_ENDED,
                            )
                            resetInternalState()
                        }
                    }
                }
                "paused-for-cache" -> {
                    if (isPlayerReady) {
                        if (value) {
                            setPlayerStateAndNotifyIfChanged(playbackState = STATE_BUFFERING)
                        } else {
                            setPlayerStateAndNotifyIfChanged(playbackState = STATE_READY)
                        }
                    }
                }
                "seekable" -> {
                    if (isSeekable != value) {
                        isSeekable = value
                    }
                }
            }
        }
    }

    override fun eventProperty(property: String, value: Long) {
        handler.post {
            when (property) {
                "time-pos" -> currentPositionMs = value * C.MILLIS_PER_SECOND
                "duration" -> {
                    val newDuration = value * C.MILLIS_PER_SECOND
                    if (currentDurationMs != newDuration) {
                        currentDurationMs = newDuration
                    }
                }
                "demuxer-cache-time" -> currentCacheDurationMs = value * C.MILLIS_PER_SECOND
                "playlist-count" -> {
                    listeners.sendEvent(EVENT_TIMELINE_CHANGED) { listener ->
                        listener.onTimelineChanged(
                            timeline,
                            TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED,
                        )
                    }
                }
                "playlist-current-pos" -> {
                    if (value < 0) {
                        return@post
                    }
                    currentMediaItemIndex = value.toInt()
                    val newMediaItem = currentMediaItem
                    if (oldMediaItem?.mediaId != newMediaItem?.mediaId) {
                        oldMediaItem = newMediaItem
                        listeners.sendEvent(EVENT_MEDIA_ITEM_TRANSITION) { listener ->
                            listener.onMediaItemTransition(
                                newMediaItem,
                                MEDIA_ITEM_TRANSITION_REASON_AUTO,
                            )
                        }
                    }
                }
            }
        }
    }

    override fun eventProperty(property: String, value: Double) {
        handler.post {
            when (property) {
                "speed" -> {
                    playbackParameters = playbackParameters.withSpeed(value.toFloat())
                    listeners.sendEvent(EVENT_PLAYBACK_PARAMETERS_CHANGED) { listener ->
                        listener.onPlaybackParametersChanged(playbackParameters)
                    }
                }
            }
        }
    }

    override fun eventProperty(property: String, value: MPVNode) {
        // Nothing observed as a node...
    }

    override fun event(eventId: Int, data: MPVNode) {
        handler.post {
            when (eventId) {
                MpvEvent.MPV_EVENT_START_FILE -> {
                    if (!isPlayerReady) {
                        for (command in initialCommands) {
                            MPVLib.command(*command)
                        }
                    }
                }
                MpvEvent.MPV_EVENT_FILE_LOADED -> {
                    applyVideoSync()
                    isSeekable = MPVLib.getPropertyBoolean("seekable") == true
                    currentDurationMs =
                        (MPVLib.getPropertyDouble("duration")?.times(C.MILLIS_PER_SECOND))?.toLong()
                }
                MpvEvent.MPV_EVENT_SEEK -> {
                    setPlayerStateAndNotifyIfChanged(playbackState = STATE_BUFFERING)
                    listeners.sendEvent(EVENT_POSITION_DISCONTINUITY) { listener ->
                        @Suppress("DEPRECATION")
                        listener.onPositionDiscontinuity(DISCONTINUITY_REASON_SEEK)
                    }
                }
                MpvEvent.MPV_EVENT_PLAYBACK_RESTART -> {
                    if (!isPlayerReady) {
                        isPlayerReady = true
                        seekTo(C.TIME_UNSET)
                        if (playWhenReady) {
                            Timber.d("Starting playback...")
                            MPVLib.setPropertyBoolean("pause", false)
                        }
                        for (videoListener in videoListeners) {
                            videoListener.onRenderedFirstFrame()
                        }
                    } else {
                        setPlayerStateAndNotifyIfChanged(playbackState = STATE_READY)
                    }
                    // Any landing in keyframe mode is a keyframe, so a following step knows where
                    // it is; a walk only counts a step once it landed, and starts the next there.
                    if (!exactSeeking) {
                        val landedMs =
                            MPVLib.getPropertyDouble("time-pos")?.times(C.MILLIS_PER_SECOND)
                        if (landedMs != null) lastKeyframeMs = landedMs.toLong()
                    }
                    if (keyframeSeekInFlight) {
                        keyframeSeekInFlight = false
                        issueNextKeyframeStep()
                    }
                }
                else -> Unit
            }
        }
    }

    private fun setPlayerStateAndNotifyIfChanged(
        playWhenReady: Boolean = getPlayWhenReady(),
        @Player.PlayWhenReadyChangeReason
        playWhenReadyChangeReason: Int = PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST,
        @Player.State playbackState: Int = getPlaybackState(),
    ) {
        var playerStateChanged = false
        val wasPlaying = isPlaying
        if (playbackState != getPlaybackState()) {
            this.playbackState = playbackState
            listeners.queueEvent(EVENT_PLAYBACK_STATE_CHANGED) { listener ->
                listener.onPlaybackStateChanged(playbackState)
            }
            playerStateChanged = true
        }
        if (playWhenReady != getPlayWhenReady()) {
            this.currentPlayWhenReady = playWhenReady
            listeners.queueEvent(EVENT_PLAY_WHEN_READY_CHANGED) { listener ->
                listener.onPlayWhenReadyChanged(playWhenReady, playWhenReadyChangeReason)
            }
            playerStateChanged = true
        }
        if (playerStateChanged) {
            listeners.queueEvent(C.INDEX_UNSET) { listener ->
                listener.onPlaybackStateChanged(playbackState)
            }
        }
        if (wasPlaying != isPlaying) {
            listeners.queueEvent(EVENT_IS_PLAYING_CHANGED) { listener ->
                listener.onIsPlayingChanged(isPlaying)
            }
        }
        listeners.flushEvents()
    }

    /**
     * Select a Track or disable a [MPVTrackType] in the current player.
     *
     * @param trackType The [MPVTrackType]
     * @param id Id to select or [C.INDEX_UNSET] to disable [MPVTrackType]
     * @return true if the track is or was already selected
     */
    private fun selectTrack(trackType: MPVTrackType, id: String) {
        MPVLib.setPropertyString(trackType.type, id)
    }

    // Timeline wrapper
    private val timeline: Timeline =
        object : Timeline() {
            /** Returns the number of windows in the timeline. */
            override fun getWindowCount(): Int {
                return internalMediaItems.size
            }

            /**
             * Populates a [Timeline.Window] with data for the window at the specified index.
             *
             * @param windowIndex The index of the window.
             * @param window The [Timeline.Window] to populate. Must not be null.
             * @param defaultPositionProjectionUs A duration into the future that the populated
             *   window's default start position should be projected.
             * @return The populated [Timeline.Window], for convenience.
             */
            override fun getWindow(
                windowIndex: Int,
                window: Window,
                defaultPositionProjectionUs: Long,
            ): Window {
                val currentMediaItem =
                    internalMediaItems.getOrNull(windowIndex) ?: MediaItem.Builder().build()
                return window.set(
                    /* uid = */ windowIndex,
                    /* mediaItem = */ currentMediaItem,
                    /* manifest = */ null,
                    /* presentationStartTimeMs = */ C.TIME_UNSET,
                    /* windowStartTimeMs = */ C.TIME_UNSET,
                    /* elapsedRealtimeEpochOffsetMs = */ C.TIME_UNSET,
                    /* isSeekable = */ isSeekable,
                    /* isDynamic = */ false,
                    /* liveConfiguration = */ currentMediaItem.liveConfiguration,
                    /* defaultPositionUs = */ 0,
                    /* durationUs = */ Util.msToUs(currentDurationMs ?: C.TIME_UNSET),
                    /* firstPeriodIndex = */ windowIndex,
                    /* lastPeriodIndex = */ windowIndex,
                    /* positionInFirstPeriodUs = */ 0,
                )
            }

            /** Returns the number of periods in the timeline. */
            override fun getPeriodCount(): Int {
                return internalMediaItems.size
            }

            /**
             * Populates a [Timeline.Period] with data for the period at the specified index.
             *
             * @param periodIndex The index of the period.
             * @param period The [Timeline.Period] to populate. Must not be null.
             * @param setIds Whether [Timeline.Period.id] and [Timeline.Period.uid] should be
             *   populated. If false, the fields will be set to null. The caller should pass false
             *   for efficiency reasons unless the fields are required.
             * @return The populated [Timeline.Period], for convenience.
             */
            override fun getPeriod(periodIndex: Int, period: Period, setIds: Boolean): Period {
                return period.set(
                    periodIndex,
                    periodIndex,
                    periodIndex,
                    Util.msToUs(currentDurationMs ?: C.TIME_UNSET),
                    0,
                    AdPlaybackState.NONE,
                    false,
                )
            }

            /**
             * Returns the index of the period identified by its unique [Timeline.Period.uid], or
             * [ ][C.INDEX_UNSET] if the period is not in the timeline.
             *
             * @param uid A unique identifier for a period.
             * @return The index of the period, or [C.INDEX_UNSET] if the period was not found.
             */
            override fun getIndexOfPeriod(uid: Any): Int {
                return uid as Int
            }

            /**
             * Returns the unique id of the period identified by its index in the timeline.
             *
             * @param periodIndex The index of the period.
             * @return The unique id of the period.
             */
            override fun getUidOfPeriod(periodIndex: Int): Any {
                return periodIndex
            }
        }

    // OnAudioFocusChangeListener implementation.

    /**
     * Called on the listener to notify it the audio focus for this listener has been changed. The
     * focusChange value indicates whether the focus was gained, whether the focus was lost, and
     * whether that loss is transient, or whether the new focus holder will hold it for an unknown
     * amount of time. When losing focus, listeners can use the focus change information to decide
     * what behavior to adopt when losing focus. A music player could for instance elect to lower
     * the volume of its music stream (duck) for transient focus losses, and pause otherwise.
     *
     * @param focusChange the type of focus change, one of [AudioManager.AUDIOFOCUS_GAIN],
     *   [AudioManager.AUDIOFOCUS_LOSS], [AudioManager.AUDIOFOCUS_LOSS_TRANSIENT] and
     *   [AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK].
     */
    override fun onAudioFocusChange(focusChange: Int) {
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                val oldAudioFocusCallback = audioFocusCallback
                val wasPlaying = isPlaying
                MPVLib.setPropertyBoolean("pause", true)
                setPlayerStateAndNotifyIfChanged(
                    playWhenReady = false,
                    playWhenReadyChangeReason = PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS,
                )
                audioFocusCallback = {
                    oldAudioFocusCallback()
                    if (wasPlaying) MPVLib.setPropertyBoolean("pause", false)
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                MPVLib.command("multiply", "volume", "$AUDIO_FOCUS_DUCKING")
                audioFocusCallback = {
                    MPVLib.command("multiply", "volume", "${1f / AUDIO_FOCUS_DUCKING}")
                }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                audioFocusCallback()
                audioFocusCallback = {}
            }
        }
    }

    // Player implementation.

    /**
     * Returns the [Looper] associated with the application thread that's used to access the player
     * and on which player events are received.
     */
    override fun getApplicationLooper(): Looper {
        return handler.looper
    }

    /**
     * Registers a listener to receive all events from the player.
     *
     * @param listener The listener to register.
     */
    override fun addListener(listener: Player.Listener) {
        listeners.add(listener)
        videoListeners.add(listener)
    }

    /**
     * Unregister a listener registered through [.addListener]. The listener will no longer receive
     * events.
     *
     * @param listener The listener to unregister.
     */
    override fun removeListener(listener: Player.Listener) {
        listeners.remove(listener)
        videoListeners.remove(listener)
    }

    /**
     * Clears the playlist and adds the specified [MediaItems][MediaItem].
     *
     * @param mediaItems The new [MediaItems][MediaItem].
     * @param resetPosition Whether the playback position should be reset to the default position in
     *   the first [Timeline.Window]. If false, playback will start from the position defined by
     *   [.getCurrentWindowIndex] and [.getCurrentPosition].
     */
    override fun setMediaItems(mediaItems: MutableList<MediaItem>, resetPosition: Boolean) {
        MPVLib.command("playlist-clear")
        MPVLib.command("playlist-remove", "current")
        internalMediaItems = mediaItems
    }

    /**
     * Clears the playlist and adds the specified [MediaItems][MediaItem].
     *
     * @param mediaItems The new [MediaItems][MediaItem].
     * @param startWindowIndex The window index to start playback from. If [C.INDEX_UNSET] is
     *   passed, the current position is not reset.
     * @param startPositionMs The position in milliseconds to start playback from. If
     *   [ ][C.TIME_UNSET] is passed, the default position of the given window is used. In any case,
     *   if `startWindowIndex` is set to [C.INDEX_UNSET], this parameter is ignored and the position
     *   is not reset at all.
     * @throws androidx.media3.common.IllegalSeekPositionException If the provided
     *   `startWindowIndex` is not within the bounds of the list of media items.
     */
    override fun setMediaItems(
        mediaItems: MutableList<MediaItem>,
        startWindowIndex: Int,
        startPositionMs: Long,
    ) {
        MPVLib.command("playlist-clear")
        MPVLib.command("playlist-remove", "current")
        internalMediaItems = mediaItems
        initialIndex = startWindowIndex
        initialSeekTo = startPositionMs
    }

    /**
     * Adds a list of media items at the given index of the playlist.
     *
     * @param index The index at which to add the media items. If the index is larger than the size
     *   of the playlist, the media items are added to the end of the playlist.
     * @param mediaItems The [MediaItems][MediaItem] to add.
     */
    override fun addMediaItems(index: Int, mediaItems: MutableList<MediaItem>) {
        internalMediaItems.addAll(index, mediaItems)
        mediaItems.forEach { mediaItem ->
            MPVLib.command(
                "loadfile",
                "${mediaItem.localConfiguration?.uri}",
                "insert-at",
                index.toString(),
            )
        }
    }

    /**
     * Moves the media item range to the new index.
     *
     * @param fromIndex The start of the range to move.
     * @param toIndex The first item not to be included in the range (exclusive).
     * @param newIndex The new index of the first media item of the range. If the new index is
     *   larger than the size of the remaining playlist after removing the range, the range is moved
     *   to the end of the playlist.
     */
    override fun moveMediaItems(fromIndex: Int, toIndex: Int, newIndex: Int) {
        TODO("Not yet implemented")
    }

    override fun replaceMediaItems(
        fromIndex: Int,
        toIndex: Int,
        mediaItems: MutableList<MediaItem>,
    ) {
        TODO("Not yet implemented")
    }

    /**
     * Removes a range of media items from the playlist.
     *
     * @param fromIndex The index at which to start removing media items.
     * @param toIndex The index of the first item to be kept (exclusive). If the index is larger
     *   than the size of the playlist, media items to the end of the playlist are removed.
     */
    override fun removeMediaItems(fromIndex: Int, toIndex: Int) {
        TODO("Not yet implemented")
    }

    /**
     * Returns the player's currently available [Commands].
     *
     * The returned [Commands] are not updated when available commands change. Use
     * [ ][Player.Listener.onAvailableCommandsChanged] to get an update when the available commands
     * change.
     *
     * Executing a command that is not available (for example, calling [.next] if
     * [ ][.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM] is unavailable) will neither throw an exception nor
     * generate a [.getPlayerError] player error}.
     *
     * [.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM] and [.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM] are unavailable
     * if there is no such [MediaItem].
     *
     * @return The currently available [Commands].
     * @see Player.Listener.onAvailableCommandsChanged
     */
    override fun getAvailableCommands(): Commands {
        return Commands.Builder()
            .addAll(permanentAvailableCommands)
            .addIf(COMMAND_SEEK_TO_DEFAULT_POSITION, !isPlayingAd)
            .addIf(COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM, isCurrentMediaItemSeekable && !isPlayingAd)
            .addIf(COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM, hasPreviousMediaItem() && !isPlayingAd)
            .addIf(
                COMMAND_SEEK_TO_PREVIOUS,
                !currentTimeline.isEmpty &&
                    (hasPreviousMediaItem() ||
                        !isCurrentMediaItemLive ||
                        isCurrentMediaItemSeekable) &&
                    !isPlayingAd,
            )
            .addIf(COMMAND_SEEK_TO_NEXT_MEDIA_ITEM, hasNextMediaItem() && !isPlayingAd)
            .addIf(
                COMMAND_SEEK_TO_NEXT,
                !currentTimeline.isEmpty &&
                    (hasNextMediaItem() || (isCurrentMediaItemLive && isCurrentMediaItemDynamic)) &&
                    !isPlayingAd,
            )
            .addIf(COMMAND_SEEK_TO_MEDIA_ITEM, !isPlayingAd)
            .addIf(COMMAND_SEEK_BACK, isCurrentMediaItemSeekable && !isPlayingAd)
            .addIf(COMMAND_SEEK_FORWARD, isCurrentMediaItemSeekable && !isPlayingAd)
            .build()
    }

    /**
     * Applies the sync mode again once a file has loaded. An `mpv.conf` takes precedence over the
     * options set before `init()`, so an entry there would otherwise quietly undo the mode that
     * keeps a speed boost from costing frames.
     */
    private fun applyVideoSync() {
        MPVLib.setPropertyString("video-sync", VIDEO_SYNC)
    }

    private fun resetDynamicZoom() {
        dynamicZoom = 0.0
        MPVLib.setPropertyDouble("video-zoom", 0.0)
    }

    private fun resetInternalState() {
        resetDynamicZoom()
        isPlayerReady = false
        isSeekable = false
        playbackState = STATE_IDLE
        currentPlayWhenReady = false
        currentPositionMs = null
        currentDurationMs = null
        currentCacheDurationMs = null
        currentTracks = Tracks.EMPTY
        playbackParameters = PlaybackParameters.DEFAULT
        lastKeyframeMs = -1L
        keyframeBackSteps = 0
        keyframeForwardSteps = 0
        keyframeSeekInFlight = false
        keyframeSnapPending = false
        initialCommands.clear()
    }

    /** Prepares the player. */
    override fun prepare() {
        // The first loadfile replaces the playlist, so mpv always starts at index 0; a requested
        // nonzero start index is selected by prepareMediaItem below.
        currentMediaItemIndex = 0
        internalMediaItems.forEachIndexed { index, mediaItem ->
            MPVLib.command(
                "loadfile",
                "${mediaItem.localConfiguration?.uri}",
                if (index == 0) "replace" else "append",
            )
        }
        prepareMediaItem(initialIndex)
    }

    /**
     * Returns the current [playback state][Player.State] of the player.
     *
     * @return The current [playback state][Player.State].
     * @see Player.Listener.onPlaybackStateChanged
     */
    override fun getPlaybackState(): Int {
        return playbackState
    }

    /**
     * Returns the reason why playback is suppressed even though [.getPlayWhenReady] is `true`, or
     * [.PLAYBACK_SUPPRESSION_REASON_NONE] if playback is not suppressed.
     *
     * @return The current [playback suppression reason][Player.PlaybackSuppressionReason].
     * @see Player.Listener.onPlaybackSuppressionReasonChanged
     */
    override fun getPlaybackSuppressionReason(): Int {
        return PLAYBACK_SUPPRESSION_REASON_NONE
    }

    /**
     * Returns the error that caused playback to fail. This is the same error that will have been
     * reported via [Player.Listener.onPlayerError] at the time of failure. It can be queried using
     * this method until the player is re-prepared.
     *
     * Note that this method will always return `null` if [.getPlaybackState] is not [.STATE_IDLE].
     *
     * @return The error, or `null`.
     * @see Player.Listener.onPlayerError
     */
    override fun getPlayerError(): PlaybackException? {
        return null
    }

    /**
     * Sets whether playback should proceed when [.getPlaybackState] == [.STATE_READY].
     *
     * If the player is already in the ready state then this method pauses and resumes playback.
     *
     * @param playWhenReady Whether playback should proceed when ready.
     */
    override fun setPlayWhenReady(playWhenReady: Boolean) {
        if (currentPlayWhenReady != playWhenReady) {
            setPlayerStateAndNotifyIfChanged(
                playWhenReady = playWhenReady,
                playWhenReadyChangeReason = PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST,
            )
            if (isPlayerReady) {
                // Request audio focus when starting playback
                if (handleAudioFocus && playWhenReady) {
                    val res = AudioManagerCompat.requestAudioFocus(audioManager, audioFocusRequest)
                    if (res != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                        MPVLib.setPropertyBoolean("pause", true)
                    } else {
                        MPVLib.setPropertyBoolean("pause", false)
                    }
                } else {
                    MPVLib.setPropertyBoolean("pause", !playWhenReady)
                }
            }
        }
    }

    /**
     * Whether playback will proceed when [.getPlaybackState] == [.STATE_READY].
     *
     * @return Whether playback will proceed when ready.
     * @see Player.Listener.onPlayWhenReadyChanged
     */
    override fun getPlayWhenReady(): Boolean {
        return currentPlayWhenReady
    }

    /**
     * Sets the [Player.RepeatMode] to be used for playback.
     *
     * @param repeatMode The repeat mode.
     */
    override fun setRepeatMode(repeatMode: Int) {
        when (repeatMode) {
            REPEAT_MODE_OFF -> {
                MPVLib.setOptionString("loop-file", "no")
                MPVLib.setOptionString("loop-playlist", "no")
            }
            REPEAT_MODE_ONE -> {
                MPVLib.setOptionString("loop-file", "inf")
                MPVLib.setOptionString("loop-playlist", "no")
            }
            REPEAT_MODE_ALL -> {
                MPVLib.setOptionString("loop-file", "no")
                MPVLib.setOptionString("loop-playlist", "inf")
            }
        }
    }

    /**
     * Returns the current [Player.RepeatMode] used for playback.
     *
     * @return The current repeat mode.
     * @see Player.Listener.onRepeatModeChanged
     */
    override fun getRepeatMode(): Int {
        return repeatMode
    }

    /**
     * Sets whether shuffling of windows is enabled.
     *
     * @param shuffleModeEnabled Whether shuffling is enabled.
     */
    override fun setShuffleModeEnabled(shuffleModeEnabled: Boolean) {
        TODO("Not yet implemented")
    }

    /**
     * Returns whether shuffling of windows is enabled.
     *
     * @see Player.Listener.onShuffleModeEnabledChanged
     */
    override fun getShuffleModeEnabled(): Boolean {
        return false
    }

    /**
     * Whether the player is currently loading the source.
     *
     * @return Whether the player is currently loading the source.
     * @see Player.Listener.onIsLoadingChanged
     */
    override fun isLoading(): Boolean {
        return false
    }

    /**
     * Seeks to a position specified in milliseconds in the specified window.
     *
     * @param mediaItemIndex The index of the window.
     * @param positionMs The seek position in the specified window, or [C.TIME_UNSET] to seek to the
     *   window's default position.
     * @param seekCommand The {@link Player.Command} used to trigger the seek.
     * @param isRepeatingCurrentItem Whether this seeks repeats the current item.
     * @throws androidx.media3.common.IllegalSeekPositionException If the player has a non-empty
     *   timeline and the provided `windowIndex` is not within the bounds of the current timeline.
     */
    override fun seekTo(
        mediaItemIndex: Int,
        positionMs: Long,
        @Player.Command seekCommand: Int,
        isRepeatingCurrentItem: Boolean,
    ) {
        if (mediaItemIndex == currentMediaItemIndex) {
            val seekTo = if (positionMs != C.TIME_UNSET) positionMs else initialSeekTo
            if (
                !exactSeeking &&
                    (seekCommand == Player.COMMAND_SEEK_FORWARD ||
                        seekCommand == Player.COMMAND_SEEK_BACK)
            ) {
                // Keyframe mode has no step size: the buttons walk one keyframe at a time.
                seekToKeyframe(if (seekCommand == Player.COMMAND_SEEK_FORWARD) 1 else -1)
                return
            }
            initialSeekTo =
                if (isPlayerReady) {
                    requestAbsoluteSeek(seekTo)
                    0L
                } else {
                    seekTo
                }
        } else {
            prepareMediaItem(mediaItemIndex)
            play()
        }
    }

    private fun prepareMediaItem(index: Int) {
        internalMediaItems.getOrNull(index)?.let { mediaItem ->
            resetInternalState()
            mediaItem.localConfiguration?.subtitleConfigurations?.forEach { subtitle ->
                initialCommands.add(
                    arrayOf(
                        /* command= */ "sub-add",
                        /* url= */ "${subtitle.uri}",
                        /* flags= */ "auto",
                        /* title= */ "${subtitle.label}",
                        /* lang= */ "${subtitle.language}",
                    )
                )
            }
            // Only set the playlist index when the index is not the currently playing item.
            // Otherwise
            // playback will be restarted.
            // This is a problem on initial load when the first item is still loading causing
            // duplicate
            // external subtitle entries.
            if (currentMediaItemIndex != index) {
                MPVLib.command("playlist-play-index", "$index")
            }
            setPlayerStateAndNotifyIfChanged(playbackState = STATE_BUFFERING)
        }
    }

    override fun getSeekBackIncrement(): Long {
        return seekBackIncrement
    }

    override fun getSeekForwardIncrement(): Long {
        return seekForwardIncrement
    }

    override fun getMaxSeekToPreviousPosition(): Long {
        return C.DEFAULT_MAX_SEEK_TO_PREVIOUS_POSITION_MS
    }

    /**
     * Seeks [deltaMs] from the current position, for exact seeking.
     *
     * @return the requested position, for the seek pill.
     */
    fun seekBy(deltaMs: Long): Long {
        val position = currentPosition
        val duration = duration.takeIf { it != C.TIME_UNSET && it > 0L }
        val target =
            (position + deltaMs).coerceAtLeast(0L).let {
                if (duration != null) it.coerceAtMost(duration) else it
            }
        if (isPlayerReady) {
            requestAbsoluteSeek(target)
        } else {
            initialSeekTo = target
        }
        return target
    }

    /** True when steps land on keyframes instead of on the requested position. */
    val isKeyframeSeeking: Boolean
        get() = !exactSeeking

    /**
     * Jumps to the next keyframe when [direction] is positive, the previous one otherwise.
     *
     * Forward, a relative seek of a hair in the direction of travel snaps to the next keyframe.
     * Backward, the demuxer takes the keyframe at or before the target, which is the one the
     * current GOP already starts at: the picture only rewinds to where that GOP began, so the
     * press can look like it did nothing. A backward press therefore walks two steps - onto that
     * keyframe, then past it to the one before - and a burst of presses is walked one step at a
     * time, each waiting for the previous one to land.
     *
     * The step back is longer than the hair forward because playback moves on between the
     * landing and the next command, so a one-frame target would land on the keyframe it started
     * from again.
     *
     * There is no step size to honour, so the configured increment goes unused in this mode.
     */
    fun seekToKeyframe(direction: Int) {
        if (!isPlayerReady) return
        if (direction > 0) {
            keyframeBackSteps = 0
            keyframeSnapPending = false
            keyframeForwardSteps =
                (keyframeForwardSteps + 1).coerceAtMost(KEYFRAME_STEP_QUEUE_LIMIT)
        } else {
            keyframeForwardSteps = 0
            keyframeBackSteps = (keyframeBackSteps + 1).coerceAtMost(KEYFRAME_STEP_QUEUE_LIMIT)
            if (!keyframeSeekInFlight) {
                // Sitting on a keyframe, the step below already moves; from inside a GOP it only
                // snaps back to that GOP's keyframe, and one more step is needed after it.
                keyframeSnapPending = !isOnKeyframe()
            }
        }
        if (!keyframeSeekInFlight) issueNextKeyframeStep()
    }

    /** Sends the next queued keyframe seek, or stops the walk when nothing is left to do. */
    private fun issueNextKeyframeStep() {
        if (keyframeSnapPending) {
            keyframeSnapPending = false
            sendKeyframeStep(-1, KEYFRAME_JUMP_SECONDS)
            return
        }
        if (keyframeBackSteps > 0) {
            keyframeBackSteps--
            sendKeyframeStep(-1, KEYFRAME_BACK_STEP_SECONDS)
            return
        }
        if (keyframeForwardSteps > 0) {
            keyframeForwardSteps--
            sendKeyframeStep(1, KEYFRAME_JUMP_SECONDS)
            return
        }
        keyframeSeekInFlight = false
    }

    /** True while a keyframe walk still has steps to land, so the OSD can wait for the last one. */
    fun isKeyframeWalkInFlight(): Boolean =
        keyframeSeekInFlight ||
            keyframeSnapPending ||
            keyframeBackSteps > 0 ||
            keyframeForwardSteps > 0

    private fun sendKeyframeStep(direction: Int, seconds: String) {
        keyframeSeekInFlight = true
        MPVLib.command(
            "seek",
            if (direction > 0) seconds else "-$seconds",
            "relative+keyframes",
        )
    }

    /** True when the playback position sits on the keyframe the player last landed on. */
    private fun isOnKeyframe(): Boolean {
        val position = currentPositionMs ?: return false
        return lastKeyframeMs >= 0 &&
            abs(position - lastKeyframeMs) <= KEYFRAME_LANDING_TOLERANCE_MS
    }

    private fun requestAbsoluteSeek(positionMs: Long) {
        if (!exactSeeking) {
            // A jump elsewhere ends any walk in progress; the landing is picked up as the new
            // keyframe, so a following step starts from there.
            keyframeBackSteps = 0
            keyframeForwardSteps = 0
            keyframeSnapPending = false
            keyframeSeekInFlight = false
        }
        MPVLib.command(
            "seek",
            "${positionMs.toDouble().div(C.MILLIS_PER_SECOND)}",
            if (exactSeeking) "absolute+exact" else "absolute+keyframes",
        )
    }

    /**
     * Reads mpv's own playback counters for the stats overlay. Called on a timer while the overlay
     * is open, so every value is one property read, and anything mpv does not report is left null
     * instead of being defaulted to a zero that would read as a measurement.
     */
    fun playbackStats(): PlaybackStats {
        if (isReleased) return PlaybackStats()

        fun text(name: String): String? = runCatching {
            MPVLib.getPropertyString(name)
        }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }

        fun number(name: String): Double? = text(name)?.toDoubleOrNull()

        fun count(name: String): Long = number(name)?.toLong() ?: 0L

        val hardwareDecoder = text("hwdec-current")?.let { if (it == "no") "software" else it }

        return PlaybackStats(
            width = number("width")?.toInt() ?: 0,
            height = number("height")?.toInt() ?: 0,
            fps =
                number("estimated-vf-fps")?.takeIf { it > 0 }
                    ?: number("container-fps")?.takeIf { it > 0 },
            videoCodec = text("video-codec"),
            videoBitrate = number("video-bitrate")?.takeIf { it > 0 },
            audioCodec = text("audio-codec"),
            audioChannels = number("audio-params/channel-count")?.toInt()?.takeIf { it > 0 },
            audioBitrate = number("audio-bitrate")?.takeIf { it > 0 },
            hardwareDecoder = hardwareDecoder,
            droppedFrames = count("frame-drop-count"),
            decoderDroppedFrames = count("decoder-frame-drop-count"),
            delayedFrames = count("vo-delayed-frame-count"),
            avSyncSeconds = number("avsync"),
            bufferSeconds = number("demuxer-cache-duration")?.takeIf { it > 0 },
        )
    }

    /**
     * Attempts to set the playback parameters. Passing [PlaybackParameters.DEFAULT] resets the
     * player to the default, which means there is no speed or pitch adjustment.
     *
     * Playback parameters changes may cause the player to buffer.
     * [ ][Player.Listener.onPlaybackParametersChanged] will be called whenever the currently active
     * playback parameters change.
     *
     * @param playbackParameters The playback parameters.
     */
    override fun setPlaybackParameters(playbackParameters: PlaybackParameters) {
        if (getPlaybackParameters().speed != playbackParameters.speed) {
            MPVLib.setPropertyDouble("speed", playbackParameters.speed.toDouble())
        }
    }

    /**
     * Returns the currently active playback parameters.
     *
     * @see Player.Listener.onPlaybackParametersChanged
     */
    override fun getPlaybackParameters(): PlaybackParameters {
        return playbackParameters
    }

    override fun stop() {
        MPVLib.command("stop", "keep-playlist")
    }

    /**
     * Releases the player. This method must be called when the player is no longer required. The
     * player must not be used after calling this method.
     */
    override fun release() {
        isReleased = true
        if (handleAudioFocus) {
            AudioManagerCompat.abandonAudioFocusRequest(audioManager, audioFocusRequest)
        }
        resetInternalState()
        MPVLib.removeObserver(this)
        MPVLib.destroy()
    }

    override fun getCurrentTracks(): Tracks {
        return currentTracks
    }

    override fun getTrackSelectionParameters(): TrackSelectionParameters {
        return trackSelectionParameters
    }

    override fun setTrackSelectionParameters(parameters: TrackSelectionParameters) {
        trackSelectionParameters = parameters

        // Disabled track types
        val disabledTrackTypes =
            parameters.disabledTrackTypes.map { MPVTrackType.fromMedia3TrackType(it) }

        // Overrides
        val notOverriddenTypes =
            mutableSetOf(MPVTrackType.VIDEO, MPVTrackType.AUDIO, MPVTrackType.SUBTITLE)
        for (override in parameters.overrides) {
            val trackType = MPVTrackType.fromMedia3TrackType(override.key.type)
            notOverriddenTypes.remove(trackType)
            val id = override.key.getFormat(0).id ?: continue

            selectTrack(trackType, id)
        }
        for (notOverriddenType in notOverriddenTypes) {
            if (notOverriddenType in disabledTrackTypes) {
                selectTrack(notOverriddenType, "no")
            } else {
                selectTrack(notOverriddenType, "auto")
            }
        }
    }

    /**
     * Returns the current combined [MediaMetadata], or [MediaMetadata.EMPTY] if not supported.
     *
     * This [MediaMetadata] is a combination of the [MediaItem.mediaMetadata] and the static and
     * dynamic metadata sourced from [Player.Listener.onMediaMetadataChanged].
     */
    override fun getMediaMetadata(): MediaMetadata {
        return MediaMetadata.EMPTY
    }

    override fun getPlaylistMetadata(): MediaMetadata {
        return MediaMetadata.EMPTY
    }

    override fun setPlaylistMetadata(mediaMetadata: MediaMetadata) {
        TODO("Not yet implemented")
    }

    /**
     * Returns the current [Timeline]. Never null, but may be empty.
     *
     * @see Player.Listener.onTimelineChanged
     */
    override fun getCurrentTimeline(): Timeline {
        return timeline
    }

    /** Returns the index of the period currently being played. */
    override fun getCurrentPeriodIndex(): Int {
        return currentMediaItemIndex
    }

    override fun getCurrentMediaItemIndex(): Int {
        return currentMediaItemIndex
    }

    /**
     * Returns the duration of the current content window or ad in milliseconds, or
     * [ ][C.TIME_UNSET] if the duration is not known.
     */
    override fun getDuration(): Long {
        return timeline.getWindow(currentMediaItemIndex, window).durationMs
    }

    /**
     * Returns the playback position in the current content window or ad, in milliseconds, or the
     * prospective position in milliseconds if the [current timeline][.getCurrentTimeline] is empty.
     */
    override fun getCurrentPosition(): Long {
        return currentPositionMs ?: C.TIME_UNSET
    }

    /**
     * Returns an estimate of the position in the current content window or ad up to which data is
     * buffered, in milliseconds.
     */
    override fun getBufferedPosition(): Long {
        return currentCacheDurationMs ?: contentPosition
    }

    /**
     * Returns an estimate of the total buffered duration from the current position, in
     * milliseconds. This includes pre-buffered data for subsequent ads and windows.
     */
    override fun getTotalBufferedDuration(): Long {
        return bufferedPosition
    }

    /** Returns whether the player is currently playing an ad. */
    override fun isPlayingAd(): Boolean {
        return false
    }

    /**
     * If [.isPlayingAd] returns true, returns the index of the ad group in the period currently
     * being played. Returns [C.INDEX_UNSET] otherwise.
     */
    override fun getCurrentAdGroupIndex(): Int {
        return C.INDEX_UNSET
    }

    /**
     * If [.isPlayingAd] returns true, returns the index of the ad in its ad group. Returns
     * [C.INDEX_UNSET] otherwise.
     */
    override fun getCurrentAdIndexInAdGroup(): Int {
        return C.INDEX_UNSET
    }

    /**
     * If [.isPlayingAd] returns `true`, returns the content position that will be played once all
     * ads in the ad group have finished playing, in milliseconds. If there is no ad playing, the
     * returned position is the same as that returned by [.getCurrentPosition].
     */
    override fun getContentPosition(): Long {
        return currentPosition
    }

    /**
     * If [.isPlayingAd] returns `true`, returns an estimate of the content position in the current
     * content window up to which data is buffered, in milliseconds. If there is no ad playing, the
     * returned position is the same as that returned by [.getBufferedPosition].
     */
    override fun getContentBufferedPosition(): Long {
        return bufferedPosition
    }

    /** Returns the attributes for audio playback. */
    override fun getAudioAttributes(): AudioAttributes {
        return AudioAttributes.DEFAULT
    }

    /**
     * Sets the audio volume, with 0 being silence and 1 being unity gain (signal unchanged).
     *
     * @param audioVolume Linear output gain to apply to all audio channels.
     */
    override fun setVolume(audioVolume: Float) {
        TODO("Not yet implemented")
    }

    /**
     * Returns the audio volume, with 0 being silence and 1 being unity gain (signal unchanged).
     *
     * @return The linear gain applied to all audio channels.
     */
    override fun getVolume(): Float {
        return MPVLib.getPropertyInt("volume")?.div(100f) ?: 0f
    }

    /**
     * Clears any [Surface], [SurfaceHolder], [SurfaceView] or [TextureView] currently set on the
     * player.
     */
    override fun clearVideoSurface() {
        TODO("Not yet implemented")
    }

    /**
     * Clears the [Surface] onto which video is being rendered if it matches the one passed. Else
     * does nothing.
     *
     * @param surface The surface to clear.
     */
    override fun clearVideoSurface(surface: Surface?) {
        TODO("Not yet implemented")
    }

    /**
     * Sets the [Surface] onto which video will be rendered. The caller is responsible for tracking
     * the lifecycle of the surface, and must clear the surface by calling `setVideoSurface(null)`
     * if the surface is destroyed.
     *
     * If the surface is held by a [SurfaceView], [TextureView] or [ ] then it's recommended to use
     * [.setVideoSurfaceView], [ ][.setVideoTextureView] or [.setVideoSurfaceHolder] rather than
     * this method, since passing the holder allows the player to track the lifecycle of the surface
     * automatically.
     *
     * @param surface The [Surface].
     */
    override fun setVideoSurface(surface: Surface?) {
        TODO("Not yet implemented")
    }

    /**
     * Sets the [SurfaceHolder] that holds the [Surface] onto which video will be rendered. The
     * player will track the lifecycle of the surface automatically.
     *
     * @param surfaceHolder The surface holder.
     */
    override fun setVideoSurfaceHolder(surfaceHolder: SurfaceHolder?) {
        TODO("Not yet implemented")
    }

    /**
     * Clears the [SurfaceHolder] that holds the [Surface] onto which video is being rendered if it
     * matches the one passed. Else does nothing.
     *
     * @param surfaceHolder The surface holder to clear.
     */
    override fun clearVideoSurfaceHolder(surfaceHolder: SurfaceHolder?) {
        TODO("Not yet implemented")
    }

    /**
     * Sets the [SurfaceView] onto which video will be rendered. The player will track the lifecycle
     * of the surface automatically.
     *
     * @param surfaceView The surface view.
     */
    override fun setVideoSurfaceView(surfaceView: SurfaceView?) {
        surfaceView?.holder?.addCallback(surfaceHolder)
    }

    /**
     * Clears the [SurfaceView] onto which video is being rendered if it matches the one passed.
     * Else does nothing.
     *
     * @param surfaceView The texture view to clear.
     */
    override fun clearVideoSurfaceView(surfaceView: SurfaceView?) {
        surfaceView?.holder?.removeCallback(surfaceHolder)
    }

    /**
     * Sets the [TextureView] onto which video will be rendered. The player will track the lifecycle
     * of the surface automatically.
     *
     * @param textureView The texture view.
     */
    override fun setVideoTextureView(textureView: TextureView?) {
        TODO("Not yet implemented")
    }

    /**
     * Clears the [TextureView] onto which video is being rendered if it matches the one passed.
     * Else does nothing.
     *
     * @param textureView The texture view to clear.
     */
    override fun clearVideoTextureView(textureView: TextureView?) {
        TODO("Not yet implemented")
    }

    /**
     * Gets the size of the video.
     *
     * The video's width and height are `0` if there is no video or its size has not been determined
     * yet.
     *
     * @see Player.Listener.onVideoSizeChanged
     */
    override fun getVideoSize(): VideoSize {
        val width = MPVLib.getPropertyInt("width")
        val height = MPVLib.getPropertyInt("height")
        if (width == null || height == null) return VideoSize.UNKNOWN
        return VideoSize(width, height)
    }

    override fun getSurfaceSize(): Size {
        val mpvSize =
            MPVLib.getPropertyString("android-surface-size")?.split("x") ?: return Size.UNKNOWN
        return try {
            Size(mpvSize[0].toInt(), mpvSize[1].toInt())
        } catch (_: IndexOutOfBoundsException) {
            Size.UNKNOWN
        }
    }

    /** Returns the current [CueGroup]. This list may be empty. */
    override fun getCurrentCues(): CueGroup {
        return CueGroup(emptyList(), 0)
    }

    /** Gets the device information. */
    override fun getDeviceInfo(): DeviceInfo {
        return DeviceInfo.Builder(DeviceInfo.PLAYBACK_TYPE_LOCAL)
            .setMaxVolume(0)
            .setMaxVolume(100)
            .build()
    }

    /**
     * Gets the current volume of the device.
     *
     * For devices with [local playback][DeviceInfo.PLAYBACK_TYPE_LOCAL], the volume returned by
     * this method varies according to the current [stream type][C.StreamType]. The stream type is
     * determined by [AudioAttributes.usage] which can be converted to stream type with
     * [Util.getStreamTypeForAudioUsage].
     *
     * For devices with [remote playback][DeviceInfo.PLAYBACK_TYPE_REMOTE], the volume of the remote
     * device is returned.
     */
    override fun getDeviceVolume(): Int {
        return MPVLib.getPropertyInt("volume") ?: 0
    }

    /** Gets whether the device is muted or not. */
    override fun isDeviceMuted(): Boolean {
        return MPVLib.getPropertyBoolean("mute") ?: false
    }

    /**
     * Sets the volume of the device.
     *
     * @param volume The volume to set.
     */
    @Deprecated("Deprecated in Java")
    override fun setDeviceVolume(volume: Int) {
        throw IllegalArgumentException(
            "You should use global volume controls. Check out AUDIO_SERVICE."
        )
    }

    override fun setDeviceVolume(volume: Int, flags: Int) {
        MPVLib.setPropertyInt("volume", volume)
    }

    /** Increases the volume of the device. */
    @Deprecated("Deprecated in Java")
    override fun increaseDeviceVolume() {
        throw IllegalArgumentException(
            "You should use global volume controls. Check out AUDIO_SERVICE."
        )
    }

    override fun increaseDeviceVolume(flags: Int) {
        throw IllegalArgumentException(
            "You should use global volume controls. Check out AUDIO_SERVICE."
        )
    }

    /** Decreases the volume of the device. */
    @Deprecated("Deprecated in Java")
    override fun decreaseDeviceVolume() {
        throw IllegalArgumentException(
            "You should use global volume controls. Check out AUDIO_SERVICE."
        )
    }

    override fun decreaseDeviceVolume(flags: Int) {
        throw IllegalArgumentException(
            "You should use global volume controls. Check out AUDIO_SERVICE."
        )
    }

    /** Sets the mute state of the device. */
    @Deprecated("Deprecated in Java")
    override fun setDeviceMuted(muted: Boolean) {
        throw IllegalArgumentException(
            "You should use global volume controls. Check out AUDIO_SERVICE."
        )
    }

    override fun setDeviceMuted(muted: Boolean, flags: Int) {
        return MPVLib.setPropertyBoolean("mute", muted)
    }

    override fun mute() {
        MPVLib.setPropertyBoolean("mute", true)
    }

    override fun unmute() {
        MPVLib.setPropertyBoolean("mute", false)
    }

    override fun setAudioAttributes(audioAttributes: AudioAttributes, handleAudioFocus: Boolean) {
        TODO("Not yet implemented")
    }

    /** Switches the video output at runtime when the player sheet changes it. */
    fun setVideoOutputRuntime(value: String) {
        runCatching { MPVLib.setPropertyString("vo", value) }
    }

    /** Switches the audio output at runtime when the player sheet changes it. */
    fun setAudioOutputRuntime(value: String) {
        runCatching { MPVLib.setPropertyString("ao", value) }
    }

    /**
     * Switches hardware decoding at runtime. Unlike vo/ao this is a plain property, so mpv applies
     * it on the next decoded frame.
     */
    fun setHardwareDecodingRuntime(value: String) {
        runCatching { MPVLib.setPropertyString("hwdec", value) }
    }

    private var configuredSubPos: Int = 100
    private var assStyleOverridden: Boolean = true
    private var subtitleIsAss: Boolean = false

    /**
     * Applies the configured subtitle position. Plain text subtitles always use it; ASS/SSA
     * subtitles only follow it when the user's style override says so, otherwise they keep the
     * position from the script.
     */
    fun configureSubtitlePosition(position: Int, assOverridden: Boolean) {
        configuredSubPos = position
        assStyleOverridden = assOverridden
        applySubtitlePosition()
    }

    /** Called when the selected subtitle track changes, so ASS keeps its scripted position. */
    fun setSubtitleTrackIsAss(isAss: Boolean) {
        if (subtitleIsAss == isAss) return
        subtitleIsAss = isAss
        applySubtitlePosition()
    }

    private fun applySubtitlePosition() {
        val effective =
            if (subtitleIsAss && !assStyleOverridden) ASS_NEUTRAL_SUB_POS else configuredSubPos
        runCatching {
            MPVLib.setPropertyString("sub-pos", effective.toString())
            // The upper half of the range is measured from the top edge: libass always anchors
            // plain text by its bottom edge, so a small position would leave less than the
            // requested gap and clamp the text against the top of the screen. There the margin
            // carries the position instead.
            MPVLib.setPropertyString("sub-align-y", MpvSubtitleOptions.alignY(effective))
            MPVLib.setPropertyString(
                "sub-margin-y",
                MpvSubtitleOptions.marginY(effective).toString(),
            )
        }
    }

    fun updateZoomMode(enabled: Boolean) {
        if (enabled) {
            MPVLib.setOptionString("panscan", "1")
            MPVLib.setOptionString("sub-use-margins", "yes")
            MPVLib.setOptionString("sub-ass-force-margins", "yes")
        } else {
            MPVLib.setOptionString("panscan", "0")
            MPVLib.setOptionString("sub-use-margins", subUseMargins)
            MPVLib.setOptionString("sub-ass-force-margins", subUseMargins)
        }
    }

    /**
     * Zooms the video by [factor] relative to where it is now, for a pinch that follows the
     * fingers.
     *
     * video-zoom is a scalar in log2 - 1.0 doubles the size - so the factor is the same on both
     * axes and the picture stays centred. Unlike panscan or video-crop it is a display transform,
     * not a change to the video chain, which is what makes it smooth to drag.
     *
     * No redraw nudge is needed: mpv repaints a paused frame for this property by itself. The level
     * is shown by the app's own overlay, not mpv's OSD, whose text is laid out in the video's
     * coordinate space and so drifts off screen once zoomed.
     */
    fun zoomBy(factor: Float) {
        if (factor <= 0f) return

        dynamicZoom =
            (dynamicZoom + log2(factor.toDouble()) * DYNAMIC_ZOOM_GAIN).coerceIn(
                DYNAMIC_ZOOM_MIN,
                DYNAMIC_ZOOM_MAX,
            )
        MPVLib.setPropertyDouble("video-zoom", dynamicZoom)
    }

    /** The zoom level as a percentage, for the app's overlay. */
    val zoomPercent: Int
        get() = (2.0.pow(dynamicZoom) * 100).roundToInt()

    /** Shifts subtitle timing by [seconds] (positive = subtitles appear later). */
    fun setSubtitleDelay(seconds: Double) {
        MPVLib.setPropertyDouble("sub-delay", seconds)
    }

    /**
     * Seek to a chapter boundary with an exact seek. Chapter navigation should not inherit the
     * user's keyframe-seek setting, otherwise the player can land before the chapter mark and the
     * next press targets the same chapter again.
     */
    fun seekToChapter(positionMs: Long) {
        val target = positionMs.coerceAtLeast(0L)
        if (isPlayerReady) {
            MPVLib.command(
                "seek",
                "${target.toDouble().div(C.MILLIS_PER_SECOND)}",
                "absolute+exact",
            )
        } else {
            seekTo(target)
        }
    }

    private val surfaceHolder: SurfaceHolder.Callback =
        object : SurfaceHolder.Callback {
            /**
             * This is called immediately after the surface is first created. Implementations of
             * this should start up whatever rendering code they desire. Note that only one thread
             * can ever draw into a [Surface], so you should not draw into the Surface here if your
             * normal rendering will be in another thread.
             *
             * @param holder The SurfaceHolder whose surface is being created.
             */
            override fun surfaceCreated(holder: SurfaceHolder) {
                if (isReleased) return
                MPVLib.attachSurface(holder.surface)
                MPVLib.setOptionString("force-window", "yes")
                MPVLib.setOptionString("vo", videoOutput)
            }

            /**
             * This is called immediately after any structural changes (format or size) have been
             * made to the surface. You should at this point update the imagery in the surface. This
             * method is always called at least once, after [.surfaceCreated].
             *
             * @param holder The SurfaceHolder whose surface has changed.
             * @param format The new [android.graphics.PixelFormat] of the surface.
             * @param width The new width of the surface.
             * @param height The new height of the surface.
             */
            override fun surfaceChanged(
                holder: SurfaceHolder,
                format: Int,
                width: Int,
                height: Int,
            ) {
                if (isReleased) return
                MPVLib.setPropertyString("android-surface-size", "${width}x$height")
            }

            /**
             * This is called immediately before a surface is being destroyed. After returning from
             * this call, you should no longer try to access this surface. If you have a rendering
             * thread that directly accesses the surface, you must ensure that thread is no longer
             * touching the Surface before returning from this function.
             *
             * @param holder The SurfaceHolder whose surface is being destroyed.
             */
            override fun surfaceDestroyed(holder: SurfaceHolder) {
                if (isReleased) return
                MPVLib.setOptionString("vo", "null")
                MPVLib.setOptionString("force-window", "no")
                MPVLib.detachSurface()
            }
        }

    companion object {
        /** Fraction to which audio volume is ducked on loss of audio focus */
        private const val AUDIO_FOCUS_DUCKING = 0.5f

        private val permanentAvailableCommands: Commands =
            Commands.Builder()
                .addAll(
                    COMMAND_PLAY_PAUSE,
                    COMMAND_SET_SPEED_AND_PITCH,
                    COMMAND_GET_CURRENT_MEDIA_ITEM,
                    COMMAND_GET_METADATA,
                    COMMAND_CHANGE_MEDIA_ITEMS,
                    COMMAND_SET_VIDEO_SURFACE,
                    COMMAND_GET_TRACKS,
                    COMMAND_SET_TRACK_SELECTION_PARAMETERS,
                )
                .build()

        private fun JSONObject.optNullableString(name: String): String? {
            return if (this.has(name) && !this.isNull(name)) {
                this.getString(name)
            } else {
                null
            }
        }

        private fun JSONObject.optNullableDouble(name: String): Double? {
            return if (this.has(name) && !this.isNull(name)) {
                this.getDouble(name)
            } else {
                null
            }
        }

        private fun createTracksGroupfromMpvJson(json: JSONObject): Tracks.Group {
            val trackType = MPVTrackType.entries.first { it.type == json.optString("type") }

            // Base format shared between video, audio and subtitles
            val baseFormat =
                Format.Builder()
                    .setId(json.optInt("id"))
                    .setLabel(json.optNullableString("title"))
                    .setLanguage(json.optNullableString("lang"))
                    .setSelectionFlags(
                        if (json.optBoolean("default")) C.SELECTION_FLAG_DEFAULT else 0
                    )
                    .setCodecs(json.optNullableString("codec"))
                    .build()

            // Video, audio and subtitle specific values
            val format =
                when (trackType) {
                    MPVTrackType.VIDEO -> {
                        baseFormat
                            .buildUpon()
                            .setSampleMimeType("video/${baseFormat.codecs}")
                            .setWidth(json.optInt("demux-w", Format.NO_VALUE))
                            .setHeight(json.optInt("demux-h", Format.NO_VALUE))
                            .setFrameRate(
                                (json.optNullableDouble("demux-w") ?: Format.NO_VALUE).toFloat()
                            )
                            .build()
                    }

                    MPVTrackType.AUDIO -> {
                        baseFormat
                            .buildUpon()
                            .setSampleMimeType("audio/${baseFormat.codecs}")
                            .setChannelCount(json.optInt("demux-channel-count", Format.NO_VALUE))
                            .setSampleRate(json.optInt("demux-samplerate", Format.NO_VALUE))
                            .build()
                    }

                    MPVTrackType.SUBTITLE -> {
                        baseFormat
                            .buildUpon()
                            .setSampleMimeType("text/${baseFormat.codecs}")
                            .build()
                    }
                }

            val trackGroup = TrackGroup(format)

            return Tracks.Group(
                trackGroup,
                false,
                IntArray(trackGroup.length) { C.FORMAT_HANDLED },
                BooleanArray(trackGroup.length) { json.optBoolean("selected") },
            )
        }

        private fun getTracks(trackList: String): Tracks {
            var tracks = Tracks.EMPTY
            val trackGroups = mutableListOf<Tracks.Group>()
            try {
                val currentTrackList = JSONArray(trackList)
                for (index in 0 until currentTrackList.length()) {
                    val tracksGroup =
                        createTracksGroupfromMpvJson(currentTrackList.getJSONObject(index))
                    trackGroups.add(tracksGroup)
                }
                if (trackGroups.isNotEmpty()) {
                    tracks = Tracks(trackGroups)
                }
            } catch (_: JSONException) {}
            return tracks
        }
    }
}
