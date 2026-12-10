package dev.hdytrfli.onigiri.feature.film.presentation.components

import android.content.res.Configuration
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.presentation.home.HomeAction
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.models.FindroidMovie
import dev.hdytrfli.onigiri.models.FindroidShow
import dev.hdytrfli.onigiri.models.Resolution
import dev.hdytrfli.onigiri.ui.components.AppButton
import dev.hdytrfli.onigiri.ui.components.AppButtonVariant
import dev.hdytrfli.onigiri.ui.components.AppIconButton
import dev.hdytrfli.onigiri.ui.preview.dummyMovies
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme
import dev.hdytrfli.onigiri.ui.theme.Yellow
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.LocalBackdropRatios
import dev.hdytrfli.onigiri.ui.utils.LocalPlaybackLauncher
import dev.hdytrfli.onigiri.ui.utils.LocalTitleImageConfig
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.MediaStreamType

/**
 * The home page's hero: a full-bleed backdrop carousel with the item's logo, its facts, Play and
 * View details actions, plus page dots. It replaces the old suggestions row and sits under the
 * floating toolbar, so the artwork runs to the top edge.
 *
 * Compact widths centre everything under the artwork. Wide widths (landscape, tablets) put the
 * logo, facts and dots on the left and leave the right side to the backdrop, so the subject keeps
 * the space it was framed for.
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

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val wide = maxWidth >= WIDE_BREAKPOINT
        FadeHero(heroItems, onAction, wide)
    }
}

/**
 * Crossfades between the artworks as the finger moves: the drag itself drives the blend, a flick
 * commits immediately, and a slower drag commits past a quarter of the width.
 */
@Composable
private fun FadeHero(items: List<FindroidItem>, onAction: (HomeAction) -> Unit, wide: Boolean) {
    val itemCount = items.size
    // Remembered so opening an item and coming back returns to the same slide.
    var index by rememberSaveable { mutableIntStateOf(0) }
    var actionsExpanded by rememberSaveable { mutableStateOf(false) }
    var progress by remember(items) { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val playbackLauncher = LocalPlaybackLauncher.current
    val density = LocalDensity.current
    val velocityTracker = remember { VelocityTracker() }
    val flingThreshold = with(density) { HERO_FLING_DP.toPx() }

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
        moveTo(-1f, HERO_FADE_MS)
    }

    val neighbor =
        when {
            progress < -0.001f -> items[(index + 1) % itemCount]
            progress > 0.001f -> items[(index - 1 + itemCount) % itemCount]
            else -> null
        }
    val blend = abs(progress)

    Box(
        modifier =
            Modifier.fillMaxWidth().pointerInput(items) {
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
        HeroSlide(
            item = items[index],
            onAction = onAction,
            modifier = Modifier.graphicsLayer { alpha = 1f - blend },
            parallax = progress,
        )
        neighbor?.let {
            HeroSlide(
                item = it,
                onAction = onAction,
                modifier = Modifier.graphicsLayer { alpha = blend },
                parallax = progress + if (progress < 0f) 1f else -1f,
            )
        }

        // The actions belong to every slide, so they stay put instead of fading with the art.
        val actionItem = items[index]
        Row(
            modifier =
                Modifier.align(if (wide) Alignment.BottomStart else Alignment.BottomCenter)
                    .padding(
                        start = if (wide) HERO_WIDE_SIDE_PADDING else 0.dp,
                        bottom = 44.dp,
                    ),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppButton(
                onClick = {
                    playbackLauncher.launch(
                        itemId = actionItem.id,
                        itemKind = actionItem.playbackKind(),
                        startFromBeginning = false,
                    )
                }
            ) {
                Icon(
                    painter = painterResource(CoreR.drawable.ic_play),
                    contentDescription = null,
                )
                Text(stringResource(CoreR.string.play))
            }
            AnimatedVisibility(
                visible = actionsExpanded,
                enter = fadeIn() + expandHorizontally(expandFrom = Alignment.End),
                exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.End),
            ) {
                AppButton(
                    onClick = { onAction(HomeAction.OnItemClick(actionItem)) },
                    variant = AppButtonVariant.Secondary,
                ) {
                    Text(stringResource(CoreR.string.view_details))
                }
            }
            AppIconButton(
                onClick = { actionsExpanded = !actionsExpanded },
                variant = AppButtonVariant.Secondary,
                content = {
                    Icon(
                        painter = painterResource(CoreR.drawable.ic_ellipsis),
                        contentDescription = stringResource(CoreR.string.more),
                    )
                },
            )
        }

        if (itemCount > 1) {
            HeroDots(
                count = itemCount,
                current = index,
                modifier =
                    Modifier.align(if (wide) Alignment.BottomStart else Alignment.BottomCenter)
                        .padding(
                            start = if (wide) HERO_WIDE_SIDE_PADDING else 0.dp,
                            bottom = MaterialTheme.spacings.default,
                        ),
            )
        }
    }
}

