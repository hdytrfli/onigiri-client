package dev.hdytrfli.onigiri.feature.film.presentation.components

import android.content.res.Configuration
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import dev.hdytrfli.onigiri.feature.film.presentation.home.HomeAction
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.models.FindroidMovie
import dev.hdytrfli.onigiri.models.FindroidShow
import dev.hdytrfli.onigiri.ui.components.PageDots
import dev.hdytrfli.onigiri.ui.preview.dummyMovies
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.HeaderRailHeight
import dev.hdytrfli.onigiri.ui.utils.LocalBackdropRatios
import dev.hdytrfli.onigiri.ui.utils.LocalHeaderWide
import dev.hdytrfli.onigiri.ui.utils.LocalPlaybackLauncher
import dev.hdytrfli.onigiri.ui.utils.pullOverscrollHeight
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jellyfin.sdk.model.api.BaseItemKind

/**
 * The home page's hero: a full-bleed backdrop carousel with the item's logo, its facts, Play and
 * View details actions, plus page dots. It replaces the old suggestions row and sits under the
 * floating toolbar, so the artwork runs to the top edge.
 *
 * Everything is centred under the artwork in both orientations, and the artwork fades into the page
 * from the bottom edge only; portrait and landscape differ just in the backdrop ratio.
 */
@Composable
fun HomeHeroCarousel(
    items: List<FindroidItem>,
    onAction: (HomeAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val heroItems =
        remember(items) {
            items.filter { it.images.backdrop != null }.ifEmpty { items }.take(HERO_MAX_ITEMS)
        }
    if (heroItems.isEmpty()) return

    SlidingHero(heroItems, onAction, modifier)
}

/**
 * Crossfades the artwork while sliding the overlaid content horizontally as the finger moves: the
 * drag drives both progress values, a flick commits immediately, and a slower drag commits past a
 * quarter of the width. The automatic advance uses the same animation path, like a user swipe.
 */
@Composable
private fun SlidingHero(
    items: List<FindroidItem>,
    onAction: (HomeAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val itemCount = items.size
    // Remembered so opening an item and coming back returns to the same slide.
    var index by rememberSaveable { mutableIntStateOf(0) }
    var progress by remember(items) { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val playbackLauncher = LocalPlaybackLauncher.current
    val density = LocalDensity.current
    val velocityTracker = remember { VelocityTracker() }
    val flingThreshold = with(density) { HERO_FLING_DP.toPx() }

    // Warm the image cache so moving between slides never reloads the artwork.
    val context = LocalContext.current
    LaunchedEffect(items) {
        val loader = SingletonImageLoader.get(context)
        items.forEach { item ->
            item.images.backdrop?.let { uri ->
                loader.enqueue(
                    ImageRequest.Builder(context)
                        .data(uri)
                        .size(coil3.size.Size(1600, 900))
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .build()
                )
            }
        }
        TitleLogoPrefetch.warmAll(context, items.mapNotNull { it.images.logo })
    }

    fun moveTo(target: Float, durationMs: Int) {
        settleJob?.cancel()
        settleJob = scope.launch {
            animate(progress, target, animationSpec = tween(durationMillis = durationMs)) { value, _
                ->
                progress = value
            }
            if (target != 0f) {
                val next =
                    if (target < 0f) {
                        (index + 1) % itemCount
                    } else {
                        (index - 1 + itemCount) % itemCount
                    }
                // Swap the committed slide and reset the blend in one snapshot, so no frame
                // ever shows the wrong artwork.
                Snapshot.withMutableSnapshot {
                    index = next
                    progress = 0f
                }
            }
        }
    }

    LaunchedEffect(itemCount) { if (itemCount > 0) index = index.coerceIn(0, itemCount - 1) }

    LaunchedEffect(index, dragging) {
        if (itemCount <= 1 || dragging) return@LaunchedEffect
        delay(HERO_AUTO_SCROLL_MS)
        moveTo(-1f, HERO_SLIDE_MS)
    }

    val neighbor =
        when {
            progress < -0.001f -> items[(index + 1) % itemCount]
            progress > 0.001f -> items[(index - 1 + itemCount) % itemCount]
            else -> null
        }
    val blend = abs(progress)
    val backgroundColor = MaterialTheme.colorScheme.background
    val wide = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    Box(
        modifier =
            modifier.fillMaxWidth().pointerInput(items) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        settleJob?.cancel()
                        dragging = true
                        velocityTracker.resetTracking()
                    },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        progress = (progress + amount / size.width).coerceIn(-1f, 1f)
                    },
                    onDragEnd = {
                        // A flick registers at once; a slow drag needs a quarter of the width.
                        val velocity = velocityTracker.calculateVelocity().x
                        val flung = abs(velocity) >= flingThreshold
                        val target =
                            when {
                                itemCount <= 1 -> 0f
                                flung -> if (velocity < 0f) -1f else 1f
                                abs(progress) >= HERO_COMMIT_FRACTION -> sign(progress)
                                else -> 0f
                            }
                        dragging = false
                        moveTo(target, HERO_SETTLE_MS)
                    },
                    onDragCancel = {
                        dragging = false
                        moveTo(0f, HERO_SETTLE_MS)
                    },
                )
            }
    ) {
        HeroArtwork(
            item = items[index],
            backgroundAlpha = 1f - blend,
            contentOffset = progress,
        )
        neighbor?.let {
            HeroArtwork(
                item = it,
                backgroundAlpha = blend,
                contentOffset = progress + if (progress < 0f) 1f else -1f,
            )
        }

        // One scrim above both artworks, at full strength: fading the per-slide scrim with the
        // artwork used to expose the backdrop's bottom edge halfway through a swipe. The gradient
        // must stay put while only the pictures crossfade.
        Box(Modifier.matchParentSize().backdropScrim(backgroundColor, wide))

        HeroContent(
            item = items[index],
            onAction = onAction,
            contentOffset = progress,
            contentAlpha = 1f - blend,
        )
        neighbor?.let {
            HeroContent(
                item = it,
                onAction = onAction,
                contentOffset = progress + if (progress < 0f) 1f else -1f,
                contentAlpha = blend,
            )
        }

        // Page dots live in the rail below the content, as on detail pages.
        PageDots(
            count = itemCount,
            position = index - progress,
            modifier =
                Modifier.align(if (wide) Alignment.BottomStart else Alignment.BottomCenter)
                    .padding(start = MaterialTheme.spacings.gutter, bottom = 8.dp),
            inactiveSize = 8.dp,
            activeWidth = 18.dp,
            activeColor = MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
private fun HeroArtwork(
    item: FindroidItem,
    modifier: Modifier = Modifier,
    /**
     * Opacity of the artwork layer; the incoming backdrop fades in as the outgoing one fades out.
     */
    backgroundAlpha: Float = 1f,
    /** Horizontal offset of the artwork in screen widths: 0 centred, ±1 off-screen. */
    contentOffset: Float = 0f,
) {
    val configuration = LocalConfiguration.current
    val ratios = LocalBackdropRatios.current

    // The home and detail backdrops share their height, a share of the screen, so moving between
    // them is seamless.
    val heroHeight = configuration.screenHeightDp.dp * ratios.heightFraction()
    val isTablet = configuration.smallestScreenWidthDp >= TABLET_MIN_WIDTH_DP
    val density = LocalDensity.current
    Box(modifier = modifier.fillMaxWidth().pullOverscrollHeight(heroHeight).clipToBounds()) {
        BoxWithConstraints(
            modifier =
                Modifier.fillMaxSize().graphicsLayer { alpha = backgroundAlpha }.clipToBounds()
        ) {
            // The artwork is landscape and already wider than the hero on phones. Slide inside
            // that existing overflow instead of zooming the image; tablets and screens without
            // enough horizontal overflow keep a regular crossfade.
            val canSlideWithoutZoom =
                !isTablet &&
                    maxHeight * BACKDROP_ASPECT_RATIO >=
                        maxWidth * (1f + 2f * HERO_BACKGROUND_PARALLAX)
            val parallax = if (canSlideWithoutZoom) HERO_BACKGROUND_PARALLAX else 0f
            val imageWidth = maxWidth * (1f + 2f * parallax)
            val parallaxPx = with(density) { maxWidth.toPx() } * parallax
            val backdrop = item.images.backdrop
            val context = LocalContext.current
            val placeholder =
                rememberBlurHashPainter(
                    hash = item.images.backdropBlurHash,
                    width = BLUR_HASH_LANDSCAPE_WIDTH,
                    height = BLUR_HASH_LANDSCAPE_HEIGHT,
                )
            Box(
                modifier =
                    Modifier.requiredWidth(imageWidth)
                        .fillMaxHeight()
                        .align(Alignment.Center)
                        .graphicsLayer { translationX = contentOffset * parallaxPx }
            ) {
                if (backdrop != null) {
                    val model =
                        remember(context, backdrop) {
                            ImageRequest.Builder(context)
                                .data(backdrop)
                                // Same size and cache policy as the prefetch and detail headers,
                                // so a cached backdrop never falls back to the blur placeholder.
                                .size(coil3.size.Size(1600, 900))
                                .memoryCachePolicy(CachePolicy.ENABLED)
                                .build()
                        }
                    AsyncImage(
                        model = model,
                        contentDescription = null,
                        placeholder = placeholder,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        modifier =
                            Modifier.fillMaxSize()
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    )
                }
            }
        }
    }
}

@Composable
private fun BoxScope.HeroContent(
    item: FindroidItem,
    onAction: (HomeAction) -> Unit,
    modifier: Modifier = Modifier,
    /** Horizontal offset of the overlaid content in screen widths: 0 centred, ±1 off-screen. */
    contentOffset: Float = 0f,
    /**
     * Opacity of the overlaid content: the incoming title, facts and actions fade in while the
     * outgoing ones fade out, so the two slides never overlap at full strength.
     */
    contentAlpha: Float = 1f,
) {
    val wide = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val playbackLauncher = LocalPlaybackLauncher.current
    val heroClickSource = remember { MutableInteractionSource() }

    CompositionLocalProvider(LocalHeaderWide provides wide) {
        // Exactly the same content as a detail header - title, facts, badges and actions - in the
        // same bottom rail. Only the artwork crossfade and the content slide/fade are
        // hero-specific.
        ItemHeaderContent(
            item = item,
            paddingStart = MaterialTheme.spacings.gutter,
            paddingEnd = MaterialTheme.spacings.gutter,
            modifier =
                modifier
                    .graphicsLayer {
                        translationX = contentOffset * size.width
                        alpha = contentAlpha
                    }
                    .padding(bottom = HeaderRailHeight)
                    .clickable(
                        interactionSource = heroClickSource,
                        indication = null,
                    ) {
                        onAction(HomeAction.OnItemClick(item))
                    },
            onPlayClick = { startFromBeginning ->
                playbackLauncher.launch(
                    itemId = item.id,
                    itemKind = item.playbackKind(),
                    startFromBeginning = startFromBeginning,
                )
            },
            onMarkAsPlayedClick = { onAction(HomeAction.TogglePlayed(item)) },
            onMarkAsFavoriteClick = { onAction(HomeAction.ToggleFavorite(item)) },
        )
    }
}

private fun FindroidItem.playbackKind(): BaseItemKind =
    when (this) {
        is FindroidMovie -> BaseItemKind.MOVIE
        is FindroidShow -> BaseItemKind.SERIES
        is FindroidEpisode -> BaseItemKind.EPISODE
        else -> BaseItemKind.VIDEO
    }

private const val HERO_MAX_ITEMS = 8
private const val HERO_AUTO_SCROLL_MS = 7_000L
private const val HERO_SLIDE_MS = 500
private const val HERO_SETTLE_MS = 240
private const val HERO_COMMIT_FRACTION = 0.25f
private const val HERO_BACKGROUND_PARALLAX = 0.08f
private const val BACKDROP_ASPECT_RATIO = 16f / 9f
private const val TABLET_MIN_WIDTH_DP = 600
private val HERO_FLING_DP = 800.dp

@Preview(showBackground = true)
@Composable
private fun HomeHeroCarouselPreview() {
    FindroidTheme { HomeHeroCarousel(items = dummyMovies, onAction = {}) }
}
