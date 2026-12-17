package dev.hdytrfli.onigiri.feature.film.presentation.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.ui.components.SkeletonBox
import dev.hdytrfli.onigiri.ui.components.SkeletonCardShape
import dev.hdytrfli.onigiri.ui.components.SkeletonStyle
import dev.hdytrfli.onigiri.ui.components.rememberSkeletonStyle
import dev.hdytrfli.onigiri.ui.components.skeleton
import dev.hdytrfli.onigiri.ui.components.skeletonBackdrop
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.GridSize
import dev.hdytrfli.onigiri.ui.utils.HeaderRailHeight
import dev.hdytrfli.onigiri.ui.utils.LocalBackdropRatios
import dev.hdytrfli.onigiri.ui.utils.LocalGridGap
import dev.hdytrfli.onigiri.ui.utils.gridColumns
import dev.hdytrfli.onigiri.ui.utils.pullOverscrollHeight

private const val PosterAspectRatio = 0.66f
private const val LandscapeAspectRatio = 1.77f

/**
 * A scrolling poster grid placeholder that mirrors the real `LazyVerticalGrid` pages: the real
 * section header stays in place and the cells match [ItemCard]'s poster shape, title line and
 * metadata line. It is scrollable on purpose so pull-to-refresh still works while loading.
 */
@Composable
fun PosterGridSkeleton(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    columns: Int = gridColumns(GridSize.POSTER),
    rows: Int = 3,
    sectionTitle: String? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    val skeleton = rememberSkeletonStyle()
    val safeColumns = columns.coerceAtLeast(1)
    LazyVerticalGrid(
        columns = GridCells.Fixed(safeColumns),
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(LocalGridGap.current),
        verticalArrangement = Arrangement.spacedBy(LocalGridGap.current),
    ) {
        section(title = sectionTitle, trailingContent = trailingContent) {
            items(count = safeColumns * rows) { PosterCardSkeleton(skeleton) }
        }
    }
}

/**
 * A scrolling grid of 16:9 landscape cards, mirroring the library tiles on the Media page and other
 * wide-card grids.
 */
@Composable
fun WideGridSkeleton(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    columns: Int = gridColumns(GridSize.THUMBNAIL),
    rows: Int = 3,
) {
    val skeleton = rememberSkeletonStyle()
    val safeColumns = columns.coerceAtLeast(1)
    LazyVerticalGrid(
        columns = GridCells.Fixed(safeColumns),
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(LocalGridGap.current),
        verticalArrangement = Arrangement.spacedBy(LocalGridGap.current),
    ) {
        items(count = safeColumns * rows) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SkeletonBox(
                    modifier = Modifier.fillMaxWidth().aspectRatio(LandscapeAspectRatio),
                    style = skeleton,
                    shape = SkeletonCardShape,
                )
                Spacer(Modifier.height(MaterialTheme.spacings.extraSmall))
                SkeletonBox(
                    modifier = Modifier.fillMaxWidth(0.85f).height(14.dp),
                    style = skeleton,
                )
            }
        }
    }
}

/**
 * A grid of square music cards with the real section header. Album cards are rounded squares,
 * artist cards are circles with centred text, matching `MusicCard`.
 */
@Composable
fun MusicGridSkeleton(
    contentPadding: PaddingValues,
    sectionTitle: String,
    modifier: Modifier = Modifier,
    columns: Int = gridColumns(GridSize.POSTER),
    rows: Int = 3,
    circular: Boolean = false,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    val skeleton = rememberSkeletonStyle()
    val safeColumns = columns.coerceAtLeast(1)
    val cardShape = if (circular) CircleShape else SkeletonCardShape
    val horizontalAlignment = if (circular) Alignment.CenterHorizontally else Alignment.Start
    LazyVerticalGrid(
        columns = GridCells.Fixed(safeColumns),
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(LocalGridGap.current),
        verticalArrangement = Arrangement.spacedBy(LocalGridGap.current),
    ) {
        section(title = sectionTitle, trailingContent = trailingContent) {
            items(count = safeColumns * rows) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = horizontalAlignment,
                ) {
                    SkeletonBox(
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                        style = skeleton,
                        shape = cardShape,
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
                            Modifier.fillMaxWidth(if (circular) 0.4f else 0.55f).height(11.dp),
                        style = skeleton,
                    )
                }
            }
        }
    }
}