@Composable
private fun HeroSlide(
    item: FindroidItem,
    onAction: (HomeAction) -> Unit,
    modifier: Modifier = Modifier,
    /** -1..1 drag blend; the artwork moves more than the title for a subtle parallax. */
    parallax: Float = 0f,
) {
    val backgroundColor = MaterialTheme.colorScheme.background
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val titleConfig = LocalTitleImageConfig.current
    val ratios = LocalBackdropRatios.current

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val wide = maxWidth >= WIDE_BREAKPOINT
        // The home and detail backdrops share their ratio, so moving between them is seamless.
        val heroHeight = maxWidth / (if (isLandscape) ratios.landscape else ratios.portrait)

        Box(modifier = Modifier.fillMaxWidth().height(heroHeight)) {
            Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
                val backdrop = item.images.backdrop
                val context = LocalContext.current
                val placeholder =
                    rememberBlurHashPainter(
                        hash = item.images.backdropBlurHash,
                        width = BLUR_HASH_LANDSCAPE_WIDTH,
                        height = BLUR_HASH_LANDSCAPE_HEIGHT,
                    )
                if (backdrop != null) {
                    val model =
                        remember(context, backdrop) {
                            ImageRequest.Builder(context)
                                .data(backdrop)
                                // Keep it in the memory cache: the carousel reuses the same art
                                // across slides, and a disk reload showed as a flash.
                                .memoryCachePolicy(CachePolicy.ENABLED)
                                .build()
                        }
                    AsyncImage(
                        model = model,
                        contentDescription = null,
                        placeholder = placeholder,
                        modifier =
                            Modifier.fillMaxSize().graphicsLayer {
                                // Oversized so the parallax shift never exposes an edge or leaves a
                                // hard cut at the sides.
                                scaleX = HERO_BACKDROP_SCALE
                                scaleY = HERO_BACKDROP_SCALE
                                translationX = parallax * size.width * HERO_BACKDROP_PARALLAX
                            },
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Box(
                        modifier =
                            Modifier.fillMaxSize()
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    )
                }
            }

            // Darken the top a little for the status bar and toolbar, then fade the artwork into
            // the page background so the logo, facts and buttons always have contrast. Wide
            // layouts fade from the left instead, leaving the right side of the artwork clear, and
            // both fades run to full background at the bottom edge so it never ends in a seam.
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush =
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent),
                            startY = 0f,
                            endY = size.height * 0.35f,
                        )
                )
                if (wide) {
                    drawRect(
                        brush =
                            Brush.horizontalGradient(
                                0f to backgroundColor,
                                0.34f to backgroundColor.copy(alpha = 0.95f),
                                0.55f to backgroundColor.copy(alpha = 0.62f),
                                0.82f to Color.Transparent,
                                startX = 0f,
                                endX = size.width,
                            )
                    )
                    drawRect(
                        brush =
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.45f to Color.Transparent,
                                0.78f to backgroundColor.copy(alpha = 0.55f),
                                1f to backgroundColor,
                                startY = 0f,
                                endY = size.height,
                            )
                    )
                } else {
                    drawRect(
                        brush =
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.22f to Color.Transparent,
                                0.52f to backgroundColor.copy(alpha = 0.5f),
                                0.78f to backgroundColor.copy(alpha = 0.9f),
                                1f to backgroundColor,
                                startY = 0f,
                                endY = size.height,
                            )
                    )
                }
            }

            Column(
                modifier =
                    Modifier.align(if (wide) Alignment.BottomStart else Alignment.BottomCenter)
                        .graphicsLayer {
                            // The title moves less than the backdrop, which reads as parallax.
                            translationX = parallax * size.width * HERO_TITLE_PARALLAX
                        }
                        .padding(
                            start =
                                if (wide) {
                                    HERO_WIDE_SIDE_PADDING
                                } else {
                                    MaterialTheme.spacings.large
                                },
                            end =
                                if (wide) {
                                    HERO_WIDE_SIDE_PADDING
                                } else {
                                    MaterialTheme.spacings.large
                                },
                            // Leaves room for the fixed actions and dots drawn above the slides.
                            bottom = HERO_CONTENT_BOTTOM_PADDING,
                        )
                        .then(
                            if (wide) Modifier.widthIn(max = 560.dp) else Modifier.fillMaxWidth()
                        ),
                horizontalAlignment = if (wide) Alignment.Start else Alignment.CenterHorizontally,
            ) {
                val logo = item.images.logo
                if (logo != null) {
                    // The same width fraction as detail-page titles, but the box follows the logo's
                    // own aspect ratio so a wide, short logo leaves no empty band above the facts.
                    HeroLogo(
                        logo = logo,
                        name = item.name,
                        maxWidth =
                            (configuration.screenWidthDp.dp *
                                    (if (isLandscape) {
                                        titleConfig.landscapeWidth
                                    } else {
                                        titleConfig.portraitWidth
                                    }))
                                .coerceAtMost(if (wide) 420.dp else 300.dp),
                        maxHeight = if (wide) 170.dp else 140.dp,
                        alignment = if (wide) Alignment.BottomStart else Alignment.BottomCenter,
                    )
                } else {
                    Text(
                        text = item.name,
                        style =
                            (if (wide) {
                                    MaterialTheme.typography.displayMedium
                                } else {
                                    MaterialTheme.typography.displaySmall
                                })
                                .copy(
                                    fontFamily = FontFamily.Serif,
                                    textAlign = if (wide) TextAlign.Start else TextAlign.Center,
                                ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.height(MaterialTheme.spacings.medium))
                HeroFacts(item = item, alignStart = wide)
            }
        }
    }
}

