package dev.hdytrfli.onigiri.utils

import android.annotation.SuppressLint
import android.content.res.Resources
import android.graphics.Bitmap
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.util.TypedValue
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
import android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_OFF
import androidx.core.view.isVisible
import androidx.media3.ui.PlayerView
import coil3.load
import coil3.request.crossfade
import coil3.request.transformations
import coil3.transform.RoundedCornersTransformation
import dev.hdytrfli.onigiri.PlayerActivity
import dev.hdytrfli.onigiri.core.Constants
import dev.hdytrfli.onigiri.isControlsLocked
import dev.hdytrfli.onigiri.isVolumeBrightnessLocked
import dev.hdytrfli.onigiri.player.core.domain.models.Trickplay
import dev.hdytrfli.onigiri.player.local.R
import dev.hdytrfli.onigiri.player.local.mpv.MPVPlayer
import dev.hdytrfli.onigiri.settings.domain.AppPreferences
import kotlin.math.abs
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import timber.log.Timber

/** Hold-to-speed-up ramp: the number of steps, and the delay between them (~300 ms in total). */
private const val SPEED_RAMP_STEPS = 20
private const val SPEED_RAMP_STEP_MS = 15L

/** How long consecutive double taps keep adding before the accumulated seek is applied. */
private const val DOUBLE_TAP_WINDOW_MS = 500L

/**
 * How long the speed key has to be held before the boost starts, so shift used as a modifier -
 * shift+arrows switch chapters - never ramps the speed on its way to the arrow.
 */
private const val SPEED_BOOST_ARM_DELAY_MS = 200L

