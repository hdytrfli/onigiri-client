package dev.hdytrfli.onigiri.feature.film.presentation.music

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.ui.components.SkeletonBox
import dev.hdytrfli.onigiri.ui.components.SkeletonCardShape
import dev.hdytrfli.onigiri.ui.components.SkeletonStyle
import dev.hdytrfli.onigiri.ui.components.rememberSkeletonStyle
import dev.hdytrfli.onigiri.ui.components.skeletonBackdrop
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.GridSize
import dev.hdytrfli.onigiri.ui.utils.HeaderRailHeight
import dev.hdytrfli.onigiri.ui.utils.LocalBackdropRatios
import dev.hdytrfli.onigiri.ui.utils.LocalGridGap
import dev.hdytrfli.onigiri.ui.utils.gridColumns
import dev.hdytrfli.onigiri.ui.utils.pullOverscrollHeight
import dev.hdytrfli.onigiri.ui.utils.rememberSafePadding

/** Which music detail page the skeleton mirrors: an album's song list or an artist's album grid. */
enum class MusicDetailKind {
    ALBUM,
    ARTIST,
}

private val BadgeShape = RoundedCornerShape(percent = 50)

/**
 * A silhouette of the album/artist detail pages: the same screen-height backdrop with the title,
 * facts, badges and action row anchored at its bottom, then the overview and the page's own
 * content - song rows for an album, a poster grid and a circular artist row for an artist.
 */
@Composable
fun MusicDetailSkeleton(kind: MusicDetailKind, modifier: Modifier = Modifier) {
    val skeleton = rememberSkeletonStyle()
    val safePadding = rememberSafePadding()
    val configuration = LocalConfiguration.current
    val wide = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val headerHeight =
        configuration.screenHeightDp.dp * LocalBackdropRatios.current.heightFraction()
    val paddingStart = safePadding.start + MaterialTheme.spacings.gutter
    val paddingEnd = safePadding.end + MaterialTheme.spacings.gutter

    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        MusicDetailHeaderSkeleton(
            headerHeight = headerHeight,
            wide = wide,
            paddingStart = paddingStart,
            paddingEnd = paddingEnd,
            skeleton = skeleton,
        )
        when (kind) {
            MusicDetailKind.ALBUM -> {
                MusicOverviewSkeleton(
                    paddingStart = paddingStart,
                    paddingEnd = paddingEnd,
                    skeleton = skeleton,
                )
                MusicSongsSkeleton(paddingStart = paddingStart, skeleton = skeleton)
                MusicSectionTitleSkeleton(
                    titleWidth = 140.dp,
                    paddingStart = paddingStart,
                    paddingEnd = paddingEnd,
                    badgeWidth = null,
                    topGap = MaterialTheme.spacings.medium,
                    skeleton = skeleton,
                )
                MusicCardsRowSkeleton(
                    paddingStart = paddingStart,
                    paddingEnd = paddingEnd,
                    circular = false,
                    skeleton = skeleton,
                )
            }
            MusicDetailKind.ARTIST -> {
                MusicOverviewSkeleton(
                    paddingStart = paddingStart,
                    paddingEnd = paddingEnd,
                    skeleton = skeleton,
                )
                MusicSectionTitleSkeleton(
                    titleWidth = 84.dp,
                    paddingStart = paddingStart,
                    paddingEnd = paddingEnd,
                    badgeWidth = 26.dp,
                    topGap = MaterialTheme.spacings.medium,
                    skeleton = skeleton,
                )
                MusicAlbumsGridSkeleton(
                    paddingStart = paddingStart,
                    paddingEnd = paddingEnd,
                    skeleton = skeleton,
                )
                MusicSectionTitleSkeleton(
                    titleWidth = 120.dp,
                    paddingStart = paddingStart,
                    paddingEnd = paddingEnd,
                    badgeWidth = null,
                    topGap = MaterialTheme.spacings.medium,
                    skeleton = skeleton,
                )
                MusicCardsRowSkeleton(
                    paddingStart = paddingStart,
                    paddingEnd = paddingEnd,
                    circular = true,
                    skeleton = skeleton,
                )
            }
        }
        Spacer(Modifier.height(MaterialTheme.spacings.medium))
    }
}