/**
 * A list placeholder matching the song tab: the real section header followed by rows with a
 * circular artwork, title/subtitle lines and a trailing duration.
 */
@Composable
fun SongsListSkeleton(
    contentPadding: PaddingValues,
    sectionTitle: String,
    modifier: Modifier = Modifier,
    rows: Int = 8,
) {
    val skeleton = rememberSkeletonStyle()
    LazyColumn(modifier = modifier.fillMaxSize(), contentPadding = contentPadding) {
        item { SectionHeader(title = sectionTitle) }
        items(count = rows) { TrackRowSkeleton(skeleton) }
    }
}

@Composable
private fun TrackRowSkeleton(skeleton: SkeletonStyle) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .height(72.dp)
                .padding(horizontal = MaterialTheme.spacings.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SkeletonBox(modifier = Modifier.size(44.dp), style = skeleton, shape = CircleShape)
        Column(modifier = Modifier.weight(1f).padding(horizontal = MaterialTheme.spacings.small)) {
            SkeletonBox(modifier = Modifier.fillMaxWidth(0.62f).height(14.dp), style = skeleton)
            Spacer(Modifier.height(6.dp))
            SkeletonBox(modifier = Modifier.fillMaxWidth(0.42f).height(11.dp), style = skeleton)
        }
        SkeletonBox(modifier = Modifier.width(28.dp).height(11.dp), style = skeleton)
    }
}

/**
 * A column of horizontal media rows, mirroring the Suggestions and Genres tabs: each row has a
 * title line and a peek of [columns] cards so the skeleton reads as real shelves of content.
 */
