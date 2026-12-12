package dev.hdytrfli.onigiri.feature.film.presentation.components

import android.content.res.Configuration
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.LocalContentColor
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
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
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.request.transformations
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.presentation.home.HomeAction
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.models.FindroidMovie
import dev.hdytrfli.onigiri.models.FindroidShow
import dev.hdytrfli.onigiri.ui.components.AppButton
import dev.hdytrfli.onigiri.ui.components.AppButtonVariant
import dev.hdytrfli.onigiri.ui.components.AppIconButton
import dev.hdytrfli.onigiri.ui.preview.dummyMovies
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme
import dev.hdytrfli.onigiri.ui.theme.Red
import dev.hdytrfli.onigiri.ui.theme.Yellow
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.HeaderRailHeight
import dev.hdytrfli.onigiri.ui.utils.LocalBackdropRatios
import dev.hdytrfli.onigiri.ui.utils.LocalPlaybackLauncher
import dev.hdytrfli.onigiri.ui.utils.LocalTitleImageConfig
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

    FadeHero(heroItems, onAction, modifier)
}

/**
 * Crossfades between the artworks as the finger moves: the drag itself drives the blend, a flick
 * commits immediately, and a slower drag commits past a quarter of the width.
 */
@Composable
private fun FadeHero(
    items: List<FindroidItem>,
    onAction: (HomeAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val itemCount = items.size
    // Remembered so opening an item and coming back returns to the same slide.
    var index by rememberSaveable { mutableIntStateOf(0) }
    var progress by remember(items) { mutableFloatStateOf(0f) }
    var actionsHeight by remember { mutableStateOf(48.dp) }
    var dragging by remember { mutableStateOf(false) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val playbackLauncher = LocalPlaybackLauncher.current
    val density = LocalDensity.current
    val velocityTracker = remember { VelocityTracker() }
    val flingThreshold = with(density) { HERO_FLING_DP.toPx() }

    // Warm the cache and precompute every title before the first slide is shown, so moving
    // between slides never reloads an image or resizes a title.
    val context = LocalContext.current
    val logos = remember(items) { items.mapNotNull { it.images.logo } }
    LaunchedEffect(logos) { LogoAspects.precompute(context, logos) }
    val titlesReady = logos.all { LogoAspects.ratio(it) != null }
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
            item.images.logo?.let { uri ->
                loader.enqueue(
                    ImageRequest.Builder(context)
                        .data(uri)
                        .size(coil3.size.Size(600, 600))
                        .transformations(TrimTransparentTransformation())
                        .crossfade(false)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .build()
                )
            }
        }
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
        HeroSlide(
            item = items[index],
            onAction = onAction,
            modifier = Modifier.graphicsLayer { alpha = 1f - blend },
            actionsHeight = actionsHeight,
            titlesReady = titlesReady,
            parallax = progress,
        )
        neighbor?.let {
            HeroSlide(
                item = it,
                onAction = onAction,
                modifier = Modifier.graphicsLayer { alpha = blend },
                actionsHeight = actionsHeight,
                titlesReady = titlesReady,
                parallax = progress + if (progress < 0f) 1f else -1f,
            )
        }

        val wide = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
        HeroBadgeRow(
            item = items[index],
            modifier =
                Modifier.align(if (wide) Alignment.BottomStart else Alignment.BottomCenter)
                    .padding(
                        start = if (wide) HERO_WIDE_SIDE_PADDING else 0.dp,
                        bottom = HeaderRailHeight + actionsHeight + MaterialTheme.spacings.default,
                    ),
        )

        // One action row for the whole carousel, so it stays put while the slides move; only the
        // watched/favourite indicators change with the commit.
        Box(
            modifier =
                Modifier.align(if (wide) Alignment.BottomStart else Alignment.BottomCenter)
                    .padding(
                        start = if (wide) HERO_WIDE_SIDE_PADDING else 0.dp,
                        bottom = HeaderRailHeight,
                    )
                    .onSizeChanged { actionsHeight = with(density) { it.height.toDp() } }
        ) {
            HeroActions(item = items[index], onAction = onAction)
        }

        // The dots are drawn inside the rail already reserved under the buttons, so they never
        // push the content up and the buttons stay at the same height as on detail pages.
        HeroDots(
            count = itemCount,
            current = index,
            modifier =
                Modifier.align(if (wide) Alignment.BottomStart else Alignment.BottomCenter)
                    .padding(
                        start = if (wide) HERO_WIDE_SIDE_PADDING else 0.dp,
                        bottom = 8.dp,
                    ),
        )
    }
}