/** Mirrors MusicDetailHeader: a full-bleed backdrop with the title block at its bottom edge. */
@Composable
private fun MusicDetailHeaderSkeleton(
    headerHeight: Dp,
    wide: Boolean,
    paddingStart: Dp,
    paddingEnd: Dp,
    skeleton: SkeletonStyle,
) {
    val small = MaterialTheme.spacings.small
    Box(modifier = Modifier.fillMaxWidth().pullOverscrollHeight(headerHeight).clipToBounds()) {
        Box(modifier = Modifier.fillMaxSize().skeletonBackdrop(skeleton))
        Column(
            modifier =
                Modifier.align(if (wide) Alignment.BottomStart else Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = paddingStart, end = paddingEnd, bottom = HeaderRailHeight),
            horizontalAlignment = if (wide) Alignment.Start else Alignment.CenterHorizontally,
        ) {
            SkeletonBox(
                modifier = Modifier.width(200.dp).height(32.dp),
                style = skeleton,
            )
            Spacer(Modifier.height(small))
            SkeletonBox(
                modifier = Modifier.width(140.dp).height(14.dp),
                style = skeleton,
            )
            Spacer(Modifier.height(small))
            Row(
                horizontalArrangement = Arrangement.spacedBy(small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SkeletonBox(
                    modifier = Modifier.width(56.dp).height(24.dp),
                    style = skeleton,
                    shape = BadgeShape,
                )
                SkeletonBox(
                    modifier = Modifier.width(44.dp).height(24.dp),
                    style = skeleton,
                    shape = BadgeShape,
                )
            }
            Spacer(Modifier.height(MaterialTheme.spacings.default))
            Row(
                horizontalArrangement = Arrangement.spacedBy(small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SkeletonBox(
                    modifier = Modifier.width(112.dp).height(48.dp),
                    style = skeleton,
                    shape = BadgeShape,
                )
                SkeletonBox(
                    modifier = Modifier.width(48.dp).height(48.dp),
                    style = skeleton,
                    shape = BadgeShape,
                )
            }
        }
    }
}

/** Mirrors the overview block both music pages render under the header. */
@Composable
private fun MusicOverviewSkeleton(
    paddingStart: Dp,
    paddingEnd: Dp,
    skeleton: SkeletonStyle,
) {
    Column(modifier = Modifier.padding(start = paddingStart, end = paddingEnd)) {
        Spacer(Modifier.height(MaterialTheme.spacings.medium))
        SkeletonBox(
            modifier = Modifier.width(112.dp).height(20.dp),
            style = skeleton,
        )
        Spacer(Modifier.height(MaterialTheme.spacings.small))
        repeat(3) { index ->
            SkeletonBox(
                modifier = Modifier.fillMaxWidth(OverviewLineWidths[index]).height(14.dp),
                style = skeleton,
            )
            if (index < 2) Spacer(Modifier.height(MaterialTheme.spacings.small))
        }
    }
}

private val OverviewLineWidths = listOf(1f, 0.96f, 0.62f)

/** Mirrors the album's songs section: the title row with its count badge, then the song rows. */
@Composable
private fun MusicSongsSkeleton(paddingStart: Dp, skeleton: SkeletonStyle) {
    val dividerColor = DividerDefaults.color.copy(alpha = 0.2f)
    Column(modifier = Modifier.fillMaxWidth()) {
        MusicSectionTitleSkeleton(
            titleWidth = 72.dp,
            paddingStart = paddingStart,
            paddingEnd = 0.dp,
            badgeWidth = 26.dp,
            topGap = MaterialTheme.spacings.medium,
            skeleton = skeleton,
        )
        repeat(6) { index ->
            MusicSongRowSkeleton(horizontalPadding = paddingStart, skeleton = skeleton)
            if (index < 5) {
                HorizontalDivider(
                    color = dividerColor,
                    modifier = Modifier.padding(horizontal = paddingStart),
                )
            }
        }
    }
}

/** Mirrors one song row: the circular cover, the title/subtitle lines and the runtime. */
@Composable
private fun MusicSongRowSkeleton(horizontalPadding: Dp, skeleton: SkeletonStyle) {
    Row(
        modifier =
            Modifier.fillMaxWidth().padding(horizontal = horizontalPadding, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium),
    ) {
        SkeletonBox(
            modifier = Modifier.width(44.dp).height(44.dp),
            style = skeleton,
            shape = CircleShape,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.extraSmall),
        ) {
            SkeletonBox(
                modifier = Modifier.fillMaxWidth(0.55f).height(14.dp),
                style = skeleton,
            )
            SkeletonBox(
                modifier = Modifier.fillMaxWidth(0.32f).height(12.dp),
                style = skeleton,
            )
        }
        SkeletonBox(
            modifier = Modifier.width(30.dp).height(12.dp),
            style = skeleton,
        )
    }
}

/** Mirrors the artist's album grid: equal-width square cards over a poster grid row. */
@Composable
private fun MusicAlbumsGridSkeleton(
    paddingStart: Dp,
    paddingEnd: Dp,
    skeleton: SkeletonStyle,
) {
    val gap = LocalGridGap.current
    val columns = gridColumns(GridSize.POSTER).coerceAtLeast(1)
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = paddingStart, end = paddingEnd),
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        repeat(columns) {
            Column(modifier = Modifier.weight(1f)) {
                SkeletonBox(
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                    style = skeleton,
                    shape = SkeletonCardShape,
                )
                Spacer(Modifier.height(MaterialTheme.spacings.small))
                SkeletonBox(
                    modifier = Modifier.fillMaxWidth(0.75f).height(14.dp),
                    style = skeleton,
                )
                Spacer(Modifier.height(MaterialTheme.spacings.extraSmall))
                SkeletonBox(
                    modifier = Modifier.fillMaxWidth(0.5f).height(12.dp),
                    style = skeleton,
                )
            }
        }
    }
}