@Composable
fun MediaRowsSkeleton(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    rows: Int = 4,
    landscape: Boolean = false,
    columns: Int = gridColumns(if (landscape) GridSize.THUMBNAIL else GridSize.POSTER),
) {
    val skeleton = rememberSkeletonStyle()
    val gap = LocalGridGap.current
    val gutter = MaterialTheme.spacings.gutter
    val safeColumns = columns.coerceAtLeast(1)
    val aspectRatio = if (landscape) LandscapeAspectRatio else PosterAspectRatio
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium),
    ) {
        items(count = rows) { index ->
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = gutter)) {
                SkeletonBox(
                    modifier = Modifier.width(if (index % 2 == 0) 148.dp else 112.dp).height(20.dp),
                    style = skeleton,
                )
                Spacer(Modifier.height(MaterialTheme.spacings.small))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    repeat(safeColumns) {
                        Column(modifier = Modifier.weight(1f)) {
                            SkeletonBox(
                                modifier = Modifier.fillMaxWidth().aspectRatio(aspectRatio),
                                style = skeleton,
                                shape = SkeletonCardShape,
                            )
                            Spacer(Modifier.height(MaterialTheme.spacings.extraSmall))
                            SkeletonBox(
                                modifier = Modifier.fillMaxWidth(0.85f).height(13.dp),
                                style = skeleton,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Loading grid for the mixed media sections on Favorites and Downloads. Placeholder sections follow
 * the same order as the loaded grid: Movies, Shows, Episodes, Books, Audiobooks, Songs, Albums,
 * Artists and Collections, using each kind's card or row shape.
 */
@Composable
fun CollectionGridSkeleton(
    contentPadding: PaddingValues,
    sectionTitle: String,
    modifier: Modifier = Modifier,
    columns: Int = gridColumns(GridSize.POSTER),
    rows: Int = 2,
    extraRows: Int = 1,
) {
    val skeleton = rememberSkeletonStyle()
    val gap = LocalGridGap.current
    val posterColumns = columns.coerceAtLeast(1)
    val thumbnailColumns = gridColumns(GridSize.THUMBNAIL).coerceAtLeast(1)
    val gridColumnCount = leastCommonMultiple(posterColumns, thumbnailColumns)
    val posterSpan = gridColumnCount / posterColumns
    val episodeSpan = gridColumnCount / thumbnailColumns

    LazyVerticalGrid(
        columns = GridCells.Fixed(gridColumnCount),
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        skeletonSectionHeader(64.dp, skeleton)
        items(count = posterColumns, span = { GridItemSpan(posterSpan) }) {
            PosterCardSkeleton(skeleton)
        }
        skeletonSectionHeader(54.dp, skeleton)
        items(count = posterColumns, span = { GridItemSpan(posterSpan) }) {
            PosterCardSkeleton(skeleton)
        }
        skeletonSectionHeader(70.dp, skeleton)
        items(count = thumbnailColumns, span = { GridItemSpan(episodeSpan) }) {
            EpisodeCardSkeleton(skeleton)
        }
        skeletonSectionHeader(58.dp, skeleton)
        items(count = posterColumns, span = { GridItemSpan(posterSpan) }) {
            PosterCardSkeleton(skeleton)
        }
        skeletonSectionHeader(86.dp, skeleton)
        items(count = posterColumns, span = { GridItemSpan(posterSpan) }) {
            PosterCardSkeleton(skeleton)
        }
        skeletonSectionHeader(58.dp, skeleton)
        items(count = 3, span = { GridItemSpan(maxLineSpan) }) { TrackRowSkeleton(skeleton) }
        skeletonSectionHeader(70.dp, skeleton)
        items(count = posterColumns, span = { GridItemSpan(posterSpan) }) {
            PosterCardSkeleton(skeleton)
        }
        skeletonSectionHeader(62.dp, skeleton)
        items(count = posterColumns, span = { GridItemSpan(posterSpan) }) {
            PosterCardSkeleton(skeleton, circular = true)
        }
        skeletonSectionHeader(92.dp, skeleton)
        items(count = posterColumns, span = { GridItemSpan(posterSpan) }) {
            PosterCardSkeleton(skeleton)
        }
    }
}

private fun LazyGridScope.skeletonSectionHeader(titleWidth: Dp, skeleton: SkeletonStyle) {
    item(span = { GridItemSpan(maxLineSpan) }) {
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
}

@Composable
private fun EpisodeCardSkeleton(skeleton: SkeletonStyle) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SkeletonBox(
            modifier = Modifier.fillMaxWidth().aspectRatio(LandscapeAspectRatio),
            style = skeleton,
            shape = SkeletonCardShape,
        )
        Spacer(Modifier.height(MaterialTheme.spacings.extraSmall))
        SkeletonBox(
            modifier = Modifier.fillMaxWidth(0.75f).height(14.dp),
            style = skeleton,
        )
        Spacer(Modifier.height(4.dp))
        SkeletonBox(modifier = Modifier.fillMaxWidth(0.55f).height(11.dp), style = skeleton)
    }
}

private fun leastCommonMultiple(a: Int, b: Int): Int {
    fun gcd(x: Int, y: Int): Int = if (y == 0) x else gcd(y, x % y)
    return a / gcd(a, b) * b
}

/**
 * A non-scrolling poster grid for use inside an already scrolling page, mirroring `GridRows` and
 * the [ItemCard] placeholders above.
 */
@Composable
fun PosterGridRowsSkeleton(
    modifier: Modifier = Modifier,
    columns: Int = gridColumns(GridSize.POSTER),
    rows: Int = 3,
    showMetadata: Boolean = false,
) {
    val skeleton = rememberSkeletonStyle()
    val gap = LocalGridGap.current
    val safeColumns = columns.coerceAtLeast(1)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap)) {
        repeat(rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                repeat(safeColumns) {
                    Box(modifier = Modifier.weight(1f)) {
                        PosterCardSkeleton(skeleton, showMetadata)
                    }
                }
            }
        }
    }
}

