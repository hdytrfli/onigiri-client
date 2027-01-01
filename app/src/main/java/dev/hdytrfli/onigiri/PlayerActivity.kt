package dev.hdytrfli.onigiri

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.AppOpsManager
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Rect
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.text.TextUtils
import android.util.Rational
import android.view.KeyEvent
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.PathInterpolator
import android.widget.AbsListView
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.ListView
import android.widget.Space
import android.widget.TextView
import androidx.activity.viewModels
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.core.view.isVisible
import androidx.core.widget.NestedScrollView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.ui.DefaultTimeBar
import androidx.media3.ui.PlayerView
import coil3.load
import com.google.android.material.tabs.TabLayout
import dagger.hilt.android.AndroidEntryPoint
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.databinding.ActivityPlayerBinding
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemTitle
import dev.hdytrfli.onigiri.feature.film.presentation.mediadetail.MediaDetailState
import dev.hdytrfli.onigiri.feature.film.presentation.mediadetail.MediaDetailViewModel
import dev.hdytrfli.onigiri.player.local.domain.PlayerQueueEntry
import dev.hdytrfli.onigiri.player.local.domain.PlayerQueueKind
import dev.hdytrfli.onigiri.player.local.presentation.PlayerEvents
import dev.hdytrfli.onigiri.player.local.presentation.PlayerViewModel
import dev.hdytrfli.onigiri.presentation.player.MediaDetailContent
import dev.hdytrfli.onigiri.presentation.player.MediaDetailHeader
import dev.hdytrfli.onigiri.presentation.player.PlayerEpisodeAdapter
import dev.hdytrfli.onigiri.presentation.player.PlayerMenuAdapter
import dev.hdytrfli.onigiri.presentation.player.PlayerMenuItem
import dev.hdytrfli.onigiri.presentation.player.PlayerStatsPanel
import dev.hdytrfli.onigiri.presentation.player.SubtitleOffsetControl
import dev.hdytrfli.onigiri.presentation.player.formatSubtitleOffset
import dev.hdytrfli.onigiri.settings.domain.AppPreferences
import dev.hdytrfli.onigiri.ui.PaddedTimeTextView
import dev.hdytrfli.onigiri.ui.RoundedTimeBar
import dev.hdytrfli.onigiri.ui.components.AppRotatingLoader
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme
import dev.hdytrfli.onigiri.ui.utils.BackdropRatios
import dev.hdytrfli.onigiri.ui.utils.LocalBackdropRatios
import dev.hdytrfli.onigiri.utils.PlayerGestureHelper
import dev.hdytrfli.onigiri.utils.PreviewScrubListener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import kotlin.math.max
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import timber.log.Timber

var isControlsLocked: Boolean = false
var isVolumeBrightnessLocked: Boolean = false

/** Time given to a seek to land before the OSD reports what it actually jumped by. */
private const val SEEK_PILL_DELAY_MS = 400L

/** Time between checks while a keyframe walk is still stepping towards its landing. */
private const val SEEK_PILL_SETTLE_MS = 150L

/** How long the OSD keeps waiting for a slow keyframe walk before reporting what it has. */
private const val SEEK_PILL_MAX_WAIT_MS = 1_500L

private val playerSpeeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)
private val playerSpeedTexts = listOf("0.5x", "0.75x", "1x", "1.25x", "1.5x", "1.75x", "2x")
private val playerBitrates =
    listOf(
        120_000,
        420_000,
        720_000,
        1_500_000,
        3_000_000,
        4_000_000,
        6_000_000,
        8_000_000,
        10_000_000,
        12_000_000,
        15_000_000,
        20_000_000,
        25_000_000,
        30_000_000,
        40_000_000,
        50_000_000,
        60_000_000,
        80_000_000,
        100_000_000,
        120_000_000,
    )

/** How long the player overlay takes to fade in or out. */
private const val OVERLAY_FADE_DURATION_MS = 300L

/** How long the options sheets take to slide and fade their scrim alongside each other. */
private const val SHEET_SHOW_DURATION_MS = 280L
private const val SHEET_HIDE_DURATION_MS = 190L

/** How far the stats panel slides down when the controls row is showing: 48dp row + 12dp gap. */
private const val STATS_SHOWN_OFFSET_DP = 60f

/** The overview column is a share of the screen; the overlay logo is a share of that column. */
private const val OVERVIEW_WIDTH_FRACTION = 0.7f
private const val OVERLAY_LOGO_CONTAINER_FRACTION = 0.3f

/** The overview shows two lines, expands to six on a phone and eight on a tablet, then scrolls. */
private const val OVERVIEW_MIN_LINES = 2

/** Material's standard easing: the overlay settles into place rather than stopping dead. */
private val OverlayFadeInInterpolator = PathInterpolator(0.4f, 0f, 0.2f, 1f)

/** Material's accelerate easing: the overlay gets out of the way instead of lingering. */
private val OverlayFadeOutInterpolator = PathInterpolator(0.4f, 0f, 1f, 1f)

@AndroidEntryPoint
class PlayerActivity : BasePlayerActivity() {

    @Inject lateinit var appPreferences: AppPreferences

    lateinit var binding: ActivityPlayerBinding
    private var playerGestureHelper: PlayerGestureHelper? = null
    override val viewModel: PlayerViewModel by viewModels()
    private val detailViewModel: MediaDetailViewModel by viewModels()
    private var previewScrubListener: PreviewScrubListener? = null
    private var wasZoom: Boolean = false

    /** Whether the stats overlay is switched on, and whether PiP is temporarily hiding it. */
    private val showStats = mutableStateOf(false)
    private val statsSuppressed = mutableStateOf(false)

    /** Whether the controls overlay is showing; drives the stats panel's slide. */
    private val playerControlsVisible = mutableStateOf(true)

    private lateinit var playerTimeRight: TextView
    private lateinit var playerTimePosition: PaddedTimeTextView
    private lateinit var playPauseButton: ImageButton
    private lateinit var resumeLoadingIndicator: ComposeView
    private var returnFromSettings = false
    private var resumePlaybackAfterSettings = false
    private var waitingForPlayableResume = false
    private lateinit var chapterBackButton: ImageButton
    private lateinit var chapterForwardButton: ImageButton
    private lateinit var mediaPreviousButton: ImageButton
    private lateinit var mediaNextButton: ImageButton
    private var hasChapters = false

    /** The player's own panels; while one is open the keyboard belongs to it, not to playback. */
    private val playerSheetOverlays =
        intArrayOf(
            R.id.player_options_overlay,
            R.id.player_episodes_overlay,
            R.id.player_detail_overlay,
        )

    /** Where the current keyboard seek burst started, so the OSD can show the real jump. */
    private var seekPillStartMs = 0L

    /** True while a play/pause key is held down, so its repeats never toggle twice. */
    private var playPauseKeyHeld = false

    /** Subtitle track the keyboard last turned off, restored when subtitles are turned back on. */
    private var keyboardSubtitleTrackIndex = 0

    /** Guards the seek OSD, so an older seek cannot post over a newer one. */
    private var seekPillToken = 0

    private val detailItemId = mutableStateOf<UUID?>(null)
    private val detailItemIsEpisode = mutableStateOf(false)

    private val hidePlayerOverlayMessageAction = Runnable {
        binding.progressScrubberLayout.animate().cancel()
        binding.progressScrubberLayout
            .animate()
            .alpha(0f)
            .setDuration(150L)
            .withEndAction {
                binding.progressScrubberLayout.visibility = View.GONE
                binding.progressScrubberLayout.alpha = 1f
                seekPillStartMs = 0L
            }
            .start()
    }

    private val isPipSupported by lazy {
        // Check if device has PiP feature
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            return@lazy false
        }