/** Mirrors DetailMusicAlbumRow/DetailMusicArtistRow: a horizontally clipped row of music cards. */
@Composable
private fun MusicCardsRowSkeleton(
    paddingStart: Dp,
    paddingEnd: Dp,
    circular: Boolean,
    skeleton: SkeletonStyle,
) {
    val gap = LocalGridGap.current
    val columns = gridColumns(GridSize.POSTER).coerceAtLeast(1)
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().clipToBounds()) {
        val cardWidth =
            ((maxWidth - paddingStart - paddingEnd - gap * (columns - 1)) / columns).coerceAtLeast(
                72.dp
            )
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = paddingStart),
            horizontalArrangement = Arrangement.spacedBy(gap),
        ) {
            repeat(columns) {
                Column(
                    modifier = Modifier.width(cardWidth),
                    horizontalAlignment =
                        if (circular) Alignment.CenterHorizontally else Alignment.Start,
                ) {
                    SkeletonBox(
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                        style = skeleton,
                        shape = if (circular) CircleShape else SkeletonCardShape,
                    )
                    Spacer(Modifier.height(MaterialTheme.spacings.small))
                    SkeletonBox(
                        modifier = Modifier.fillMaxWidth(0.75f).height(14.dp),
                        style = skeleton,
                    )
                    if (!circular) {
                        Spacer(Modifier.height(MaterialTheme.spacings.extraSmall))
                        SkeletonBox(
                            modifier = Modifier.fillMaxWidth(0.5f).height(12.dp),
                            style = skeleton,
                        )
                    }
                }
            }
        }
    }
}

/** Mirrors SectionHeader: a fixed 44dp title row with an optional trailing count badge. */
@Composable
private fun MusicSectionTitleSkeleton(
    titleWidth: Dp,
    paddingStart: Dp,
    paddingEnd: Dp,
    badgeWidth: Dp?,
    topGap: Dp,
    skeleton: SkeletonStyle,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(topGap))
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .height(44.dp)
                    .padding(start = paddingStart, end = paddingEnd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SkeletonBox(
                modifier = Modifier.width(titleWidth).height(20.dp),
                style = skeleton,
            )
            if (badgeWidth != null) {
                SkeletonBox(
                    modifier = Modifier.width(badgeWidth).height(20.dp),
                    style = skeleton,
                    shape = BadgeShape,
                )
            }
        }
    }
}