@Composable
private fun HeroDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    if (count <= 1) return
    val color = MaterialTheme.colorScheme.onBackground
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { i ->
            val selected = i == current
            Box(
                modifier =
                    Modifier.then(
                            if (selected) {
                                Modifier.width(18.dp).height(8.dp)
                            } else {
                                Modifier.size(8.dp)
                            }
                        )
                        .clip(CircleShape)
                        .background(if (selected) color else color.copy(alpha = 0.35f))
            )
        }
    }
}

@Composable
private fun HeroSlide(
    item: FindroidItem,
    onAction: (HomeAction) -> Unit,
    modifier: Modifier = Modifier,
    actionsHeight: Dp = 48.dp,
    titlesReady: Boolean = true,
    /** -1..1 drag blend; the artwork moves more than the title for a subtle parallax. */
    parallax: Float = 0f,
) {
    val backgroundColor = MaterialTheme.colorScheme.background
    val configuration = LocalConfiguration.current
    val titleConfig = LocalTitleImageConfig.current
    val ratios = LocalBackdropRatios.current

    // The home and detail backdrops share their height, a share of the screen, so moving between
    // them is seamless.
    val heroHeight = configuration.screenHeightDp.dp * ratios.heightFraction()
    val isTablet = configuration.smallestScreenWidthDp >= TABLET_MIN_WIDTH_DP
    val titleFraction = if (isTablet) titleConfig.tabletWidth else titleConfig.portraitWidth
    val titleWidth =
        (minOf(configuration.screenWidthDp, configuration.screenHeightDp) * titleFraction).dp
    val maxTitleHeight = titleWidth * 0.7f

    val wide = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    Box(modifier = modifier.fillMaxWidth().height(heroHeight)) {
        Box(modifier = Modifier.fillMaxSize().clipToBounds().backdropScrim(backgroundColor, wide)) {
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

        if (!titlesReady) return@Box

        Column(
            modifier =
                Modifier.align(if (wide) Alignment.BottomStart else Alignment.BottomCenter)
                    .graphicsLayer {
                        // The backdrop stays put; the title, facts and badges follow the swipe
                        // while the slide fades out.
                        translationX = parallax * size.width * HERO_TITLE_PARALLAX
                    }
                    .then(if (wide) Modifier.widthIn(max = 560.dp) else Modifier.fillMaxWidth())
                    .padding(
                        start = if (wide) HERO_WIDE_SIDE_PADDING else MaterialTheme.spacings.large,
                        end = MaterialTheme.spacings.large,
                        // Space for the persistent action row and a small bottom gap.
                        bottom =
                            HeaderRailHeight +
                                actionsHeight +
                                MaterialTheme.spacings.default +
                                28.dp +
                                MaterialTheme.spacings.small,
                    ),
            horizontalAlignment = if (wide) Alignment.Start else Alignment.CenterHorizontally,
        ) {
            // The title opens the detail page; there is no separate details button.
            val logo = item.images.logo
            // Same rule as detail pages: the precomputed trimmed ratio sizes the slot.
            val ratio = logo?.let { LogoAspects.ratio(it) } ?: (16f / 9f)
            val slotHeight = (titleWidth / ratio).coerceIn(titleWidth / 3f, maxTitleHeight)
            Box(
                modifier =
                    Modifier.width(titleWidth).height(slotHeight).clickable {
                        onAction(HomeAction.OnItemClick(item))
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (logo != null) {
                    HeroLogo(logo = logo, name = item.name)
                } else if (logo == null) {
                    Text(
                        text = item.name,
                        style =
                            MaterialTheme.typography.displaySmall.copy(
                                fontFamily = FontFamily.Serif,
                                textAlign = if (wide) TextAlign.Start else TextAlign.Center,
                            ),
                        textAlign = if (wide) TextAlign.Start else TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.height(MaterialTheme.spacings.small))
            HeroFacts(item = item, alignStart = wide)
        }
    }
}

@Composable
private fun HeroActions(item: FindroidItem, onAction: (HomeAction) -> Unit) {
    val playbackLauncher = LocalPlaybackLauncher.current
    // Keyed on the item so a new slide starts collapsed.
    var expanded by rememberSaveable(item.id) { mutableStateOf(false) }

    Row(
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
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
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandHorizontally(expandFrom = Alignment.End),
            exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.End),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIconButton(
                    onClick = { onAction(HomeAction.TogglePlayed(item)) },
                    content = {
                        Icon(
                            painter = painterResource(CoreR.drawable.ic_check),
                            contentDescription =
                                stringResource(
                                    if (item.played) {
                                        CoreR.string.unmark_as_played
                                    } else {
                                        CoreR.string.mark_as_played
                                    }
                                ),
                            tint = if (item.played) Red else LocalContentColor.current,
                        )
                    },
                )
                AppIconButton(
                    onClick = { onAction(HomeAction.ToggleFavorite(item)) },
                    content = {
                        Icon(
                            painter =
                                painterResource(
                                    if (item.favorite) {
                                        CoreR.drawable.ic_heart_filled
                                    } else {
                                        CoreR.drawable.ic_heart
                                    }
                                ),
                            contentDescription =
                                stringResource(CoreR.string.favorite_button_description),
                            tint = if (item.favorite) Red else LocalContentColor.current,
                        )
                    },
                )
            }
        }
        AppIconButton(
            onClick = { expanded = !expanded },
            variant = AppButtonVariant.Secondary,
            content = {
                Icon(
                    painter = painterResource(CoreR.drawable.ic_ellipsis),
                    contentDescription = stringResource(CoreR.string.more),
                )
            },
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

@Composable
private fun HeroLogo(logo: Uri, name: String) {
    val context = LocalContext.current
    val model =
        remember(context, logo) {
            ImageRequest.Builder(context)
                .data(logo)
                .size(coil3.size.Size(600, 600))
                .transformations(TrimTransparentTransformation())
                .crossfade(false)
                // Cached in memory: the slide swap would otherwise reload and flash.
                .memoryCachePolicy(CachePolicy.ENABLED)
                .build()
        }
    // A plain 16:9 slot (the caller sizes it); the artwork is fitted inside and its own
    // transparent padding is left alone, so nothing shifts between slides.
    AsyncImage(
        model = model,
        contentDescription = name,
        contentScale = ContentScale.Fit,
        placeholder = ColorPainter(Color.Transparent),
        modifier = Modifier.fillMaxSize(),
    )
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
    val duration = formatDuration(item.runtimeTicks)
    // Jellyfin's original title is the title in the item's original language; only show it when it
    //   // differs from the localized title, otherwise it is just the same name twice.
    val originalTitle = item.originalTitle?.takeIf { it.isNotBlank() && it != item.name }
    val facts =
        when (item) {
            is FindroidEpisode ->
                listOfNotNull(
                        listOfNotNull(
                                if (item.parentIndexNumber > 0) {
                                    stringResource(
                                        CoreR.string.season_number,
                                        item.parentIndexNumber,
                                    )
                                } else {
                                    null
                                },
                                stringResource(
                                    CoreR.string.episode_number,
                                    item.indexNumber,
                                ),
                            )
                            .joinToString(" "),
                        duration,
                        year?.toString(),
                    )
                    .joinToString(" • ")
            else ->
                listOfNotNull(
                        originalTitle ?: kind,
                        duration,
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
}

/** Genre/rating badges, drawn as a persistent overlay so they never fade with the slides. */
@Composable
fun HeroBadgeRow(item: FindroidItem, modifier: Modifier = Modifier) {
    val genres =
        when (item) {
            is FindroidMovie -> item.genres
            is FindroidShow -> item.genres
            else -> emptyList()
        }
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

    if (genres.isNotEmpty() || officialRating != null || communityRating != null) {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            genres.take(3).forEach { GenreBadge(genre = it) }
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

private const val HERO_MAX_ITEMS = 8
private const val HERO_AUTO_SCROLL_MS = 7_000L
private const val HERO_FADE_MS = 800
private const val HERO_SETTLE_MS = 240
private const val HERO_COMMIT_FRACTION = 0.25f
private const val TABLET_MIN_WIDTH_DP = 600
private val HERO_WIDE_SIDE_PADDING = 48.dp
private val HERO_FLING_DP = 800.dp
private const val HERO_TITLE_PARALLAX = 0.35f

@Preview(showBackground = true)
@Composable
private fun HomeHeroCarouselPreview() {
    FindroidTheme { HomeHeroCarousel(items = dummyMovies, onAction = {}) }
}
