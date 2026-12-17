package dev.hdytrfli.onigiri.feature.film.presentation.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.ui.components.SkeletonBox
import dev.hdytrfli.onigiri.ui.components.SkeletonCardShape
import dev.hdytrfli.onigiri.ui.components.SkeletonLineShape
import dev.hdytrfli.onigiri.ui.components.SkeletonStyle
import dev.hdytrfli.onigiri.ui.components.rememberSkeletonStyle
import dev.hdytrfli.onigiri.ui.components.skeletonBackdrop
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.GridSize
import dev.hdytrfli.onigiri.ui.utils.HeaderRailHeight
import dev.hdytrfli.onigiri.ui.utils.LocalBackdropRatios
import dev.hdytrfli.onigiri.ui.utils.LocalGridGap
import dev.hdytrfli.onigiri.ui.utils.gridColumns
import dev.hdytrfli.onigiri.ui.utils.pullOverscrollHeight
import dev.hdytrfli.onigiri.ui.utils.titleLogoSize

private val SkeletonPillShape = RoundedCornerShape(percent = 50)

/**
 * The first-load silhouette of Home: the full-bleed hero with its title, facts, badges and actions,
 * followed by the rows the real page starts with. Row geometry follows the user's grid settings, so
 * the loaded page settles in without the sections jumping to a different size.
 */
@Composable
fun HomeSkeleton(
    bottomPadding: Dp = 0.dp,
    topInset: Dp = 0.dp,
    showHero: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val skeleton = rememberSkeletonStyle()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium),
    ) {
        if (showHero) {
            item(key = "home-hero-skeleton") { HomeHeroSkeleton(skeleton) }
        } else {
            item(key = "home-top-inset-skeleton") { Spacer(Modifier.height(topInset)) }
        }
        item(key = "home-resume-skeleton") {
            HomeSectionSkeleton(
                titleWidth = 168.dp,
                gridSize = GridSize.THUMBNAIL,
                skeleton = skeleton,
            )
        }
        item(key = "home-next-up-skeleton") {
            HomeSectionSkeleton(
                titleWidth = 96.dp,
                gridSize = GridSize.THUMBNAIL,
                skeleton = skeleton,
            )
        }
        item(key = "home-view-skeleton") {
            HomeSectionSkeleton(
                titleWidth = 184.dp,
                gridSize = GridSize.POSTER,
                showAction = true,
                skeleton = skeleton,
            )
        }
        item(key = "home-books-skeleton") {
            HomeSectionSkeleton(
                titleWidth = 132.dp,
                gridSize = GridSize.POSTER,
                showAction = true,
                skeleton = skeleton,
            )
        }
    }
}