        // Check if PiP is enabled for the app
        val appOps = getSystemService(APP_OPS_SERVICE) as AppOpsManager?
        appOps?.checkOpNoThrow(
            AppOpsManager.OPSTR_PICTURE_IN_PICTURE,
            Process.myUid(),
            packageName,
        ) == AppOpsManager.MODE_ALLOWED
    }

    private val handler = Handler(Looper.getMainLooper())

    /** How long the overlay stays up, from the player settings; 0 means it never hides itself. */
    private var overlayTimeoutMs = 5000L

    private val hidePlayerControlsAction = Runnable { hidePlayerControls() }

    /**
     * Keyboard playback control: space toggles play/pause, arrows seek by the configured step,
     * ctrl+arrows switch media items and shift+arrows switch chapters.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val keyCode = event.keyCode
        if (keyCode == KeyEvent.KEYCODE_F) {
            // Sheets keep their own key handling, so a typed "f" never toggles the picture behind
            // them.
            if (isPlayerSheetOpen()) return super.dispatchKeyEvent(event)
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                toggleKeyboardZoom()
            }
            return true
        }
        if (keyCode == KeyEvent.KEYCODE_G) {
            if (isPlayerSheetOpen()) return super.dispatchKeyEvent(event)
            // Held down it boosts the speed, released it drops back, the same gesture the finger
            // long press does.
            if (event.action == KeyEvent.ACTION_DOWN) {
                if (event.repeatCount == 0) playerGestureHelper?.startKeyboardSpeedBoost()
            } else {
                playerGestureHelper?.stopKeyboardSpeedBoost()
            }
            return true
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (isPlayerSheetOpen()) return super.dispatchKeyEvent(event)
            // Volume on the arrows, which otherwise only walk focus through the controls. Held
            // keys repeat, and that is the expected way to turn the volume up or down.
            if (event.action == KeyEvent.ACTION_DOWN) {
                playerGestureHelper?.stepKeyboardVolume(up = keyCode == KeyEvent.KEYCODE_DPAD_UP)
            }
            return true
        }
        if (keyCode == KeyEvent.KEYCODE_M) {
            if (isPlayerSheetOpen()) return super.dispatchKeyEvent(event)
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                playerGestureHelper?.toggleKeyboardMute()
            }
            return true
        }
        if (keyCode == KeyEvent.KEYCODE_C) {
            if (isPlayerSheetOpen()) return super.dispatchKeyEvent(event)
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                toggleKeyboardSubtitles()
            }
            return true
        }
        val isPlayPause =
            keyCode == KeyEvent.KEYCODE_SPACE || keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        val direction =
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT,
                KeyEvent.KEYCODE_SYSTEM_NAVIGATION_LEFT -> -1
                KeyEvent.KEYCODE_DPAD_RIGHT,
                KeyEvent.KEYCODE_SYSTEM_NAVIGATION_RIGHT -> 1
                else -> 0
            }
        if (!isPlayPause && direction == 0) {
            // Focus never walks the controls, so the keys that would only move focus there are
            // swallowed instead of popping media3's controller over the video. Sheets keep theirs.
            if (isFocusNavigationKey(keyCode) && !isPlayerSheetOpen()) return true
            return super.dispatchKeyEvent(event)
        }

        val isDown = event.action == KeyEvent.ACTION_DOWN
        if (isPlayPause) {
            // One physical press stays one toggle. Some keyboards report a held key as a stream of
            // fresh presses instead of repeats, so the key-up - not the repeat count - ends a
            // press.
            if (isDown) {
                if (!playPauseKeyHeld && event.repeatCount == 0) toggleKeyboardPlayback()
                playPauseKeyHeld = true
            } else {
                playPauseKeyHeld = false
            }
            return true
        }

        if (event.isCtrlPressed) {
            if (isDown && event.repeatCount == 0) switchKeyboardMediaItem(direction)
            return true
        }
        if (event.isShiftPressed) {
            if (isDown && event.repeatCount == 0) switchKeyboardChapter(direction)
            return true
        }

        // Holding an arrow key repeats, which is the expected way to seek further.
        if (isDown) seekFromKeyboard(direction)
        return true
    }

    private fun toggleKeyboardPlayback() {
        val player = viewModel.player
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_ENDED) player.seekTo(0L)
            player.play()
        }
    }

    private fun seekFromKeyboard(direction: Int) {
        val player = viewModel.player
        // The whole burst reads as one jump: the start is taken once, and every press until the
        // OSD appears counts into the same offset.
        val start = if (seekPillStartMs != 0L) seekPillStartMs else player.currentPosition
        if (player.isKeyframeSeeking) {
            // Keyframe mode has no step size: one press is one keyframe.
            player.seekToKeyframe(direction)
        } else {
            val step =
                appPreferences
                    .getValue(
                        if (direction > 0) appPreferences.playerSeekForwardIncStep
                        else appPreferences.playerSeekBackIncStep
                    )
                    .toLongOrNull()
                    ?.coerceAtLeast(0L) ?: 5_000L
            if (step == 0L) return
            player.seekBy(direction * step)
        }
        seekPillStartMs = start
        scheduleSeekPill(start)
    }

    private fun switchKeyboardMediaItem(direction: Int) {
        val player = viewModel.player
        val moved =
            if (direction > 0) {
                if (player.hasNextMediaItem()) {
                    player.seekToNextMediaItem()
                    true
                } else {
                    false
                }
            } else {
                if (player.hasPreviousMediaItem()) {
                    player.seekToPreviousMediaItem()
                    true
                } else {
                    false
                }
            }
        if (!moved) {
            showPlayerOverlayMessage(
                getString(
                    if (direction > 0) R.string.player_no_next_item
                    else R.string.player_no_previous_item
                )
            )
        }
    }

    private fun switchKeyboardChapter(direction: Int) {
        if (!hasChapters) {
            showPlayerOverlayMessage(getString(R.string.player_no_chapters))
            return
        }
        val chapter =
            if (direction > 0) viewModel.seekToNextChapter() else viewModel.seekToPreviousChapter()
        chapter?.name?.takeIf { it.isNotBlank() }?.let(::showPlayerOverlayMessage)
    }

    /** Toggles the fill-the-screen zoom, the same mode the pinch gesture switches between. */
    private fun toggleKeyboardZoom() {
        if (isControlsLocked || isVolumeBrightnessLocked) return
        val gestures = playerGestureHelper ?: return
        val fill = !gestures.isZoomEnabled
        gestures.updateZoomMode(fill)
        showPlayerOverlayMessage(
            getString(if (fill) R.string.player_zoom_fill else R.string.player_zoom_fit)
        )
    }

    /**
     * Turns the selected subtitle track off, and back on to the track it was on.
     *
     * The menu remembers the choice per item, so this goes through the same call. The index is
     * kept here because once subtitles are off there is no selected group left to read it from.
     */
    private fun toggleKeyboardSubtitles() {
        val player = viewModel.player
        val groups = player.currentTracks.groups.filter {
            it.type == C.TRACK_TYPE_TEXT && it.isSupported
        }
        val selected = groups.indexOfFirst { it.isSelected }
        if (selected >= 0) {
            keyboardSubtitleTrackIndex = selected
            viewModel.switchToTrack(C.TRACK_TYPE_TEXT, -1)
            showPlayerOverlayMessage(getString(R.string.player_subtitles_off))
            return
        }
        if (groups.isEmpty()) {
            showPlayerOverlayMessage(getString(R.string.track_none_subtitle))
            return
        }
        val index = keyboardSubtitleTrackIndex.coerceIn(0, groups.lastIndex)
        viewModel.switchToTrack(C.TRACK_TYPE_TEXT, index)
        showPlayerOverlayMessage(getString(R.string.player_subtitles_on))
    }

    /** Keys that only exist to walk focus through media3's controls. */
    private fun isFocusNavigationKey(keyCode: Int): Boolean =
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER -> true
            else -> false
        }

    /** True while one of the player's own sheets covers the video. */
    private fun isPlayerSheetOpen(): Boolean = playerSheetOverlays.any {
        findViewById<View>(it)?.isVisible == true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val itemId = UUID.fromString(intent.extras!!.getString("itemId"))
        val itemKind = intent.extras!!.getString("itemKind")
        val startFromBeginning = intent.extras!!.getBoolean("startFromBeginning")

        binding = ActivityPlayerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        binding.playerView.player = viewModel.player
        chapterBackButton = binding.playerView.findViewById(R.id.exo_rew)
        chapterForwardButton = binding.playerView.findViewById(R.id.exo_ffwd)
        chapterBackButton.setOnClickListener {
            if (!hasChapters) {
                showPlayerOverlayMessage(getString(R.string.player_no_chapters))
                return@setOnClickListener
            }
            viewModel.seekToPreviousChapter()?.let { chapter ->
                chapter.name?.takeIf { it.isNotBlank() }?.let(::showPlayerOverlayMessage)
            }
        }
        chapterForwardButton.setOnClickListener {
            if (!hasChapters) {
                showPlayerOverlayMessage(getString(R.string.player_no_chapters))
                return@setOnClickListener
            }
            viewModel.seekToNextChapter()?.let { chapter ->
                chapter.name?.takeIf { it.isNotBlank() }?.let(::showPlayerOverlayMessage)
            }
        }

        mediaPreviousButton = binding.playerView.findViewById(R.id.exo_prev)
        mediaNextButton = binding.playerView.findViewById(R.id.exo_next)
        mediaPreviousButton.setOnClickListener {
            val player = viewModel.player
            if (!player.hasPreviousMediaItem()) {
                showPlayerOverlayMessage(getString(R.string.player_no_previous_item))
            } else {
                player.seekToPreviousMediaItem()
            }
        }
        mediaNextButton.setOnClickListener {
            val player = viewModel.player
            if (!player.hasNextMediaItem()) {
                showPlayerOverlayMessage(getString(R.string.player_no_next_item))
            } else {
                player.seekToNextMediaItem()
            }
        }
        // PlayerControlView updates these on progress changes, so apply the action availability on
        // every frame. Disabled buttons should actually be disabled, not just dimmed.
        binding.playerView.viewTreeObserver.addOnPreDrawListener {
            val player = viewModel.player
            val hasNext = runCatching { player.hasNextMediaItem() }.getOrDefault(false)
            val hasPrevious = runCatching { player.hasPreviousMediaItem() }.getOrDefault(false)
            mediaNextButton.isEnabled = hasNext
            mediaPreviousButton.isEnabled = hasPrevious
            mediaNextButton.imageAlpha = 255
            mediaPreviousButton.imageAlpha = 255
            mediaNextButton.alpha = if (hasNext) 1f else 0.38f
            mediaPreviousButton.alpha = if (hasPrevious) 1f else 0.38f
            chapterBackButton.isEnabled = hasChapters
            chapterForwardButton.isEnabled = hasChapters
            chapterBackButton.imageAlpha = 255
            chapterForwardButton.imageAlpha = 255
            chapterBackButton.alpha = if (hasChapters) 1f else 0.38f
            chapterForwardButton.alpha = if (hasChapters) 1f else 0.38f
            true
        }
        // How long the overlay stays up before hiding itself ("Never" is stored as -1). The fade
        // does the hiding, so media3's own timeout is off and this drives it instead.
        overlayTimeoutMs =
            (appPreferences.getValue(appPreferences.playerControlsTimeout).toIntOrNull() ?: 5000)
                .coerceAtLeast(0)
                .toLong()
        binding.playerView.controllerShowTimeoutMs = 0
        binding.playerView.setControllerVisibilityListener(
            PlayerView.ControllerVisibilityListener { visibility ->
                playerControlsVisible.value = visibility != View.GONE
                positionStatsPanel(controlsVisible = visibility != View.GONE)
                if (visibility == View.GONE) {
                    hideSystemUI()
                } else {
                    // Every show fades, whether it came from a tap or from media3 itself.
                    fadePlayerControlsIn()
                    schedulePlayerControlsHide()
                }
            }
        )
        // The controller starts out visible in the layout, which is not a visibility change, so the
        // clock for its first hide is started here.
        schedulePlayerControlsHide()
        viewModel.player.addListener(controlsClockListener)

        val playerControls = binding.playerView.findViewById<View>(R.id.player_controls)
        val lockedControls = binding.playerView.findViewById<View>(R.id.locked_player_view)

        isControlsLocked = false
        isVolumeBrightnessLocked = false

        // The player always hides the system bars, so it only ever reserves the display cutout,
        // never the status-bar height.
        configureInsets(playerControls)
        configureInsets(lockedControls)

        playerGestureHelper =
            PlayerGestureHelper(
                appPreferences,
                this,
                binding.playerView,
                getSystemService(AUDIO_SERVICE) as AudioManager,
            )

        binding.playerView.findViewById<View>(R.id.back_button).setOnClickListener {
            finishPlayback()
        }

        val videoNameTextView = binding.playerView.findViewById<TextView>(R.id.video_name)
        // The overlay logo is the same Compose title component used everywhere else, so it gets
        // the identical crop and sizing rule instead of a second, fragile ImageView path.
        val videoLogoView = binding.playerView.findViewById<ComposeView>(R.id.video_logo)
        // The logo is a share of the same limited column that holds the overview text, not of the
        // screen. This keeps the two line groups visually related.
        val overviewWidthPx =
            (resources.displayMetrics.widthPixels * OVERVIEW_WIDTH_FRACTION).toInt()
        val overlayLogoWidth =
            (overviewWidthPx * OVERLAY_LOGO_CONTAINER_FRACTION / resources.displayMetrics.density)
                .dp
        val overlayTextWidth = (overviewWidthPx / resources.displayMetrics.density).dp
        val overlayLogoUri = mutableStateOf<String?>(null)
        val overlayLogoTitle = mutableStateOf("")
        videoLogoView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnDetachedFromWindow
        )
        videoLogoView.setContent {
            val logoUri = overlayLogoUri.value?.let { android.net.Uri.parse(it) }
            FindroidTheme {
                ItemTitle(
                    title = overlayLogoTitle.value,
                    logoUri = logoUri,
                    compact = true,
                    alignStart = true,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                    widthDp = if (logoUri != null) overlayLogoWidth else overlayTextWidth,
                    capHeight = false,
                    wrapTextFallback = true,
                    fallbackTextStyle = MaterialTheme.typography.headlineMedium,
                )
            }
        }
        // The title line is full width; only the logo and the overview are constrained.
        videoNameTextView.maxWidth = resources.displayMetrics.widthPixels - 32
        val videoDescriptionScrollView =
            binding.playerView.findViewById<NestedScrollView>(R.id.video_description_scroll).apply {
                layoutParams = layoutParams.apply {
                    // The overview takes 70% of the screen width above the seekbar.
                    width = overviewWidthPx
                }
            }
        val videoDescriptionTextView =
            binding.playerView.findViewById<TextView>(R.id.video_description)
        val videoEpisodeNameTextView =
            binding.playerView.findViewById<TextView>(R.id.video_episode_name)

        // The wrapper scrolls longer text while taps still reach the TextView to toggle it.
        val overviewLineHeight =
            videoDescriptionTextView.lineHeight
                .coerceAtLeast((videoDescriptionTextView.textSize * 1.3f).toInt())
                .coerceAtLeast(1)
        val overviewMaxLines = if (resources.configuration.smallestScreenWidthDp >= 600) 8 else 6
        fun setOverviewHeight(height: Int) {
            videoDescriptionScrollView.layoutParams =
                videoDescriptionScrollView.layoutParams.apply { this.height = height }
        }
        fun measureOverviewHeight(maxLines: Int): Int {
            val width = videoDescriptionScrollView.width
            if (width <= 0) return overviewLineHeight * maxLines
            val textView = videoDescriptionTextView
            val oldMaxLines = textView.maxLines
            val oldEllipsize = textView.ellipsize
            textView.maxLines = maxLines
            textView.ellipsize = TextUtils.TruncateAt.END
            textView.measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
            )
            val measured = textView.measuredHeight.coerceAtLeast(overviewLineHeight)
            textView.maxLines = oldMaxLines
            textView.ellipsize = oldEllipsize
            textView.forceLayout()
            return measured
        }
        setOverviewHeight(overviewLineHeight * OVERVIEW_MIN_LINES)

        var descriptionExpanded = false
        val overviewAnimator = ValueAnimator()
        overviewAnimator.addListener(
            object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (!descriptionExpanded) {
                        videoDescriptionTextView.maxLines = OVERVIEW_MIN_LINES
                        videoDescriptionTextView.ellipsize = TextUtils.TruncateAt.END
                    }
                }
            }
        )
        videoDescriptionTextView.setOnClickListener {
            descriptionExpanded = !descriptionExpanded
            overviewAnimator.cancel()
            val from = videoDescriptionScrollView.layoutParams.height
            val to =
                if (descriptionExpanded) {
                    val measured =
                        measureOverviewHeight(overviewMaxLines)
                            .coerceAtMost(overviewLineHeight * overviewMaxLines)
                    videoDescriptionTextView.maxLines = Int.MAX_VALUE
                    videoDescriptionTextView.ellipsize = null
                    videoDescriptionScrollView.scrollTo(0, 0)
                    measured
                } else {
                    videoDescriptionScrollView.scrollTo(0, 0)
                    measureOverviewHeight(OVERVIEW_MIN_LINES)
                }
            overviewAnimator.setIntValues(from, to)
            overviewAnimator.duration = 200L
            overviewAnimator.interpolator = OverlayFadeInInterpolator
            overviewAnimator.removeAllUpdateListeners()
            overviewAnimator.addUpdateListener { anim ->
                setOverviewHeight(anim.animatedValue as Int)
            }
            overviewAnimator.start()
        }

        val playerMenuButton = binding.playerView.findViewById<ImageButton>(R.id.btn_player_menu)
        val btnEpisodes = binding.playerView.findViewById<ImageButton>(R.id.btn_episodes)
        val btnInfo = binding.playerView.findViewById<ImageButton>(R.id.btn_info)
        playerTimeRight = binding.playerView.findViewById(R.id.player_time_right)
        playerTimePosition = binding.playerView.findViewById(R.id.exo_position)
        playPauseButton = binding.playerView.findViewById(R.id.exo_play_pause)
        resumeLoadingIndicator =
            binding.playerView.findViewById<ComposeView>(R.id.play_pause_loading).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
                setContent {
                    FindroidTheme {
                        AppRotatingLoader(
                            modifier = Modifier.size(40.dp),
                            color = Color.White,
                        )
                    }
                }
            }
        val pipButton = binding.playerView.findViewById<ImageButton>(R.id.btn_pip)
        val statsButton = binding.playerView.findViewById<ImageButton>(R.id.btn_stats)
        binding.playerView.findViewById<ImageButton>(R.id.btn_player_settings).setOnClickListener {
            openPlayerSettings()
        }
        val lockButton = binding.playerView.findViewById<ImageButton>(R.id.btn_lockview)
        val gestureLockButton = binding.playerView.findViewById<ImageButton>(R.id.btn_gesture_lock)
        val unlockButton = binding.playerView.findViewById<ImageButton>(R.id.btn_unlock)

        // Sheets are 30% of the screen width, but never narrower than 400dp.
        val sheetWidth =
            max(
                (resources.displayMetrics.widthPixels * 0.30f).toInt(),
                (400 * resources.displayMetrics.density).toInt(),
            )

        // Episodes sheet
        val episodesOverlay = findViewById<FrameLayout>(R.id.player_episodes_overlay)
        val episodesScrim = findViewById<View>(R.id.player_episodes_scrim)
        val episodesPanel = findViewById<View>(R.id.player_episodes_panel)
        val episodesList = findViewById<ListView>(R.id.player_episodes_list)
        episodesPanel.layoutParams = episodesPanel.layoutParams.apply { width = sheetWidth }

        // Header (backdrop + title + metadata + description) and the "Other episodes" label scroll
        // with the list, so they don't eat the space left for the episodes.
        val episodesHeaderComposeView = findViewById<ComposeView>(R.id.player_episodes_header)
        val episodesTitle = findViewById<TextView>(R.id.player_episodes_title)
        episodesList.addScrollableHeader(episodesHeaderComposeView)
        episodesList.addScrollableHeader(episodesTitle)
        setMediaHeaderContent(episodesHeaderComposeView)

        val episodeAdapter =
            PlayerEpisodeAdapter(this) { entry ->
                viewModel.selectEpisode(entry.itemId)
                hideOptionsSheet(episodesOverlay, episodesPanel, episodesScrim)
            }
        episodesList.adapter = episodeAdapter
        episodesScrim.setOnClickListener {
            hideOptionsSheet(episodesOverlay, episodesPanel, episodesScrim)
        }
        btnEpisodes.setOnClickListener {
            showOptionsSheet(episodesOverlay, episodesPanel, episodesScrim)
        }

        // Media detail sheet
        val detailOverlay = findViewById<FrameLayout>(R.id.player_detail_overlay)
        val detailScrim = findViewById<View>(R.id.player_detail_scrim)
        val detailPanel = findViewById<View>(R.id.player_detail_panel)
        detailPanel.layoutParams = detailPanel.layoutParams.apply { width = sheetWidth }

        val detailComposeView = findViewById<ComposeView>(R.id.player_detail_compose)
        setDetailComposeContent(detailComposeView) { MediaDetailContent(it) }

        detailScrim.setOnClickListener { hideOptionsSheet(detailOverlay, detailPanel, detailScrim) }
        btnInfo.setOnClickListener { showOptionsSheet(detailOverlay, detailPanel, detailScrim) }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    var lastOverview: String? = null
                    var lastQueue: List<PlayerQueueEntry> = emptyList()
                    var lastQueueItemId: UUID? = null
                    var lastQueueKind: PlayerQueueKind? = null
                    viewModel.uiState.collect { uiState ->
                        Timber.d("$uiState")
                        uiState.apply {
                            // Title (logo image when available, else text fallback)
                            Timber.d("Player overlay logo: %s", currentItemLogo)
                            // No logo: ItemTitle itself falls back to the serif title text,
                            // matching the backdrop detail header.
                            overlayLogoUri.value = currentItemLogo
                            overlayLogoTitle.value = currentItemTitle
                            videoNameTextView.isVisible = true
                            videoLogoView.isVisible = true
                            videoNameTextView.text = currentItemSecondary

                            // Episode name (episodes only), shown above the overview
                            // The title line already carries the season/episode context.
                            videoEpisodeNameTextView.isVisible = false

                            // Description
                            val overviewChanged = currentItemOverview != lastOverview
                            if (overviewChanged) {
                                lastOverview = currentItemOverview
                                descriptionExpanded = false
                                overviewAnimator.cancel()
                                videoDescriptionScrollView.scrollTo(0, 0)
                                videoDescriptionTextView.maxLines = OVERVIEW_MIN_LINES
                                videoDescriptionTextView.ellipsize = TextUtils.TruncateAt.END
                                setOverviewHeight(overviewLineHeight * OVERVIEW_MIN_LINES)
                            }
                            videoDescriptionTextView.text = currentItemOverview
                            videoDescriptionScrollView.isVisible =
                                !currentItemOverview.isNullOrBlank()
                            if (overviewChanged) {
                                videoDescriptionScrollView.post {
                                    if (!descriptionExpanded) {
                                        setOverviewHeight(measureOverviewHeight(OVERVIEW_MIN_LINES))
                                    }
                                }
                            }

                            // Trickplay
                            previewScrubListener?.let { it.currentTrickplay = currentTrickplay }

                            playerGestureHelper?.let { it.currentTrickplay = currentTrickplay }

                            // Chapters
                            hasChapters = currentChapters.size > 1
                            val timeBar = findViewById<DefaultTimeBar>(R.id.exo_progress)
                            if (timeBar is RoundedTimeBar) {
                                timeBar.setChapterMarkers(
                                    if (currentChapters.isEmpty()) {
                                        LongArray(0)
                                    } else {
                                        LongArray(currentChapters.size) { index ->
                                            currentChapters[index].startPosition
                                        }
                                    }
                                )
                            }

                            // File Loaded
                            if (fileLoaded) {
                                playerMenuButton.isEnabled = true
                                lockButton.isEnabled = true
                                gestureLockButton.isEnabled = true
                                btnEpisodes.isEnabled = true
                                btnInfo.isEnabled = true
                                pipButton.isEnabled = true
                                statsButton.isEnabled = true
                            }

                            // The content sheet only exists when there is something to switch to:
                            // other episodes, the parts of a multi-part video, or collection items.
                            btnEpisodes.isVisible = currentQueue.size > 1
                            if (queueKind != lastQueueKind) {
                                lastQueueKind = queueKind
                                episodesTitle.setText(
                                    when (queueKind) {
                                        PlayerQueueKind.PARTS -> R.string.player_queue_parts
                                        PlayerQueueKind.COLLECTION ->
                                            R.string.player_queue_collection
                                        else -> R.string.other_episodes
                                    }
                                )
                            }
                            if (
                                currentQueue != lastQueue || currentQueueItemId != lastQueueItemId
                            ) {
                                lastQueue = currentQueue
                                lastQueueItemId = currentQueueItemId
                                episodeAdapter.submit(currentQueue, currentQueueItemId)
                            }

                            // Media detail sheet follows the current item.
                            detailItemId.value = currentItemId
                            detailItemIsEpisode.value = currentItemIsEpisode
                        }
                    }
                }

                launch {
                    viewModel.eventsChannelFlow.collect { event ->
                        when (event) {
                            is PlayerEvents.NavigateBack -> finishPlayback()
                            is PlayerEvents.IsPlayingChanged -> {
                                if (event.isPlaying) {
                                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                                } else {
                                    window.clearFlags(
                                        WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                                    )
                                }

                                try {
                                    setPictureInPictureParams(pipParams(event.isPlaying))
                                } catch (_: IllegalArgumentException) {}
                            }
                        }
                    }
                }

                launch {
                    while (true) {
                        viewModel.updatePlaybackProgress()
                        delay(5000L)
                    }
                }

                launch {
                    while (true) {
                        updatePlayerTimeRight()
                        delay(1000L)
                    }
                }
            }
        }

        playerMenuButton.isEnabled = false

        lockButton.isEnabled = false

        gestureLockButton.isEnabled = false

        btnEpisodes.isEnabled = false

        btnInfo.isEnabled = false

        statsButton.isEnabled = false

        if (isPipSupported) {
            pipButton.isEnabled = false
        } else {
            val pipSpace = binding.playerView.findViewById<Space>(R.id.space_pip)
            pipButton.isVisible = false
            pipSpace.isVisible = false
        }

        if (!appPreferences.getValue(appPreferences.playerStats)) {
            val statsSpace = binding.playerView.findViewById<Space>(R.id.space_stats)
            statsButton.isVisible = false
            statsSpace.isVisible = false
        }

        val optionsOverlay = findViewById<FrameLayout>(R.id.player_options_overlay)
        val optionsScrim = findViewById<View>(R.id.player_options_scrim)
        val optionsPanel = findViewById<View>(R.id.player_options_panel)
        optionsPanel.layoutParams = optionsPanel.layoutParams.apply { width = sheetWidth }
        val optionsTabs = findViewById<TabLayout>(R.id.player_options_tabs)
        val optionsTabsContainer = findViewById<View>(R.id.player_options_tabs_container)
        val optionsList = findViewById<ListView>(R.id.player_options_list)
        val optionsOffset = findViewById<ComposeView>(R.id.player_options_offset)

        // Header (backdrop + title + metadata + description) and the tab row scroll with the list,
        // so they don't eat the space left for the audio/subtitle/speed items.
        val optionsHeaderComposeView = findViewById<ComposeView>(R.id.player_options_header)
        optionsList.addScrollableHeader(optionsHeaderComposeView)
        optionsList.addScrollableHeader(optionsTabsContainer)
        optionsList.addScrollableHeader(optionsOffset)
        setMediaHeaderContent(optionsHeaderComposeView)

        lateinit var menuAdapter: PlayerMenuAdapter
        menuAdapter =
            PlayerMenuAdapter(this) { position ->
                when (optionsTabs.selectedTabPosition) {
                    0 -> viewModel.switchToTrack(C.TRACK_TYPE_AUDIO, position - 1)
                    1 -> viewModel.switchToTrack(C.TRACK_TYPE_TEXT, position - 1)
                    2 -> viewModel.selectSpeed(playerSpeeds[position])
                    4 -> viewModel.selectBitrate(bitrateOptions().getOrNull(position))
                }
                // Keep the sheet open so several changes can be made in a row. Reflect the choice
                // immediately, then resync with the player once it has applied the change.
                menuAdapter.select(position)
                optionsList.postDelayed(
                    { menuAdapter.submit(optionsItems(optionsTabs.selectedTabPosition)) },
                    250L,
                )
            }
        optionsList.adapter = menuAdapter
        optionsTabs.addTab(optionsTabs.newTab().setText(R.string.player_menu_tab_audio))
        optionsTabs.addTab(optionsTabs.newTab().setText(R.string.player_menu_tab_subtitles))
        optionsTabs.addTab(optionsTabs.newTab().setText(R.string.player_menu_tab_speed))
        optionsTabs.addTab(optionsTabs.newTab().setText(R.string.player_menu_tab_offset))
        optionsTabs.addTab(optionsTabs.newTab().setText(R.string.player_menu_tab_bitrate))
        val selectedOptionsTab = androidx.compose.runtime.mutableStateOf(0)
        optionsOffset.setContent {
            FindroidTheme {
                when (selectedOptionsTab.value) {
                    3 ->
                        SubtitleOffsetControl(
                            initialDelaySeconds = viewModel.subtitleDelaySeconds,
                            onDelayChange = { seconds ->
                                viewModel.setSubtitleDelay(seconds)
                                showPlayerOverlayMessage(
                                    getString(
                                        R.string.player_subtitle_offset_value,
                                        formatSubtitleOffset(seconds),
                                    )
                                )
                            },
                        )
                }
            }
        }
        optionsTabs.addOnTabSelectedListener(
            object : TabLayout.OnTabSelectedListener {
                override fun onTabSelected(tab: TabLayout.Tab) {
                    selectedOptionsTab.value = tab.position
                    menuAdapter.submit(optionsItems(tab.position))
                }

                override fun onTabUnselected(tab: TabLayout.Tab) = Unit

                override fun onTabReselected(tab: TabLayout.Tab) = Unit
            }
        )
        optionsScrim.setOnClickListener {
            hideOptionsSheet(optionsOverlay, optionsPanel, optionsScrim)
        }

        playerMenuButton.setOnClickListener {
            menuAdapter.submit(optionsItems(optionsTabs.selectedTabPosition))
            showOptionsSheet(optionsOverlay, optionsPanel, optionsScrim)
        }

        val exoPlayerControlView = findViewById<FrameLayout>(R.id.player_controls)
        val lockedLayout = findViewById<FrameLayout>(R.id.locked_player_view)

        gestureLockButton.isVisible =
            appPreferences.getValue(appPreferences.playerGesturesVolume) ||
                appPreferences.getValue(appPreferences.playerGesturesBrightness) ||
                appPreferences.getValue(appPreferences.playerGesturesZoom)
        gestureLockButton.setOnClickListener {
            isVolumeBrightnessLocked = !isVolumeBrightnessLocked
            gestureLockButton.setImageResource(
                if (isVolumeBrightnessLocked) CoreR.drawable.ic_mouse_off
                else CoreR.drawable.ic_mouse
            )
            showPlayerOverlayMessage(
                getString(
                    if (isVolumeBrightnessLocked) R.string.player_gestures_locked
                    else R.string.player_gestures_unlocked
                )
            )
        }

        lockButton.setOnClickListener {
            exoPlayerControlView.visibility = View.GONE
            lockedLayout.visibility = View.VISIBLE
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
            isControlsLocked = true
            showPlayerOverlayMessage(getString(R.string.player_screen_locked))
        }

        unlockButton.setOnClickListener {
            exoPlayerControlView.visibility = View.VISIBLE
            lockedLayout.visibility = View.GONE
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            isControlsLocked = false
            isVolumeBrightnessLocked = false
            gestureLockButton.setImageResource(CoreR.drawable.ic_mouse)
            showPlayerOverlayMessage(getString(R.string.player_screen_unlocked))
        }

        pipButton.setOnClickListener { pictureInPicture() }

        // Playback statistics: mpv's own counters in a panel below the top row of controls. The
        // panel runs its own polling loop, so mpv is only read while the panel is on screen.
        val statsComposeView = findViewById<ComposeView>(R.id.player_stats_compose)
        statsComposeView.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnDetachedFromWindow
        )
        statsComposeView.setContent {
            val streamInfo by viewModel.streamInfo.collectAsStateWithLifecycle()
            FindroidTheme {
                if (showStats.value && !statsSuppressed.value) {
                    PlayerStatsPanel(
                        loadStats = { viewModel.player.playbackStats() },
                        streamInfo = streamInfo,
                        onRefreshStream = { viewModel.refreshStreamInfo() },
                    )
                }
            }
        }
        statsButton.setOnClickListener {
            showStats.value = !showStats.value
            statsComposeView.isVisible = showStats.value
            // Toggling the panel on while the controls are up places it below them immediately.
            positionStatsPanel(playerControlsVisible.value, animate = false)
        }
        // The controls start out visible, so the panel starts below them without a slide.
        positionStatsPanel(controlsVisible = true, animate = false)

        // Set marker color
        val timeBar = binding.playerView.findViewById<DefaultTimeBar>(R.id.exo_progress)

        if (timeBar is RoundedTimeBar) {
            timeBar.setPreciseSeeking(
                appPreferences.getValue(appPreferences.playerPreciseSeeking)
            ) { position ->
                viewModel.player.seekTo(position)
            }
        }

        if (appPreferences.getValue(appPreferences.playerTrickplay)) {
            val imagePreview = binding.playerView.findViewById<ImageView>(R.id.image_preview)
            previewScrubListener = PreviewScrubListener(imagePreview, timeBar, viewModel.player)

            timeBar.addListener(previewScrubListener!!)
        }

        viewModel.initializePlayer(
            itemId = itemId,
            itemKind = itemKind ?: "",
            startFromBeginning = startFromBeginning,
            shuffle = intent.getBooleanExtra("shuffle", false),
        )
        hideSystemUI()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)

        val itemId = UUID.fromString(intent.extras!!.getString("itemId"))
        val itemKind = intent.extras!!.getString("itemKind")
        val startFromBeginning = intent.extras!!.getBoolean("startFromBeginning")

        viewModel.initializePlayer(
            itemId = itemId,
            itemKind = itemKind ?: "",
            startFromBeginning = startFromBeginning,
            shuffle = intent.extras!!.getBoolean("shuffle"),
        )
    }

    private fun openPlayerSettings() {
        resumePlaybackAfterSettings =
            viewModel.player.playWhenReady && viewModel.player.playbackState != Player.STATE_ENDED
        returnFromSettings = true
        waitingForPlayableResume = false
        setResumeLoading(false)
        viewModel.player.pause()
        startActivity(Intent(this, PlayerSettingsActivity::class.java))
    }

    override fun onResume() {
        super.onResume()
        if (!returnFromSettings) return
        returnFromSettings = false
        if (!resumePlaybackAfterSettings) return

        when (viewModel.player.playbackState) {
            Player.STATE_READY -> resumeSettingsPlayback()
            Player.STATE_ENDED -> resumePlaybackAfterSettings = false
            else -> {
                // Wait for the player to actually become ready again. No fixed delay: the loader
                // stays up until the player reports STATE_READY.
                waitingForPlayableResume = true
                setResumeLoading(true)
            }
        }
    }

    private fun resumeSettingsPlayback() {
        waitingForPlayableResume = false
        resumePlaybackAfterSettings = false
        setResumeLoading(false)
        viewModel.playWhenReady = true
        viewModel.player.playWhenReady = true
    }

    private fun setResumeLoading(visible: Boolean) {
        if (!::resumeLoadingIndicator.isInitialized || !::playPauseButton.isInitialized) return
        resumeLoadingIndicator.isVisible = visible
        // Match the pull-to-refresh indicator: transparent container with a white loader.
        playPauseButton.imageAlpha = if (visible) 0 else 255
        playPauseButton.backgroundTintList =
            ColorStateList.valueOf(
                if (visible) android.graphics.Color.TRANSPARENT else android.graphics.Color.WHITE
            )
    }

    private fun finishPlayback() {
        try {
            viewModel.player.clearVideoSurfaceView(
                binding.playerView.videoSurfaceView as SurfaceView
            )
        } catch (e: Exception) {
            Timber.e(e)
        }
        finish()
    }

    private fun pipParams(
        enableAutoEnter: Boolean = viewModel.player.isPlaying
    ): PictureInPictureParams {
        val displayAspectRatio = Rational(binding.playerView.width, binding.playerView.height)

        val aspectRatio =
            binding.playerView.player?.videoSize?.let {
                Rational(
                    it.width.coerceAtMost((it.height * 2.39f).toInt()),
                    it.height.coerceAtMost((it.width * 2.39f).toInt()),
                )
            }

        val sourceRectHint =
            if (displayAspectRatio < aspectRatio!!) {
                val space =
                    ((binding.playerView.height -
                            (binding.playerView.width.toFloat() / aspectRatio.toFloat())) / 2)
                        .toInt()
                Rect(
                    0,
                    space,
                    binding.playerView.width,
                    (binding.playerView.width.toFloat() / aspectRatio.toFloat()).toInt() + space,
                )
            } else {
                val space =
                    ((binding.playerView.width -
                            (binding.playerView.height.toFloat() * aspectRatio.toFloat())) / 2)
                        .toInt()
                Rect(
                    space,
                    0,
                    (binding.playerView.height.toFloat() * aspectRatio.toFloat()).toInt() + space,
                    binding.playerView.height,
                )
            }

        val builder =
            PictureInPictureParams.Builder()
                .setAspectRatio(aspectRatio)
                .setSourceRectHint(sourceRectHint)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(enableAutoEnter)
        }

        return builder.build()
    }

    private fun pictureInPicture() {
        if (!isPipSupported) {
            return
        }

        try {
            enterPictureInPictureMode(pipParams())
        } catch (_: IllegalArgumentException) {}
    }

    /** Sets up [composeView] with the shared media header content. */
    private fun setMediaHeaderContent(composeView: ComposeView) {
        setDetailComposeContent(composeView) { MediaDetailHeader(it) }
    }

    /**
     * Shared Compose setup for the player's media sheets: provides the theme, backdrop ratios and
     * the loaded media detail, then renders [content].
     */
    private fun setDetailComposeContent(
        composeView: ComposeView,
        content: @Composable (MediaDetailState) -> Unit,
    ) {
        composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        composeView.setContent {
            val detailState by detailViewModel.state.collectAsStateWithLifecycle()
            val itemId = detailItemId.value
            val isEpisode = detailItemIsEpisode.value
            LaunchedEffect(itemId, isEpisode) {
                if (itemId != null) {
                    detailViewModel.load(itemId, isEpisode)
                }
            }
            FindroidTheme {
                CompositionLocalProvider(LocalBackdropRatios provides BackdropRatios()) {
                    content(detailState)
                }
            }
        }
    }

    private fun optionsItems(tab: Int): List<PlayerMenuItem> =
        when (tab) {
            0 -> trackItems(C.TRACK_TYPE_AUDIO, CoreR.drawable.ic_speaker)
            1 -> trackItems(C.TRACK_TYPE_TEXT, CoreR.drawable.ic_case_sensitive)
            2 ->
                playerSpeeds.mapIndexed { index, speed ->
                    PlayerMenuItem(
                        title = playerSpeedTexts[index],
                        subtitle =
                            getString(
                                when {
                                    speed < 1f -> R.string.speed_slower
                                    speed > 1f -> R.string.speed_faster
                                    else -> R.string.speed_normal
                                }
                            ),
                        selected = speed == viewModel.playbackSpeed,
                        iconRes = CoreR.drawable.ic_clock,
                    )
                }
            4 -> bitrateItems()
            else -> emptyList()
        }

    private fun bitrateOptions(): List<Int?> {
        val state = viewModel.uiState.value
        val source = state.currentMediaBitrate
        if (state.isLocalSource || source == null || source <= 0) return listOf(null)
        return listOf<Int?>(null) + playerBitrates.filter { it < source }.sortedDescending()
    }

    private fun bitrateItems(): List<PlayerMenuItem> {
        val state = viewModel.uiState.value
        val sourceBitrate = state.currentMediaBitrate
        return bitrateOptions().map { cap ->
            PlayerMenuItem(
                title =
                    if (cap == null) getString(R.string.player_bitrate_original)
                    else formatBitrate(cap),
                subtitle =
                    when {
                        cap != null -> null
                        state.isLocalSource -> getString(R.string.player_bitrate_local)
                        sourceBitrate != null -> formatBitrate(sourceBitrate)
                        else -> null
                    },
                selected = cap == state.selectedBitrateCap,
                iconRes = CoreR.drawable.ic_airplay,
            )
        }
    }

    private fun formatBitrate(bps: Int): String {
        val kbps = (bps / 1000).coerceAtLeast(1)
        return if (kbps >= 1000) {
            val mbps = kbps / 1000f
            val text =
                if (mbps % 1f == 0f) mbps.toInt().toString()
                else String.format(Locale.US, "%.1f", mbps)
            getString(R.string.player_stats_mbps, text)
        } else {
            getString(R.string.player_stats_kbps, kbps.toString())
        }
    }

    private fun trackItems(type: @C.TrackType Int, iconRes: Int): List<PlayerMenuItem> {
        val groups =
            viewModel.player.currentTracks.groups.filter { it.type == type && it.isSupported }

        val items = mutableListOf<PlayerMenuItem>()
        items.add(
            PlayerMenuItem(
                title = getString(CoreR.string.none),
                subtitle =
                    getString(
                        if (type == C.TRACK_TYPE_AUDIO) R.string.track_none_audio
                        else R.string.track_none_subtitle
                    ),
                selected = groups.none { it.isSelected },
                iconRes = iconRes,
            )
        )
        groups.forEachIndexed { index, group ->
            val format = group.mediaTrackGroup.getFormat(0)
            val language = languageDisplayName(format.language)
            // Prefer the structured language name; fall back to the source label only when the
            // language is unknown.
            val title = language ?: format.label ?: "Track ${index + 1}"
            // The badge shows the simplified track format, which is always available.
            val badge = prettyCodec(format.codecs)
            // The source label carries details we cannot derive (e.g. "Songs only", "External").
            // Shown only when the language is known, since the label becomes the title otherwise;
            // falls back to a placeholder so every row keeps its second line.
            val label =
                format.label?.takeIf { it.isNotBlank() && language != null }
                    ?: getString(R.string.track_unknown)
            items.add(
                PlayerMenuItem(
                    title = title,
                    subtitle = label,
                    selected = group.isSelected,
                    iconRes = iconRes,
                    badge = badge,
                )
            )
        }
        return items
    }

    /**
     * Turns an ISO language code from the media metadata (e.g. "eng") into a display name (e.g.
     * "English"). Returns null for missing/unknown codes so callers can fall back.
     */
    private fun languageDisplayName(code: String?): String? {
        if (code.isNullOrBlank() || code.equals("und", ignoreCase = true)) return null
        val name = Locale.forLanguageTag(code).displayLanguage
        return if (name.isBlank() || name.equals(code, ignoreCase = true)) null else name
    }

    /**
     * Simplifies a raw codec string from the media (e.g. "hdmv_pgs_subtitle") into a short
     * lowercase label for the track badge (e.g. "pgs"). Unknown codecs are passed through.
     */
    private fun prettyCodec(codec: String?): String? {
        val value = codec?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
        return when (value) {
            "hdmv_pgs_subtitle",
            "pgssub" -> "pgs"
            "subrip" -> "srt"
            "ssa" -> "ass"
            "dvd_subtitle",
            "dvdsub" -> "vobsub"
            "eia_608" -> "cc"
            "mp4a" -> "aac"
            else -> value
        }
    }

    private fun showOptionsSheet(overlay: View, panel: View, scrim: View) {
        // Position the panel off-screen before its first visible frame. Doing this in a post()
        // briefly draws it at translationX = 0 (the "already open" flash) before the animation.
        panel.animate().cancel()
        scrim.animate().cancel()
        val sheetWidth = if (panel.layoutParams.width > 0) panel.layoutParams.width else panel.width
        panel.translationX = sheetWidth.toFloat()
        panel.alpha = 0.92f
        scrim.alpha = 0f
        overlay.visibility = View.VISIBLE
        panel
            .animate()
            .translationX(0f)
            .alpha(1f)
            .setDuration(SHEET_SHOW_DURATION_MS)
            .setInterpolator(android.view.animation.OvershootInterpolator(0.72f))
            .start()
        scrim
            .animate()
            .alpha(1f)
            .setDuration(220L)
            .setInterpolator(android.view.animation.DecelerateInterpolator())
            .start()
        hidePlayerControls()
    }

    private fun hideOptionsSheet(overlay: View, panel: View, scrim: View) {
        panel.animate().cancel()
        scrim.animate().cancel()
        val sheetWidth = if (panel.width > 0) panel.width else panel.layoutParams.width
        panel
            .animate()
            .translationX(sheetWidth.toFloat())
            .alpha(0.94f)
            .setDuration(SHEET_HIDE_DURATION_MS)
            .setInterpolator(android.view.animation.AccelerateInterpolator())
            .withEndAction {
                overlay.visibility = View.GONE
                panel.alpha = 1f
            }
            .start()
        scrim
            .animate()
            .alpha(0f)
            .setDuration(160L)
            .setInterpolator(android.view.animation.AccelerateInterpolator())
            .start()
        // Leave the overlay hidden once the sheet closes; just restore its alpha so the next tap
        // brings it back in.
        val controller = binding.playerView.findViewById<View>(R.id.exo_controller)
        controller?.animate()?.cancel()
        controller?.alpha = 1f
        binding.playerView.hideController()
    }

    /**
     * Fades the player overlay (title, seek bar, buttons) in, and restarts its hide clock. Every
     * show goes through here so the overlay always arrives the same way.
     */
    internal fun showPlayerControls() {
        binding.playerView.showController()
        playerControlsVisible.value = true
        positionStatsPanel(controlsVisible = true)
        // media3 reports visibility changes only, and an overlay that is already visible does not
        // change, so the clock is restarted here as well as from the listener.
        schedulePlayerControlsHide()
    }

    /**
     * Slides the stats panel between its resting spot (12dp from the corner) and the spot below the
     * 48dp controls row (12 + 48 + 12dp). Animating the view's own translation keeps the panel
     * inside the parent instead of clipping it like a Compose offset would.
     */
    private fun positionStatsPanel(controlsVisible: Boolean, animate: Boolean = true) {
        val statsPanel = findViewById<View>(R.id.player_stats_compose) ?: return
        val target =
            if (controlsVisible) STATS_SHOWN_OFFSET_DP * resources.displayMetrics.density else 0f
        statsPanel.animate().cancel()
        if (!animate) {
            statsPanel.translationY = target
            return
        }
        statsPanel
            .animate()
            .translationY(target)
            .setDuration(OVERLAY_FADE_DURATION_MS)
            .setInterpolator(OverlayFadeInInterpolator)
            .start()
    }

    /**
     * Fades the overlay in, from nothing, so its first visible frame is not a full-opacity flash.
     */
    private fun fadePlayerControlsIn() {
        val controller = overlayController() ?: return
        controller.animate().cancel()
        controller.alpha = 0f
        controller
            .animate()
            .alpha(1f)
            .setDuration(OVERLAY_FADE_DURATION_MS)
            .setInterpolator(OverlayFadeInInterpolator)
            .start()
    }

    /**
     * Fades the player overlay out and only then hides it, so it goes slowly enough to read as one
     * movement. Used by the hide gesture and when a sheet takes the screen.
     */
    internal fun hidePlayerControls() {
        val controller = overlayController() ?: return
        handler.removeCallbacks(hidePlayerControlsAction)
        controller.animate().cancel()
        playerControlsVisible.value = false
        positionStatsPanel(controlsVisible = false)
        controller
            .animate()
            .alpha(0f)
            .setDuration(OVERLAY_FADE_DURATION_MS)
            .setInterpolator(OverlayFadeOutInterpolator)
            .withEndAction {
                binding.playerView.hideController()
                // Ready for the next fade in, which starts from nothing again.
                controller.alpha = 1f
            }
            .start()
    }

    /** Restarts the overlay's hide clock, for the interactions that should keep it up. */
    internal fun keepPlayerControlsVisible() = schedulePlayerControlsHide()

    private fun schedulePlayerControlsHide() {
        handler.removeCallbacks(hidePlayerControlsAction)
        if (overlayTimeoutMs > 0) {
            handler.postDelayed(hidePlayerControlsAction, overlayTimeoutMs)
        }
    }

    /**
     * Play and pause arrive from anywhere - a headset button, the keyboard, the media session - and
     * media3 shows the overlay for them without any touch. Restart the clock on those, so an
     * overlay that appears for a pause still leaves on its own.
     */
    private val controlsClockListener =
        object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (binding.playerView.isControllerFullyVisible) schedulePlayerControlsHide()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (!waitingForPlayableResume) return
                when (playbackState) {
                    Player.STATE_READY -> resumeSettingsPlayback()
                    Player.STATE_ENDED -> {
                        waitingForPlayableResume = false
                        resumePlaybackAfterSettings = false
                        setResumeLoading(false)
                    }
                }
            }
        }

    /** The whole overlay, faded in and out as one piece. */
    private fun overlayController(): View? = binding.playerView.findViewById(R.id.exo_controller)

    /**
     * Reparents [view] into this list as a non-selectable header so it scrolls together with the
     * rows. Must be called before the adapter is set.
     */
    private fun ListView.addScrollableHeader(view: View) {
        (view.parent as? ViewGroup)?.removeView(view)
        view.layoutParams =
            AbsListView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
        addHeaderView(view, null, false)
    }

    /** Briefly shows [message] in the same pill used for the seek/speed-up overlay. */
    internal fun showPlayerOverlayMessage(message: String) {
        seekPillStartMs = 0L
        // A message takes over the pill, so a seek that has not landed yet must not post over it.
        seekPillToken++
        binding.progressScrubberTrickplay.visibility = View.GONE
        binding.progressScrubberText.text = message
        binding.progressScrubberLayout.animate().cancel()
        binding.progressScrubberLayout.alpha = 0f
        binding.progressScrubberLayout.visibility = View.VISIBLE
        binding.progressScrubberLayout.animate().alpha(1f).setDuration(150L).start()
        binding.progressScrubberLayout.removeCallbacks(hidePlayerOverlayMessageAction)
        binding.progressScrubberLayout.postDelayed(hidePlayerOverlayMessageAction, 1500L)
    }

    /** Shows [message] until the caller hides it, used while a speed gesture is held. */
    internal fun showPersistentPlayerOverlayMessage(message: String) {
        binding.progressScrubberTrickplay.visibility = View.GONE
        binding.progressScrubberText.text = message
        binding.progressScrubberLayout.removeCallbacks(hidePlayerOverlayMessageAction)
        if (binding.progressScrubberLayout.visibility != View.VISIBLE) {
            binding.progressScrubberLayout.animate().cancel()
            binding.progressScrubberLayout.alpha = 0f
            binding.progressScrubberLayout.visibility = View.VISIBLE
            binding.progressScrubberLayout.animate().alpha(1f).setDuration(150L).start()
        }
    }

    /** Starts the normal auto-hide countdown without re-showing or re-fading the overlay. */
    internal fun schedulePlayerOverlayMessageHide() {
        binding.progressScrubberLayout.removeCallbacks(hidePlayerOverlayMessageAction)
        binding.progressScrubberLayout.postDelayed(hidePlayerOverlayMessageAction, 1500L)
    }

    /**
     * Shows the seek OSD once the jump has landed, in the same style as the swipe seek.
     *
     * A seek does not land where it was asked to: an exact seek stops at the media edges, and a
     * keyframe jump goes to whichever keyframe comes next, sometimes seconds away. Reading the
     * position back after the jump lets both modes show the same `+`/`-` offset, naming the step
     * that really happened instead of the one that was requested.
     */
    internal fun scheduleSeekPill(startMs: Long) {
        val token = ++seekPillToken
        postSeekPill(token, startMs, SEEK_PILL_DELAY_MS)
    }

    /**
     * Waits for the seek from [startMs] to land, then shows the OSD once.
     *
     * A keyframe walk can take two seeks, so while it is still stepping the OSD is held back
     * instead of reporting a jump that is only half way there.
     */
    private fun postSeekPill(token: Int, startMs: Long, waitMs: Long) {
        binding.progressScrubberLayout.postDelayed(
            {
                if (token != seekPillToken) return@postDelayed
                val player = viewModel.player
                if (player.isKeyframeWalkInFlight() && waitMs < SEEK_PILL_MAX_WAIT_MS) {
                    postSeekPill(token, startMs, waitMs + SEEK_PILL_SETTLE_MS)
                    return@postDelayed
                }
                seekPillStartMs = 0L
                val delta = player.currentPosition - startMs
                // A press at the very start or end moves nothing, so there is nothing to report.
                if (delta == 0L) {
                    binding.progressScrubberLayout.visibility = View.GONE
                } else {
                    playerGestureHelper?.showSeekOsd(delta)
                }
            },
            waitMs,
        )
    }

    /** Fades the current overlay out without clearing its text, so it never flashes blank. */
    internal fun fadeOutPlayerOverlayMessage() {
        binding.progressScrubberLayout.removeCallbacks(hidePlayerOverlayMessageAction)
        hidePlayerOverlayMessageAction.run()
    }

    private fun updatePlayerTimeRight() {
        val duration = viewModel.player.duration
        if (duration <= 0 || duration == C.TIME_UNSET) {
            playerTimeRight.text = ""
            return
        }
        playerTimePosition.showHours = duration >= 3_600_000L

        val position = viewModel.player.currentPosition
        val remaining = (duration - position).coerceAtLeast(0)

        playerTimeRight.text =
            if (appPreferences.getValue(appPreferences.playerTimeDisplay) == "finish") {
                when (appPreferences.getValue(appPreferences.playerTimeEndFormat)) {
                    "24" ->
                        getString(
                            R.string.player_time_finished_at,
                            formatClockTime(System.currentTimeMillis() + remaining, true),
                        )
                    "12" ->
                        getString(
                            R.string.player_time_finished_at,
                            formatClockTime(System.currentTimeMillis() + remaining, false),
                        )
                    else -> {
                        val totalMinutes = ((remaining + 59_999) / 60_000).coerceAtLeast(0)
                        getString(R.string.player_time_finished_in, totalMinutes)
                    }
                }
            } else {
                formatPlayerTime(duration)
            }
    }

    private fun formatPlayerTime(timeMs: Long): String {
        val totalSeconds = (timeMs / 1000).coerceAtLeast(0)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    private fun formatClockTime(timeMs: Long, use24Hour: Boolean): String {
        val pattern = if (use24Hour) "HH:mm" else "h:mma"
        return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(timeMs))
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        viewModel.isInPictureInPictureMode = isInPictureInPictureMode
        // The stats box is unreadable at PiP size, so it follows the controls out of the way.
        statsSuppressed.value = isInPictureInPictureMode
        when (isInPictureInPictureMode) {
            true -> {
                binding.playerView.useController = false

                wasZoom = playerGestureHelper?.isZoomEnabled == true
                playerGestureHelper?.updateZoomMode(false)
            }

            false -> {
                binding.playerView.useController = true
                playerGestureHelper?.updateZoomMode(wasZoom)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        viewModel.player.removeListener(controlsClockListener)
        // These locks are process-wide; reset them so a fresh player starts unlocked and the
        // buttons' icons match the state.
        isControlsLocked = false
        isVolumeBrightnessLocked = false
    }
}