private fun FindroidItem.playbackKind(): BaseItemKind =
    when (this) {
        is FindroidMovie -> BaseItemKind.MOVIE
        is FindroidShow -> BaseItemKind.SERIES
        is FindroidEpisode -> BaseItemKind.EPISODE
        else -> BaseItemKind.VIDEO
    }

@Composable
private fun HeroLogo(
    logo: Uri,
    name: String,
    maxWidth: Dp,
    maxHeight: Dp,
    alignment: Alignment,
) {
    val context = LocalContext.current
    val model =
        remember(context, logo) {
            ImageRequest.Builder(context)
                .data(logo)
                // Cached in memory: the slide swap would otherwise reload and flash.
                .memoryCachePolicy(CachePolicy.ENABLED)
                .build()
        }
    // A fixed-size slot with the artwork pinned to its bottom: the title always sits on the same
    // baseline, so changing slides never shifts the layout, and tall logos stay height-clamped.
    Box(
        modifier = Modifier.width(maxWidth).height(maxHeight),
        contentAlignment = alignment,
    ) {
        AsyncImage(
            model = model,
            contentDescription = name,
            contentScale = ContentScale.Fit,
            alignment = alignment,
            placeholder = ColorPainter(Color.Transparent),
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
fun HeroFacts(item: FindroidItem, alignStart: Boolean) {
    val textAlign = if (alignStart) TextAlign.Start else TextAlign.Center
    val genres =
        when (item) {
            is FindroidMovie -> item.genres
            is FindroidShow -> item.genres
            else -> emptyList()
        }
    val year =
        when (item) {
            is FindroidMovie -> item.productionYear ?: item.premiereDate?.year
            is FindroidShow -> item.productionYear
            is FindroidEpisode -> item.premiereDate?.year
            else -> null
        }
    val kind =
        when (item) {
            is FindroidMovie -> stringResource(CoreR.string.hero_kind_movie)
            is FindroidShow -> stringResource(CoreR.string.hero_kind_show)
            is FindroidEpisode -> stringResource(CoreR.string.hero_kind_episode)
            else -> null
        }
    val runtime = formatRuntime(item.runtimeTicks)
    // Jellyfin's original title is the title in the item's original language; only show it when it
    //   // differs from the localized title, otherwise it is just the same name twice.
    val originalTitle = item.originalTitle?.takeIf { it.isNotBlank() && it != item.name }
    val facts =
        when (item) {
            is FindroidEpisode ->
                listOfNotNull(
                        buildString {
                            if (item.parentIndexNumber > 0) append("S${item.parentIndexNumber}")
                            append("E${item.indexNumber}")
                        },
                        runtime,
                        year?.toString(),
                    )
                    .joinToString(" • ")
            else ->
                listOfNotNull(
                        originalTitle ?: kind,
                        genres.take(3).joinToString(" • ").takeIf { it.isNotBlank() },
                        year?.toString(),
                    )
                    .joinToString(" • ")
        }

    Text(
        text = facts,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
        textAlign = textAlign,
    )

    val officialRating =
        when (item) {
            is FindroidMovie -> item.officialRating
            is FindroidShow -> item.officialRating
            else -> null
        }?.takeIf { it.isNotBlank() }
    val communityRating =
        when (item) {
            is FindroidMovie -> item.communityRating
            is FindroidShow -> item.communityRating
            else -> null
        }

    val resolution =
        item.sources
            .firstOrNull()
            ?.mediaStreams
            ?.firstOrNull { it.type == MediaStreamType.VIDEO }
            ?.height
            ?.let { height ->
                when {
                    height >= 2000 -> Resolution.UHD
                    height >= 1000 -> Resolution.HD
                    else -> Resolution.SD
                }
            }

    if (resolution != null || officialRating != null || communityRating != null) {
        Spacer(Modifier.height(MaterialTheme.spacings.small))
        Row(
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            resolution?.let { ResolutionBadge(resolution = it.raw) }
            officialRating?.let { AgeRatingBadge(rating = it) }
            communityRating?.let {
                Icon(
                    painter = painterResource(CoreR.drawable.ic_star),
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = Yellow,
                )
                Text(
                    text = "%.1f".format(it),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                )
            }
        }
    }
}

@Composable
private fun HeroDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    val dotColor = MaterialTheme.colorScheme.onBackground
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { index ->
            val selected = index == current
            val width by
                animateDpAsState(
                    targetValue = if (selected) 22.dp else 8.dp,
                    label = "hero-dot",
                )
            Box(
                modifier =
                    Modifier.height(8.dp)
                        .width(width)
                        .clip(CircleShape)
                        .background(if (selected) dotColor else dotColor.copy(alpha = 0.35f))
            )
        }
    }
}

/** "2h 6m" for an hour or more, "48m" otherwise. */
@Composable
private fun formatRuntime(runtimeTicks: Long): String? {
    val minutes = (runtimeTicks / 600_000_000).toInt()
    if (minutes <= 0) return null
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours > 0 && rest > 0 -> stringResource(CoreR.string.hero_runtime_hours, hours, rest)
        hours > 0 -> stringResource(CoreR.string.hero_runtime_hours_only, hours)
        else -> stringResource(CoreR.string.hero_runtime_minutes, minutes)
    }
}

private const val HERO_MAX_ITEMS = 8
private const val HERO_AUTO_SCROLL_MS = 7_000L
private const val HERO_FADE_MS = 800
private const val HERO_SETTLE_MS = 240
private const val HERO_COMMIT_FRACTION = 0.25f
private val HERO_FLING_DP = 800.dp
private const val HERO_BACKDROP_PARALLAX = 0.10f
private const val HERO_TITLE_PARALLAX = 0.03f
private const val HERO_BACKDROP_SCALE = 1.16f
private val HERO_CONTENT_BOTTOM_PADDING = 112.dp
private val WIDE_BREAKPOINT = 600.dp
private val HERO_WIDE_SIDE_PADDING = 48.dp

@Preview(showBackground = true)
@Composable
private fun HomeHeroCarouselPreview() {
    FindroidTheme { HomeHeroCarousel(items = dummyMovies, onAction = {}) }
}