/** The same full-bleed geometry as [HomeHeroCarousel], with a scrim so it blends into the page. */
@Composable
private fun HomeHeroSkeleton(skeleton: SkeletonStyle) {
    val configuration = LocalConfiguration.current
    val wide = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val heroHeight = configuration.screenHeightDp.dp * LocalBackdropRatios.current.heightFraction()
    val titleSize = titleLogoSize()
    val titleHeight = (titleSize.minWidth / 2.4f).coerceAtMost(titleSize.maxHeight)
    val gutter = MaterialTheme.spacings.gutter
    val background = MaterialTheme.colorScheme.background

    Box(modifier = Modifier.fillMaxWidth().pullOverscrollHeight(heroHeight).clipToBounds()) {
        Box(
            modifier =
                Modifier.fillMaxSize().skeletonBackdrop(skeleton).backdropScrim(background, wide)
        )

        Column(
            modifier =
                Modifier.align(if (wide) Alignment.BottomStart else Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = gutter, end = gutter, bottom = HeaderRailHeight),
            horizontalAlignment = if (wide) Alignment.Start else Alignment.CenterHorizontally,
        ) {
            SkeletonBox(
                modifier = Modifier.width(titleSize.minWidth).height(titleHeight),
                style = skeleton,
                shape = SkeletonLineShape,
            )
            Spacer(Modifier.height(MaterialTheme.spacings.small))
            SkeletonBox(
                modifier = Modifier.width(titleSize.minWidth * 0.62f).height(16.dp),
                style = skeleton,
                shape = SkeletonLineShape,
            )
            Spacer(Modifier.height(MaterialTheme.spacings.small))
            Row(
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SkeletonBox(
                    modifier = Modifier.width(64.dp).height(24.dp),
                    style = skeleton,
                    shape = SkeletonPillShape,
                )
                SkeletonBox(
                    modifier = Modifier.width(46.dp).height(24.dp),
                    style = skeleton,
                    shape = SkeletonPillShape,
                )
                SkeletonBox(
                    modifier = Modifier.width(58.dp).height(24.dp),
                    style = skeleton,
                    shape = SkeletonPillShape,
                )
            }
            Spacer(Modifier.height(MaterialTheme.spacings.default))
            Row(
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SkeletonBox(
                    modifier = Modifier.width(150.dp).height(48.dp),
                    style = skeleton,
                    shape = SkeletonPillShape,
                )
                SkeletonBox(
                    modifier = Modifier.size(48.dp),
                    style = skeleton,
                    shape = CircleShape,
                )
            }
        }

        // The hero's page dots sit in the same bottom rail as the real carousel.
        Row(
            modifier =
                Modifier.align(if (wide) Alignment.BottomStart else Alignment.BottomCenter)
                    .padding(start = if (wide) gutter else 0.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SkeletonBox(
                modifier = Modifier.width(18.dp).height(8.dp),
                style = skeleton,
                shape = CircleShape,
            )
            repeat(3) {
                SkeletonBox(
                    modifier = Modifier.size(8.dp),
                    style = skeleton,
                    shape = CircleShape,
                )
            }
        }
    }
}

/** A section title with the real 44dp header height and a row of cards at the grid's width. */
@Composable
private fun HomeSectionSkeleton(
    titleWidth: Dp,
    gridSize: GridSize,
    skeleton: SkeletonStyle,
    showAction: Boolean = false,
) {
    val gutter = MaterialTheme.spacings.gutter
    val gap = LocalGridGap.current
    val columns = gridColumns(gridSize).coerceAtLeast(1)
    val aspectRatio = if (gridSize == GridSize.THUMBNAIL) 1.77f else 0.66f

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val availableWidth =
            (maxWidth - gutter * 2f - gap * (columns - 1).toFloat()).coerceAtLeast(0.dp)
        val cardWidth = (availableWidth / columns.toFloat()).coerceAtLeast(96.dp)

        Column {
            Row(
                modifier = Modifier.fillMaxWidth().height(44.dp).padding(horizontal = gutter),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SkeletonBox(
                    modifier = Modifier.width(titleWidth).height(18.dp),
                    style = skeleton,
                    shape = SkeletonLineShape,
                )
                if (showAction) {
                    SkeletonBox(
                        modifier = Modifier.size(24.dp),
                        style = skeleton,
                        shape = CircleShape,
                    )
                }
            }
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = gutter),
                horizontalArrangement = Arrangement.spacedBy(gap),
                userScrollEnabled = false,
            ) {
                items(count = columns + 1) { index ->
                    HomeCardSkeleton(
                        width = cardWidth,
                        aspectRatio = aspectRatio,
                        titleFraction = if (index % 2 == 0) 0.82f else 0.68f,
                        skeleton = skeleton,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeCardSkeleton(
    width: Dp,
    aspectRatio: Float,
    titleFraction: Float,
    skeleton: SkeletonStyle,
) {
    Column(modifier = Modifier.width(width)) {
        SkeletonBox(
            modifier = Modifier.fillMaxWidth().aspectRatio(aspectRatio),
            style = skeleton,
            shape = SkeletonCardShape,
        )
        Spacer(Modifier.height(6.dp))
        SkeletonBox(
            modifier = Modifier.fillMaxWidth(titleFraction).height(13.dp),
            style = skeleton,
            shape = SkeletonLineShape,
        )
        Spacer(Modifier.height(5.dp))
        SkeletonBox(
            modifier = Modifier.fillMaxWidth(titleFraction * 0.62f).height(10.dp),
            style = skeleton,
            shape = SkeletonLineShape,
        )
    }
}

/**
 * Search loading placeholders mirror the grouped results: one section per supported group kind in
 * result order, with the card shape, avatar circle, episode thumbnail or track row that group uses.
 */
@Composable
fun HomeSearchSkeleton(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val skeleton = rememberSkeletonStyle()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium),
    ) {
        item(key = "search-people") {
            SearchCardRowSkeleton(
                titleWidth = 72.dp,
                circular = true,
                aspectRatio = 1f,
                columns = gridColumns(GridSize.AVATAR),
                skeleton = skeleton,
            )
        }
        item(key = "search-movies") {
            SearchCardRowSkeleton(
                titleWidth = 64.dp,
                circular = false,
                aspectRatio = 2f / 3f,
                skeleton = skeleton,
            )
        }
        item(key = "search-shows") {
            SearchCardRowSkeleton(
                titleWidth = 54.dp,
                circular = false,
                aspectRatio = 2f / 3f,
                skeleton = skeleton,
            )
        }
        item(key = "search-episodes") {
            SearchCardRowSkeleton(
                titleWidth = 70.dp,
                circular = false,
                aspectRatio = 16f / 9f,
                columns = gridColumns(GridSize.THUMBNAIL),
                skeleton = skeleton,
            )
        }
        item(key = "search-books") {
            SearchCardRowSkeleton(
                titleWidth = 58.dp,
                circular = false,
                aspectRatio = 2f / 3f,
                skeleton = skeleton,
            )
        }
        item(key = "search-audiobooks") {
            SearchCardRowSkeleton(
                titleWidth = 86.dp,
                circular = false,
                aspectRatio = 2f / 3f,
                skeleton = skeleton,
            )
        }
        item(key = "search-songs") { SearchSongsSkeleton(titleWidth = 58.dp, skeleton = skeleton) }
        item(key = "search-albums") {
            SearchCardRowSkeleton(
                titleWidth = 70.dp,
                circular = false,
                aspectRatio = 1f,
                skeleton = skeleton,
            )
        }
        item(key = "search-artists") {
            SearchCardRowSkeleton(
                titleWidth = 62.dp,
                circular = true,
                aspectRatio = 1f,
                skeleton = skeleton,
            )
        }
        item(key = "search-collections") {
            SearchCardRowSkeleton(
                titleWidth = 92.dp,
                circular = false,
                aspectRatio = 2f / 3f,
                skeleton = skeleton,
            )
        }
    }
}

@Composable
private fun SearchSectionTitleSkeleton(
    titleWidth: Dp,
    skeleton: SkeletonStyle,
) {
    Box(
        modifier =
            Modifier.fillMaxWidth()
                .height(44.dp)
                .padding(horizontal = MaterialTheme.spacings.gutter),
        contentAlignment = Alignment.CenterStart,
    ) {
        SkeletonBox(
            modifier = Modifier.width(titleWidth).height(20.dp),
            style = skeleton,
        )
    }
}

@Composable
private fun SearchCardRowSkeleton(
    titleWidth: Dp,
    circular: Boolean,
    aspectRatio: Float,
    skeleton: SkeletonStyle,
    columns: Int = gridColumns(GridSize.POSTER),
) {
    val gap = LocalGridGap.current
    val count = columns.coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.extraSmall)) {
        SearchSectionTitleSkeleton(titleWidth = titleWidth, skeleton = skeleton)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.spacings.gutter),
            horizontalArrangement = Arrangement.spacedBy(gap),
        ) {
            repeat(count) {
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment =
                        if (circular) Alignment.CenterHorizontally else Alignment.Start,
                ) {
                    SkeletonBox(
                        modifier = Modifier.fillMaxWidth().aspectRatio(aspectRatio),
                        style = skeleton,
                        shape = if (circular) CircleShape else SkeletonCardShape,
                    )
                    Spacer(Modifier.height(MaterialTheme.spacings.small))
                    SkeletonBox(
                        modifier =
                            Modifier.fillMaxWidth(if (circular) 0.6f else 0.8f).height(13.dp),
                        style = skeleton,
                    )
                    Spacer(Modifier.height(4.dp))
                    SkeletonBox(
                        modifier =
                            Modifier.fillMaxWidth(if (circular) 0.4f else 0.45f).height(11.dp),
                        style = skeleton,
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchSongsSkeleton(
    titleWidth: Dp,
    skeleton: SkeletonStyle,
) {
    Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.extraSmall)) {
        SearchSectionTitleSkeleton(titleWidth = titleWidth, skeleton = skeleton)
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.spacings.gutter)
        ) {
            repeat(4) { index ->
                Row(
                    modifier = Modifier.fillMaxWidth().height(72.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SkeletonBox(
                        modifier = Modifier.size(44.dp),
                        style = skeleton,
                        shape = CircleShape,
                    )
                    Spacer(Modifier.width(MaterialTheme.spacings.small))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SkeletonBox(
                            modifier =
                                Modifier.fillMaxWidth(if (index % 2 == 0) 0.55f else 0.68f)
                                    .height(14.dp),
                            style = skeleton,
                        )
                        SkeletonBox(
                            modifier =
                                Modifier.fillMaxWidth(if (index % 2 == 0) 0.36f else 0.44f)
                                    .height(11.dp),
                            style = skeleton,
                        )
                    }
                    Spacer(Modifier.width(MaterialTheme.spacings.small))
                    SkeletonBox(modifier = Modifier.width(34.dp).height(11.dp), style = skeleton)
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeSkeletonPreview() {
    FindroidTheme { HomeSkeleton(bottomPadding = 24.dp) }
}

@Preview(showBackground = true)
@Composable
private fun HomeSearchSkeletonPreview() {
    FindroidTheme { HomeSearchSkeleton(contentPadding = PaddingValues(16.dp)) }
}