@Composable
private fun PosterCardSkeleton(
    skeleton: SkeletonStyle,
    showMetadata: Boolean = false,
    circular: Boolean = false,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (circular) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        SkeletonBox(
            modifier = Modifier.fillMaxWidth().aspectRatio(if (circular) 1f else PosterAspectRatio),
            style = skeleton,
            shape = if (circular) CircleShape else SkeletonCardShape,
        )
        Spacer(Modifier.height(MaterialTheme.spacings.extraSmall))
        SkeletonBox(
            modifier =
                Modifier.fillMaxWidth(if (circular) 0.6f else 0.9f)
                    .height(if (showMetadata) 20.dp else 14.dp),
            style = skeleton,
        )
        if (showMetadata) {
            Spacer(Modifier.height(2.dp))
            SkeletonBox(modifier = Modifier.fillMaxWidth(0.55f).height(16.dp), style = skeleton)
            Spacer(Modifier.height(2.dp))
        } else {
            Spacer(Modifier.height(6.dp))
            SkeletonBox(
                modifier = Modifier.fillMaxWidth(if (circular) 0.4f else 0.45f).height(11.dp),
                style = skeleton,
            )
        }
    }
}

/**
 * A full collection page placeholder: the backdrop header silhouette with title, facts and action
 * row, the overview block and the item grid, matching the geometry of the loaded collection page.
 */
@Composable
fun CollectionPageSkeleton(
    paddingStart: Dp,
    paddingEnd: Dp,
    paddingBottom: Dp,
    modifier: Modifier = Modifier,
) {
    val skeleton = rememberSkeletonStyle()
    val configuration = LocalConfiguration.current
    val landscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val headerHeight =
        configuration.screenHeightDp.dp * LocalBackdropRatios.current.heightFraction()
    val gutter = MaterialTheme.spacings.gutter
    val pillShape = RoundedCornerShape(percent = 50)

    Column(modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        Box(modifier = Modifier.fillMaxWidth().pullOverscrollHeight(headerHeight)) {
            Box(modifier = Modifier.fillMaxSize().skeletonBackdrop(skeleton))
            Column(
                modifier =
                    Modifier.align(if (landscape) Alignment.BottomStart else Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(
                            start = paddingStart,
                            end = paddingEnd,
                            bottom = HeaderRailHeight,
                        ),
                horizontalAlignment =
                    if (landscape) Alignment.Start else Alignment.CenterHorizontally,
            ) {
                SkeletonBox(modifier = Modifier.width(200.dp).height(28.dp), style = skeleton)
                Spacer(Modifier.height(MaterialTheme.spacings.small))
                SkeletonBox(modifier = Modifier.width(150.dp).height(14.dp), style = skeleton)
                Spacer(Modifier.height(MaterialTheme.spacings.default))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SkeletonBox(
                        modifier = Modifier.width(124.dp).height(44.dp),
                        style = skeleton,
                        shape = pillShape,
                    )
                    SkeletonBox(
                        modifier = Modifier.size(44.dp),
                        style = skeleton,
                        shape = CircleShape,
                    )
                }
            }
        }
        Column(modifier = Modifier.padding(horizontal = gutter)) {
            Spacer(Modifier.height(MaterialTheme.spacings.default))
            SkeletonBox(modifier = Modifier.width(108.dp).height(18.dp), style = skeleton)
            Spacer(Modifier.height(MaterialTheme.spacings.small))
            repeat(3) { index ->
                SkeletonBox(
                    modifier = Modifier.fillMaxWidth(if (index == 2) 0.58f else 1f).height(14.dp),
                    style = skeleton,
                )
                if (index < 2) Spacer(Modifier.height(9.dp))
            }
            Spacer(Modifier.height(MaterialTheme.spacings.medium))
        }
        PosterGridRowsSkeleton(
            modifier = Modifier.padding(start = paddingStart, end = paddingEnd),
            rows = 2,
        )
        Spacer(Modifier.height(paddingBottom))
    }
}
