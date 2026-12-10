package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.presentation.home.HomeAction
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.models.FindroidMovie
import dev.hdytrfli.onigiri.models.FindroidShow
import dev.hdytrfli.onigiri.ui.components.AppButton
import dev.hdytrfli.onigiri.ui.preview.dummyMovies
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme
import dev.hdytrfli.onigiri.ui.theme.Yellow
import dev.hdytrfli.onigiri.ui.theme.spacings
import kotlinx.coroutines.delay

/**
 * The home page's hero: a full-bleed backdrop carousel with the item's logo, its facts and a "View
 * Details" action, plus page dots. It replaces the old suggestions row and sits under the floating
 * toolbar, so the artwork runs to the top edge.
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

    val itemCount = heroItems.size
    // An effectively unbounded pager indexed modulo the item count, so swiping and the auto-scroll
    // keep moving forward and wrap last -> first (and back) with no jump.
    val pagerState =
        rememberPagerState(
            initialPage = (Int.MAX_VALUE / 2).let { it - it % itemCount },
            pageCount = { Int.MAX_VALUE },
        )
    val pagerIsDragged by pagerState.interactionSource.collectIsDraggedAsState()

    if (itemCount > 1 && !pagerIsDragged) {
        LaunchedEffect(pagerState) {
            while (true) {
                delay(HERO_AUTO_SCROLL_MS)
                pagerState.animateScrollToPage(pagerState.currentPage + 1)
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val wide = maxWidth >= WIDE_BREAKPOINT
        Box(modifier = Modifier.fillMaxWidth()) {
            HorizontalPager(state = pagerState, pageSize = PageSize.Fill) { page ->
                heroItems.getOrNull(page % itemCount)?.let { item ->
                    HeroSlide(item = item, onAction = onAction)
                }
            }
            if (itemCount > 1) {
                HeroDots(
                    count = itemCount,
                    current = pagerState.currentPage % itemCount,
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
}

@Composable
private fun HeroSlide(item: FindroidItem, onAction: (HomeAction) -> Unit) {
    val backgroundColor = MaterialTheme.colorScheme.background

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val wide = maxWidth >= WIDE_BREAKPOINT
        val heroHeight =
            if (wide) {
                (maxWidth * 0.45f).coerceIn(340.dp, 560.dp)
            } else {
                (maxWidth * 1.22f).coerceIn(380.dp, 620.dp)
            }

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
            // the page background so the logo, facts and button always have contrast. Wide layouts
            // fade from the left instead, leaving the right side of the artwork clear.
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
                                0.45f to backgroundColor.copy(alpha = 0.92f),
                                0.78f to Color.Transparent,
                                startX = 0f,
                                endX = size.width,
                            )
                    )
                    drawRect(
                        brush =
                            Brush.verticalGradient(
                                colors =
                                    listOf(Color.Transparent, backgroundColor.copy(alpha = 0.75f)),
                                startY = size.height * 0.6f,
                                endY = size.height,
                            )
                    )
                } else {
                    drawRect(
                        brush =
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, backgroundColor),
                                startY = size.height * 0.35f,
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
                    AsyncImage(
                        model = logo,
                        contentDescription = item.name,
                        contentScale = ContentScale.Fit,
                        modifier =
                            Modifier.heightIn(max = if (wide) 96.dp else 72.dp)
                                .widthIn(max = if (wide) 420.dp else 300.dp),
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
                AppButton(onClick = { onAction(HomeAction.OnItemClick(item)) }) {
                    Text(stringResource(CoreR.string.view_details))
                }
            }
        }
    }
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
private val WIDE_BREAKPOINT = 600.dp
private val HERO_WIDE_SIDE_PADDING = 48.dp

@Preview(showBackground = true)
@Composable
private fun HomeHeroCarouselPreview() {
    FindroidTheme { HomeHeroCarousel(items = dummyMovies, onAction = {}) }
}
