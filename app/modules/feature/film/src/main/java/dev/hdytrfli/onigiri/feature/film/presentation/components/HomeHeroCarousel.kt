package dev.hdytrfli.onigiri.feature.film.presentation.components

import android.content.res.Configuration
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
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
import dev.hdytrfli.onigiri.ui.components.AppButton
import dev.hdytrfli.onigiri.ui.components.AppButtonVariant
import dev.hdytrfli.onigiri.ui.preview.dummyMovies
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme
import dev.hdytrfli.onigiri.ui.theme.Yellow
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.LocalPlaybackLauncher
import dev.hdytrfli.onigiri.ui.utils.LocalTitleImageConfig
import kotlinx.coroutines.delay
import org.jellyfin.sdk.model.api.BaseItemKind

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

/** Crossfade between the artworks; a horizontal drag still moves to the next/previous one. */
@Composable
private fun FadeHero(items: List<FindroidItem>, onAction: (HomeAction) -> Unit, wide: Boolean) {
    val itemCount = items.size
    var index by remember(items) { mutableIntStateOf(0) }
    var dragging by remember { mutableStateOf(false) }
    var dragDistance by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(index, dragging, itemCount) {
        if (itemCount <= 1 || dragging) return@LaunchedEffect
        delay(HERO_AUTO_SCROLL_MS)
        index = (index + 1) % itemCount
    }

    // While the finger is down the hero follows it a little; on release it settles back as the
    // crossfade switches slides.
    val density = LocalDensity.current
    val maxFollowPx = with(density) { HERO_DRAG_MAX.toPx() }
    val dragFollow by
        animateFloatAsState(
            targetValue =
                if (dragging) {
                    (dragDistance * HERO_DRAG_FOLLOW).coerceIn(-maxFollowPx, maxFollowPx)
                } else {
                    0f
                },
            animationSpec = tween(durationMillis = if (dragging) 0 else HERO_DRAG_SETTLE_MS),
            label = "hero-drag-follow",
        )

    Box(
        // The drag lives on the container, not on an overlay: an overlay would sit on top of the
        // page's buttons and swallow their taps.
        modifier =
            Modifier.fillMaxWidth()
                .graphicsLayer { translationX = dragFollow }
                .pointerInput(items) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            dragging = true
                            dragDistance = 0f
                        },
                        onHorizontalDrag = { change, amount ->
                            change.consume()
                            dragDistance += amount
                        },
                        onDragEnd = {
                            val threshold = size.width * HERO_DRAG_THRESHOLD
                            if (itemCount > 1) {
                                if (dragDistance <= -threshold) {
                                    index = (index + 1) % itemCount
                                } else if (dragDistance >= threshold) {
                                    index = (index - 1 + itemCount) % itemCount
                                }
                            }
                            dragging = false
                        },
                        onDragCancel = { dragging = false },
                    )
                }
    ) {
        AnimatedContent(
            targetState = index,
            transitionSpec = {
                val forward = targetState > initialState
                val shift = { width: Int ->
                    if (forward) width / HERO_SHIFT_DIVISOR else -width / HERO_SHIFT_DIVISOR
                }
                (fadeIn(tween(durationMillis = HERO_FADE_MS)) +
                    slideInHorizontally(tween(durationMillis = HERO_FADE_MS)) {
                        shift(it)
                    }) togetherWith
                    (fadeOut(tween(durationMillis = HERO_FADE_MS)) +
                        slideOutHorizontally(tween(durationMillis = HERO_FADE_MS)) { -shift(it) })
            },
            label = "hero-fade",
        ) { current ->
            items.getOrNull(current)?.let { item -> HeroSlide(item = item, onAction = onAction) }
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
private fun HeroSlide(item: FindroidItem, onAction: (HomeAction) -> Unit) {
    val backgroundColor = MaterialTheme.colorScheme.background
    val playbackLauncher = LocalPlaybackLauncher.current

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val titleConfig = LocalTitleImageConfig.current

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val wide = maxWidth >= WIDE_BREAKPOINT
        // Jellyfin's hero artwork is square in portrait and 2:1 in landscape, on every device.
        val heroHeight = if (isLandscape) maxWidth / 2f else maxWidth

        Box(modifier = Modifier.fillMaxWidth().height(heroHeight)) {
            val backdrop = item.images.backdrop
            if (backdrop != null) {
                AsyncImage(
                    model = backdrop,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Box(
                    modifier =
                        Modifier.fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                )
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
                            bottom = 52.dp,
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
                        alignment = if (wide) Alignment.CenterStart else Alignment.Center,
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

                Spacer(Modifier.height(MaterialTheme.spacings.medium))
                Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small)) {
                    AppButton(
                        onClick = {
                            playbackLauncher.launch(
                                itemId = item.id,
                                itemKind = item.playbackKind(),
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
                    AppButton(
                        onClick = { onAction(HomeAction.OnItemClick(item)) },
                        variant = AppButtonVariant.Secondary,
                    ) {
                        Text(stringResource(CoreR.string.view_details))
                    }
                }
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
    // Unknown until the image loads; the placeholder box keeps the layout stable meanwhile.
    var aspect by remember(logo) { mutableStateOf<Float?>(null) }
    val model =
        remember(context, logo) {
            ImageRequest.Builder(context)
                .data(logo)
                // Logos are one-off images: served from disk, not the bitmap pool.
                .memoryCachePolicy(CachePolicy.DISABLED)
                .build()
        }
    val ratio = aspect ?: (16f / 9f)
    val heightFromWidth = maxWidth / ratio
    val boxWidth = if (heightFromWidth <= maxHeight) maxWidth else maxHeight * ratio
    val boxHeight = if (heightFromWidth <= maxHeight) heightFromWidth else maxHeight

    AsyncImage(
        model = model,
        contentDescription = name,
        contentScale = ContentScale.Fit,
        alignment = alignment,
        onSuccess = { state ->
            val image = state.result.image
            if (image.height > 0) {
                aspect = image.width.toFloat() / image.height.toFloat()
            }
        },
        modifier = Modifier.width(boxWidth).height(boxHeight),
    )
}

@Composable
private fun HeroFacts(item: FindroidItem, alignStart: Boolean) {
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
    val facts =
        listOfNotNull(
                kind,
                genres.take(2).joinToString(" • ").takeIf { it.isNotBlank() },
                runtime,
                year?.toString(),
            )
            .joinToString(" • ")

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

    if (officialRating != null || communityRating != null) {
        Spacer(Modifier.height(MaterialTheme.spacings.small))
        Row(
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            officialRating?.let { AgeRatingBadge(rating = it) }
            communityRating?.let {
                Icon(
                    painter = painterResource(CoreR.drawable.ic_star),
                    contentDescription = null,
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
private const val HERO_DRAG_FOLLOW = 0.18f
private const val HERO_DRAG_SETTLE_MS = 220
private const val HERO_SHIFT_DIVISOR = 12
private val HERO_DRAG_MAX = 40.dp
private const val HERO_DRAG_THRESHOLD = 0.15f
private val WIDE_BREAKPOINT = 600.dp
private val HERO_WIDE_SIDE_PADDING = 48.dp

@Preview(showBackground = true)
@Composable
private fun HomeHeroCarouselPreview() {
    FindroidTheme { HomeHeroCarousel(items = dummyMovies, onAction = {}) }
}