class PlayerGestureHelper(
    private val appPreferences: AppPreferences,
    private val activity: PlayerActivity,
    private val playerView: PlayerView,
    private val audioManager: AudioManager,
) {
    /**
     * Tracks whether video content should fill the screen, cutting off unwanted content on the
     * sides. Useful on wide-screen phones to remove black bars from some movies.
     */
    var isZoomEnabled = false

    /**
     * Tracks a value during a swipe gesture (between multiple onScroll calls). When the gesture
     * starts it's reset to an initial value and gets increased or decreased (depending on the
     * direction) as the gesture progresses.
     */
    private var swipeGestureValueTrackerVolume = -1f
    private var swipeGestureValueTrackerBrightness = -1f
    private var swipeGestureValueTrackerProgress = -1L

    private var swipeGestureVolumeOpen = false
    private var swipeGestureBrightnessOpen = false
    private var swipeGestureProgressOpen = false
    private var volumeHudShown = false
    private var brightnessHudShown = false

    private var lastScaleEvent: Long = 0

    /** Distance between the fingers at the last touch event, for the free zoom pinch. */
    private var pinchSpan = 0f

    /** Last level shown in the pill, so it is only repainted when the percent changes. */
    private var lastZoomPercent = -1

    private var playbackSpeedIncrease: Float = 2f
    private var lastPlaybackSpeed: Float = 0f

    /** The speed a running ramp is heading for, so an interrupted ramp resumes from there. */
    private var rampingSpeed: Float? = null
    private var speedRampCallback: Runnable? = null

    /**
     * Double-tap seek is accumulated for up to one second. Every further double tap inside that
     * window adds another increment and restarts the window; only when the window expires is the
     * total applied in one seek.
     */
    private var doubleTapAccumulator: Long = 0L
    private var doubleTapDirection: Int = 0

    /** Double taps inside the current burst, which is one keyframe jump each in keyframe mode. */
    private var doubleTapTaps: Int = 0

    /**
     * Seek step the current burst has asked for. Presses add up into one offset until the OSD
     * hides, so three presses of the 5 s key read "+00:00:15".
     */
    private var seekStepShownMs: Long = 0L

    private val doubleTapSeekRunnable = Runnable { applyDoubleTapSeek() }

    private val screenWidth = Resources.getSystem().displayMetrics.widthPixels
    private val screenHeight = Resources.getSystem().displayMetrics.heightPixels

    var currentTrickplay: Trickplay? = null
    private val trickplayRoundedCorners = RoundedCornersTransformation(10f)
    private var currentTrickplayBitmap: Bitmap? = null

    private var currentNumberOfPointers: Int = 0

    private val tapGestureDetector =
        GestureDetector(
            playerView.context,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                    if (!playerView.isControllerFullyVisible) activity.showPlayerControls()
                    else activity.hidePlayerControls()

                    return true
                }

                override fun onLongPress(e: MotionEvent) {
                    // Disables long press gesture if view is locked
                    if (isControlsLocked) return

                    // Stop long press gesture when more than 1 pointer
                    if (currentNumberOfPointers > 1) return

                    enableSpeedIncrease()
                }

                override fun onDoubleTap(e: MotionEvent): Boolean {
                    // Disables double tap gestures if view is locked
                    if (isControlsLocked) return false
                    // Disables double tap gestures when the option is off
                    if (!appPreferences.getValue(appPreferences.playerGesturesDoubleTap))
                        return false

                    val viewWidth = playerView.measuredWidth
                    val areaWidth = viewWidth / 5 // Divide the view into 5 parts: 2:1:2

                    // Define the areas and their boundaries
                    val leftmostAreaStart = 0
                    val middleAreaStart = areaWidth * 2
                    val rightmostAreaStart = middleAreaStart + areaWidth

                    when (e.x.toInt()) {
                        in leftmostAreaStart until middleAreaStart -> {
                            // Tapped on the leftmost area (seek backward)
                            queueDoubleTapSeek(-1)
                        }
                        in middleAreaStart until rightmostAreaStart -> {
                            // Tapped on the middle area (toggle pause/unpause)
                            doubleTapDirection = 0
                            doubleTapAccumulator = 0L
                            playerView.removeCallbacks(doubleTapSeekRunnable)
                            togglePlayback()
                        }
                        in rightmostAreaStart until viewWidth -> {
                            // Tapped on the rightmost area (seek forward)
                            queueDoubleTapSeek(1)
                        }
                    }
                    return true
                }
            },
        )

    private fun queueDoubleTapSeek(direction: Int) {
        if (direction != doubleTapDirection) {
            doubleTapDirection = direction
            doubleTapAccumulator = 0L
            doubleTapTaps = 0
        }
        doubleTapAccumulator +=
            if (direction > 0) {
                appPreferences.getValue(appPreferences.playerSeekForwardIncStep).toLongOrNull()
                    ?: 5_000L
            } else {
                appPreferences.getValue(appPreferences.playerSeekBackIncStep).toLongOrNull()
                    ?: 5_000L
            }
        doubleTapTaps++
        playerView.removeCallbacks(doubleTapSeekRunnable)
        playerView.postDelayed(doubleTapSeekRunnable, DOUBLE_TAP_WINDOW_MS)
    }

    private fun applyDoubleTapSeek() {
        val player = playerView.player as? MPVPlayer ?: return
        if (doubleTapDirection == 0 || doubleTapAccumulator <= 0L) return
        val requested = doubleTapDirection * doubleTapAccumulator
        if (player.isKeyframeSeeking) {
            // One double tap is one keyframe; the accumulated step only sizes what the OSD says.
            repeat(doubleTapTaps.coerceAtLeast(1)) { player.seekToKeyframe(doubleTapDirection) }
        } else {
            player.seekBy(requested)
        }
        showSeekStepOsd(requested)
        doubleTapDirection = 0
        doubleTapAccumulator = 0L
        doubleTapTaps = 0
    }

    /**
     * Shows the seek indicator for a request of [deltaMs], the same indicator the swipe seek uses:
     * the offset appears at full opacity, without the message pill's fade, sized by the gesture
     * text.
     *
     * It names the step the seek settings ask for, straight away, instead of reading the landing
     * back: an exact seek stops there, while a keyframe jump stops at whichever keyframe comes
     * next, which is what the seek mode setting says. Presses in one burst add up, and a press in
     * the opposite direction cancels the offsets they overlap.
     */
    fun showSeekStepOsd(deltaMs: Long) {
        val layout = activity.binding.progressScrubberLayout
        seekStepShownMs += deltaMs
        if (seekStepShownMs == 0L) {
            layout.removeCallbacks(hideGestureProgressOverlayAction)
            layout.visibility = View.GONE
            return
        }
        activity.binding.progressScrubberTrickplay.visibility = View.GONE
        layout.animate().cancel()
        layout.alpha = 1f
        layout.visibility = View.VISIBLE
        activity.binding.progressScrubberText.text = longToTimestamp(seekStepShownMs)
        // The swipe seek hides its indicator after a second; the keys do the same.
        layout.removeCallbacks(hideGestureProgressOverlayAction)
        layout.postDelayed(hideGestureProgressOverlayAction, 1000L)
    }

    /**
     * Ends the running seek OSD: forgets the burst's offset and drops its pending hide, so a
     * message pill that takes the indicator over is not cut short by it.
     */
    fun resetSeekOsd() {
        seekStepShownMs = 0L
        activity.binding.progressScrubberLayout.removeCallbacks(hideGestureProgressOverlayAction)
    }

    private fun enableSpeedIncrease() {
        playerView.player?.let {
            if (it.isPlaying) {
                lastPlaybackSpeed = rampingSpeed ?: it.playbackParameters.speed
                rampPlaybackSpeed(playbackSpeedIncrease)
                activity.binding.progressScrubberLayout.removeCallbacks(
                    hideGestureProgressOverlayAction
                )
                activity.showPersistentPlayerOverlayMessage(
                    playerView.context.getString(R.string.player_speed_up)
                )
            }
        }
    }

    private val speedBoostAction = Runnable { enableSpeedIncrease() }

    /**
     * Hold-to-speed-up from the keyboard, the same boost the long press on the picture starts.
     *
     * The boost is armed rather than started: the speed key is shift, which is also the chapter
     * switch modifier, so a shift+arrow reaching the player cancels it before the speed changes.
     */
    fun startKeyboardSpeedBoost() {
        playerView.removeCallbacks(speedBoostAction)
        playerView.postDelayed(speedBoostAction, SPEED_BOOST_ARM_DELAY_MS)
    }

    /** Drops an armed boost, for a key that only borrowed shift as a modifier. */
    fun cancelKeyboardSpeedBoost() {
        playerView.removeCallbacks(speedBoostAction)
    }

    /** Drops back to the normal speed when the keyboard's speed key is released. */
    fun stopKeyboardSpeedBoost() {
        playerView.removeCallbacks(speedBoostAction)
        if (lastPlaybackSpeed > 0) {
            rampPlaybackSpeed(lastPlaybackSpeed)
            lastPlaybackSpeed = 0f
            activity.fadeOutPlayerOverlayMessage()
        }
    }

    /** Steps the media volume for the keyboard, reusing the HUD the volume swipe shows. */
    fun stepKeyboardVolume(up: Boolean) {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        if (max <= 0) return
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val volume = (current + if (up) 1 else -1).coerceIn(0, max)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, volume, 0)
        showVolumeHud(volume, max)
    }

    /** Mutes or unmutes the media stream for the keyboard, with the pill naming the state. */
    fun toggleKeyboardMute() {
        audioManager.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            AudioManager.ADJUST_TOGGLE_MUTE,
            0,
        )
        val muted = audioManager.isStreamMute(AudioManager.STREAM_MUSIC)
        activity.showPlayerOverlayMessage(
            activity.getString(if (muted) R.string.player_muted else R.string.player_unmuted)
        )
    }

    private fun showVolumeHud(volume: Int, max: Int) {
        val layout = activity.binding.gestureVolumeLayout
        if (!volumeHudShown) {
            volumeHudShown = true
            showGestureHud(layout, fromLeft = true)
        }
        activity.binding.gestureVolumeProgressBar.max = max.times(100)
        activity.binding.gestureVolumeProgressBar.progress = volume.times(100)
        val percent = volume.times(100).div(max)
        activity.binding.gestureVolumeText.text = "$percent%"
        activity.binding.gestureVolumeImage.setImageLevel(percent)
        layout.removeCallbacks(hideGestureVolumeIndicatorOverlayAction)
        layout.postDelayed(hideGestureVolumeIndicatorOverlayAction, 1000)
    }

    /**
     * Moves the playback speed to [target] in [SPEED_RAMP_STEPS] steps instead of one jump.
     *
     * mpv works its audio clock out as "audio position minus speed times the audio output delay",
     * so one jump makes it believe the audio moved by that whole delay (200 ms or so) and it drops
     * video frames to catch up, which reads as a skip. Stepping the change keeps each correction
     * down to a frame or so, spread out rather than in one bite.
     */
    private fun rampPlaybackSpeed(target: Float) {
        val player = playerView.player ?: return
        speedRampCallback?.let(playerView::removeCallbacks)

        val from = rampingSpeed ?: player.playbackParameters.speed
        if (from == target) {
            rampingSpeed = null
            speedRampCallback = null
            return
        }

        var step = 0
        val callback =
            object : Runnable {
                override fun run() {
                    step++
                    val speed = from + (target - from) * step / SPEED_RAMP_STEPS
                    rampingSpeed = speed
                    player.setPlaybackSpeed(speed)
                    if (step < SPEED_RAMP_STEPS) {
                        playerView.postDelayed(this, SPEED_RAMP_STEP_MS)
                    } else {
                        rampingSpeed = null
                        speedRampCallback = null
                    }
                }
            }
        speedRampCallback = callback
        callback.run()
    }

    /** Applies [value] (0..1) to the player window's brightness (app-local, remembered). */
    private fun applyBrightness(value: Float) {
        activity.window.attributes = activity.window.attributes.apply { screenBrightness = value }
    }

    private fun togglePlayback() {
        playerView.player?.playWhenReady = !playerView.player?.playWhenReady!!
    }

    private fun seekTo(position: Long) {
        playerView.player?.seekTo(position)
    }

    private val seekGestureDetector =
        GestureDetector(
            playerView.context,
            object : GestureDetector.SimpleOnGestureListener() {
                @SuppressLint("SetTextI18n")
                override fun onScroll(
                    firstEvent: MotionEvent?,
                    currentEvent: MotionEvent,
                    distanceX: Float,
                    distanceY: Float,
                ): Boolean {
                    if (firstEvent == null) return false
                    // Excludes area where app gestures conflicting with system gestures
                    if (inExclusionArea(firstEvent)) return false
                    // Disables seek gestures if view is locked
                    if (isControlsLocked) return false

                    // Check whether swipe was oriented vertically
                    if (abs(distanceY / distanceX) < 2) {
                        return if (
                            (abs(currentEvent.x - firstEvent.x) > 50 || swipeGestureProgressOpen) &&
                                !swipeGestureBrightnessOpen &&
                                !swipeGestureVolumeOpen &&
                                (SystemClock.elapsedRealtime() - lastScaleEvent) > 200
                        ) {
                            val currentPos = playerView.player?.currentPosition ?: 0
                            val vidDuration = (playerView.player?.duration ?: 0).coerceAtLeast(0)

                            val difference = ((currentEvent.x - firstEvent.x) * 90).toLong()
                            val newPos = (currentPos + difference).coerceIn(0, vidDuration)

                            activity.binding.progressScrubberLayout.animate().cancel()
                            activity.binding.progressScrubberLayout.alpha = 1f
                            activity.binding.progressScrubberLayout.visibility = View.VISIBLE
                            activity.binding.progressScrubberText.text = longToTimestamp(difference)
                            swipeGestureValueTrackerProgress = newPos

                            if (
                                appPreferences.getValue(appPreferences.playerGesturesSeekTrickplay)
                            ) {
                                if (currentTrickplay != null) {
                                    activity.binding.progressScrubberTrickplay.visibility =
                                        View.VISIBLE
                                    updateTrickplayImage(newPos)
                                } else {
                                    activity.binding.progressScrubberTrickplay.visibility =
                                        View.GONE
                                }
                            }

                            swipeGestureProgressOpen = true
                            true
                        } else {
                            false
                        }
                    }
                    return true
                }
            },
        )

    private val vbGestureDetector =
        GestureDetector(
            playerView.context,
            object : GestureDetector.SimpleOnGestureListener() {
                @SuppressLint("SetTextI18n")
                override fun onScroll(
                    firstEvent: MotionEvent?,
                    currentEvent: MotionEvent,
                    distanceX: Float,
                    distanceY: Float,
                ): Boolean {
                    if (firstEvent == null) return false
                    // Excludes area where app gestures conflicting with system gestures
                    if (inExclusionArea(firstEvent)) return false
                    // Disables volume gestures when player is locked
                    if (isControlsLocked) return false
                    // Disables volume/brightness gestures when gesture-locked
                    if (isVolumeBrightnessLocked) return false
                    // The finger left over when a pinch ends is not a volume/brightness drag.
                    if ((SystemClock.elapsedRealtime() - lastScaleEvent) <= 200) return false

                    if (abs(distanceY / distanceX) < 2) return false

                    if (swipeGestureValueTrackerProgress > -1 || swipeGestureProgressOpen) {
                        return false
                    }

                    val viewCenterX = playerView.measuredWidth / 2

                    // Distance to swipe to go from min to max
                    val distanceFull =
                        playerView.measuredHeight * Constants.FULL_SWIPE_RANGE_SCREEN_RATIO
                    val ratioChange = distanceY / distanceFull

                    if (firstEvent.x.toInt() > viewCenterX) {
                        // Swiping on the right, change volume
                        if (!appPreferences.getValue(appPreferences.playerGesturesVolume)) {
                            return false
                        }

                        val currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                        if (swipeGestureValueTrackerVolume == -1f)
                            swipeGestureValueTrackerVolume = currentVolume.toFloat()

                        val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                        val change = ratioChange * maxVolume
                        swipeGestureValueTrackerVolume =
                            (swipeGestureValueTrackerVolume + change).coerceIn(
                                0f,
                                maxVolume.toFloat(),
                            )

                        audioManager.setStreamVolume(
                            AudioManager.STREAM_MUSIC,
                            swipeGestureValueTrackerVolume.toInt(),
                            0,
                        )

                        if (!volumeHudShown) {
                            volumeHudShown = true
                            showGestureHud(activity.binding.gestureVolumeLayout, fromLeft = true)
                        }
                        activity.binding.gestureVolumeProgressBar.max = maxVolume.times(100)
                        activity.binding.gestureVolumeProgressBar.progress =
                            swipeGestureValueTrackerVolume.times(100).toInt()
                        val process =
                            (swipeGestureValueTrackerVolume / maxVolume.toFloat())
                                .times(100)
                                .toInt()
                        activity.binding.gestureVolumeText.text = "$process%"
                        activity.binding.gestureVolumeImage.setImageLevel(process)

                        swipeGestureVolumeOpen = true
                    } else {
                        // Swiping on the left changes the brightness.
                        if (!appPreferences.getValue(appPreferences.playerGesturesBrightness)) {
                            return false
                        }

                        val brightnessRange = BRIGHTNESS_OVERRIDE_OFF..BRIGHTNESS_OVERRIDE_FULL

                        // Initialize on first swipe from the current window brightness, falling
                        // back to the system brightness.
                        if (swipeGestureValueTrackerBrightness == -1f) {
                            val windowBrightness = activity.window.attributes.screenBrightness
                            swipeGestureValueTrackerBrightness =
                                when (windowBrightness) {
                                    in brightnessRange -> windowBrightness
                                    else ->
                                        (Settings.System.getInt(
                                                activity.contentResolver,
                                                Settings.System.SCREEN_BRIGHTNESS,
                                                128,
                                            ) / 255f)
                                            .coerceIn(brightnessRange)
                                }
                        }
                        swipeGestureValueTrackerBrightness =
                            (swipeGestureValueTrackerBrightness + ratioChange).coerceIn(
                                brightnessRange
                            )
                        applyBrightness(swipeGestureValueTrackerBrightness)

                        if (!brightnessHudShown) {
                            brightnessHudShown = true
                            showGestureHud(
                                activity.binding.gestureBrightnessLayout,
                                fromLeft = false,
                            )
                        }
                        activity.binding.gestureBrightnessProgressBar.max =
                            BRIGHTNESS_OVERRIDE_FULL.times(100).toInt()
                        activity.binding.gestureBrightnessProgressBar.progress =
                            swipeGestureValueTrackerBrightness.times(100).toInt()
                        val process =
                            (swipeGestureValueTrackerBrightness / BRIGHTNESS_OVERRIDE_FULL)
                                .times(100)
                                .toInt()
                        activity.binding.gestureBrightnessText.text = "$process%"
                        activity.binding.gestureBrightnessImage.setImageLevel(process)

                        swipeGestureBrightnessOpen = true
                    }
                    return true
                }
            },
        )

    /** Pops the pill in from its edge with a short springy ease while the gesture updates it. */
    private fun showGestureHud(layout: View, fromLeft: Boolean) {
        val density = activity.resources.displayMetrics.density
        layout.animate().cancel()
        layout.visibility = View.VISIBLE
        layout.alpha = 0f
        layout.scaleX = 0.86f
        layout.scaleY = 0.86f
        layout.translationX = (if (fromLeft) -1f else 1f) * 12f * density
        layout
            .animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .translationX(0f)
            .setDuration(170L)
            .setInterpolator(android.view.animation.PathInterpolator(0.2f, 0f, 0f, 1f))
            .start()
    }

    private fun hideGestureHud(layout: View, fromLeft: Boolean, onHidden: () -> Unit) {
        val density = activity.resources.displayMetrics.density
        layout.animate().cancel()
        layout
            .animate()
            .alpha(0f)
            .scaleX(0.9f)
            .scaleY(0.9f)
            .translationX((if (fromLeft) -1f else 1f) * 8f * density)
            .setDuration(140L)
            .setInterpolator(android.view.animation.PathInterpolator(0.4f, 0f, 1f, 1f))
            .withEndAction {
                layout.visibility = View.GONE
                onHidden()
            }
            .start()
    }

    private val hideGestureVolumeIndicatorOverlayAction = Runnable {
        volumeHudShown = false
        hideGestureHud(activity.binding.gestureVolumeLayout, fromLeft = true) {}
    }

    private val hideGestureBrightnessIndicatorOverlayAction = Runnable {
        brightnessHudShown = false
        hideGestureHud(activity.binding.gestureBrightnessLayout, fromLeft = false) {}
    }

    private val hideGestureProgressOverlayAction = Runnable {
        activity.binding.progressScrubberLayout.visibility = View.GONE
        // The burst is over, so the next seek starts its offset from zero.
        seekStepShownMs = 0L
    }

    /** Handles scale/zoom gesture */
    private val zoomGestureDetector =
        ScaleGestureDetector(
                playerView.context,
                object : ScaleGestureDetector.OnScaleGestureListener {
                    override fun onScaleBegin(detector: ScaleGestureDetector): Boolean = true

                    override fun onScale(detector: ScaleGestureDetector): Boolean {
                        // Disables zoom gesture if view is locked
                        if (isControlsLocked) return false
                        // Also disable zoom when volume/brightness gestures are locked
                        if (isVolumeBrightnessLocked) return false
                        lastScaleEvent = SystemClock.elapsedRealtime()
                        val scaleFactor = detector.scaleFactor
                        if (
                            abs(scaleFactor - Constants.ZOOM_SCALE_BASE) >
                                Constants.ZOOM_SCALE_THRESHOLD
                        ) {
                            val enableZoom = scaleFactor > 1
                            // Asking for the state the video is already in is ignored rather than
                            // re-applied: the pinch is then not consumed as a zoom, and the finger
                            // left behind would otherwise land on the volume/brightness gesture.
                            if (enableZoom != isZoomEnabled) {
                                updateZoomMode(enableZoom)
                            }
                        }
                        return true
                    }

                    override fun onScaleEnd(detector: ScaleGestureDetector) = Unit
                },
            )
            .apply { isQuickScaleEnabled = false }

    /**
     * Fixes the shared speed-up/seek indicator text size so both states share the same placement
     * and size.
     */
    private fun applyOverlayTextSize() {
        activity.binding.progressScrubberText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
    }

    fun updateZoomMode(enabled: Boolean) {
        (playerView.player as? MPVPlayer)?.updateZoomMode(enabled)
        isZoomEnabled = enabled
    }

    /**
     * Zooms by how far the two fingers have moved apart since the last event. This deliberately
     * bypasses ScaleGestureDetector, which withholds every event until the fingers have spread past
     * a hidden slop - that is the dead zone felt at the start of a pinch - and then reports
     * filtered values, which is what made the zoom imprecise.
     *
     * This is the whole of the pinch while free zoom is on; ScaleGestureDetector is only fed when
     * the setting is off, where the pinch toggles the fill rather than following the fingers.
     */
    private fun pinchZoomBySpan(event: MotionEvent) {
        // The locks the pinch has always honoured. The free zoom bypassed them because it no longer
        // goes through the scale detector that checked them.
        if (isControlsLocked || isVolumeBrightnessLocked) {
            pinchSpan = 0f
            return
        }
        if (event.pointerCount < 2) {
            pinchSpan = 0f
            return
        }

        val dx = (event.getX(0) - event.getX(1)).toDouble()
        val dy = (event.getY(0) - event.getY(1)).toDouble()
        val span = sqrt(dx * dx + dy * dy).toFloat()
        when (event.actionMasked) {
            MotionEvent.ACTION_POINTER_DOWN,
            MotionEvent.ACTION_MOVE -> {
                if (pinchSpan > 0f && span > 0f) {
                    (playerView.player as? MPVPlayer)?.let { player ->
                        player.zoomBy(span / pinchSpan)
                        // Only when the whole percent changes: the event stream is far too fast to
                        // repaint the pill for every one of them.
                        val percent = player.zoomPercent
                        if (percent != lastZoomPercent) {
                            lastZoomPercent = percent
                            activity.showPlayerOverlayMessage("$percent%")
                        }
                    }
                }
                pinchSpan = span
                // The finger left over when this pinch ends must not become a swipe either.
                lastScaleEvent = SystemClock.elapsedRealtime()
            }
            else -> {
                pinchSpan = 0f
                lastZoomPercent = -1
            }
        }
    }

    private fun releaseAction(event: MotionEvent) {
        if (event.action == MotionEvent.ACTION_UP || event.action == MotionEvent.ACTION_CANCEL) {
            activity.binding.gestureVolumeLayout.apply {
                if (isVisible) {
                    removeCallbacks(hideGestureVolumeIndicatorOverlayAction)
                    postDelayed(hideGestureVolumeIndicatorOverlayAction, 1000)
                    swipeGestureVolumeOpen = false
                }
            }
            activity.binding.gestureBrightnessLayout.apply {
                if (isVisible) {
                    removeCallbacks(hideGestureBrightnessIndicatorOverlayAction)
                    postDelayed(hideGestureBrightnessIndicatorOverlayAction, 1000)
                    // Remember the app-local brightness for the next session.
                    appPreferences.setValue(
                        appPreferences.playerBrightness,
                        swipeGestureValueTrackerBrightness,
                    )
                    swipeGestureBrightnessOpen = false
                }
            }
            activity.binding.progressScrubberLayout.apply {
                if (isVisible) {
                    if (swipeGestureValueTrackerProgress > -1) {
                        playerView.player?.seekTo(swipeGestureValueTrackerProgress)
                    }
                    removeCallbacks(hideGestureProgressOverlayAction)
                    postDelayed(hideGestureProgressOverlayAction, 1000)
                    swipeGestureProgressOpen = false

                    swipeGestureValueTrackerProgress = -1L
                }
            }
            currentNumberOfPointers = 0
        }
        if (
            lastPlaybackSpeed > 0 &&
                (event.action == MotionEvent.ACTION_UP || event.action == MotionEvent.ACTION_CANCEL)
        ) {
            rampPlaybackSpeed(lastPlaybackSpeed)
            lastPlaybackSpeed = 0f
            activity.fadeOutPlayerOverlayMessage()
        }
    }

    private fun longToTimestamp(duration: Long, noSign: Boolean = false): String {
        val sign = if (noSign) "" else if (duration < 0) "-" else "+"
        val seconds = abs(duration).div(1000)

        return String.format(
            "%s%02d:%02d:%02d",
            sign,
            seconds / 3600,
            (seconds / 60) % 60,
            seconds % 60,
        )
    }

    /** Check if [firstEvent] is in the gesture exclusion area */
    private fun inExclusionArea(firstEvent: MotionEvent): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val insets =
                playerView.rootWindowInsets.getInsetsIgnoringVisibility(
                    WindowInsets.Type.systemGestures()
                )

            if (
                (firstEvent.x < insets.left) ||
                    (firstEvent.x > (screenWidth - insets.right)) ||
                    (firstEvent.y < insets.top) ||
                    (firstEvent.y > (screenHeight - insets.bottom))
            ) {
                return true
            }
        } else if (
            firstEvent.y < playerView.resources.dip(Constants.GESTURE_EXCLUSION_AREA_VERTICAL) ||
                firstEvent.y >
                    screenHeight -
                        playerView.resources.dip(Constants.GESTURE_EXCLUSION_AREA_VERTICAL) ||
                firstEvent.x <
                    playerView.resources.dip(Constants.GESTURE_EXCLUSION_AREA_HORIZONTAL) ||
                firstEvent.x >
                    screenWidth -
                        playerView.resources.dip(Constants.GESTURE_EXCLUSION_AREA_HORIZONTAL)
        ) {
            return true
        }
        return false
    }

    fun updateTrickplayImage(position: Long) {
        try {
            val trickplay = currentTrickplay ?: return
            val bitmap = trickplay.images[position.div(trickplay.interval).toInt()]

            if (currentTrickplayBitmap != bitmap) {
                activity.binding.progressScrubberTrickplay.load(bitmap) {
                    coroutineContext(Dispatchers.Main.immediate)
                    crossfade(false)
                    transformations(trickplayRoundedCorners)
                }
                currentTrickplayBitmap = bitmap
            }
        } catch (e: Exception) {
            activity.binding.progressScrubberTrickplay.visibility = View.GONE
            Timber.d(e)
        }
    }

    init {
        // Restore the remembered app-local brightness when opening the player.
        val rememberedBrightness = appPreferences.getValue(appPreferences.playerBrightness)
        if (rememberedBrightness >= 0f) {
            activity.window.attributes =
                activity.window.attributes.apply { screenBrightness = rememberedBrightness }
        }

        updateZoomMode(appPreferences.getValue(appPreferences.playerGesturesStartMaximized))

        applyOverlayTextSize()

        @Suppress("ClickableViewAccessibility")
        playerView.setOnTouchListener { _, event ->
            if (playerView.useController) {
                currentNumberOfPointers = event.pointerCount
                // Interacting with the video keeps the overlay up.
                if (playerView.isControllerFullyVisible) activity.keepPlayerControlsVisible()
                when (event.pointerCount) {
                    1 -> {
                        tapGestureDetector.onTouchEvent(event)
                        // While hold-to-speed-up is active the horizontal/vertical swipes stay
                        // inactive, matching the audio player's artwork gesture handling.
                        if (lastPlaybackSpeed <= 0f) {
                            if (
                                appPreferences.getValue(appPreferences.playerGesturesVolume) ||
                                    appPreferences.getValue(appPreferences.playerGesturesBrightness)
                            ) {
                                vbGestureDetector.onTouchEvent(event)
                            }
                            seekGestureDetector.onTouchEvent(event)
                        }
                    }
                    2 -> {
                        if (appPreferences.getValue(appPreferences.playerGesturesDynamicZoom)) {
                            pinchZoomBySpan(event)
                        } else if (appPreferences.getValue(appPreferences.playerGesturesZoom)) {
                            zoomGestureDetector.onTouchEvent(event)
                        }
                    }
                }
            }
            releaseAction(event)
            true
        }
    }
}
