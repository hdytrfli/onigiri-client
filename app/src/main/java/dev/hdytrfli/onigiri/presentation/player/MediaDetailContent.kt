package dev.hdytrfli.onigiri.presentation.player

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.presentation.components.InfoText
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemTitle
import dev.hdytrfli.onigiri.feature.film.presentation.components.OverviewText
import dev.hdytrfli.onigiri.feature.film.presentation.components.VideoMetadataBar
import dev.hdytrfli.onigiri.feature.film.presentation.components.backdropScrim
import dev.hdytrfli.onigiri.feature.film.presentation.components.rememberBlurHashPainter
import dev.hdytrfli.onigiri.feature.film.presentation.mediadetail.MediaDetailState
import dev.hdytrfli.onigiri.models.FindroidItemPerson
import dev.hdytrfli.onigiri.ui.components.LabelSublabelDefaults
import dev.hdytrfli.onigiri.ui.components.SkeletonBox
import dev.hdytrfli.onigiri.ui.components.SkeletonLineShape
import dev.hdytrfli.onigiri.ui.components.SkeletonStyle
import dev.hdytrfli.onigiri.ui.components.asLabelStyle
import dev.hdytrfli.onigiri.ui.components.asSublabelStyle
import dev.hdytrfli.onigiri.ui.components.rememberSkeletonStyle
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.LocalBackdropRatios
import dev.hdytrfli.onigiri.ui.utils.appearOnLoad
import dev.hdytrfli.onigiri.ui.utils.rememberResolvedTitle

/**
 * Everything shared by the media-detail, episodes and playback-options sheets: backdrop, title,
 * year/runtime/ratings, video metadata pills, description and the genres/director/writers table.
 */
@Composable
fun MediaDetailHeader(detail: MediaDetailState) {
    if (detail.isLoading) {
        MediaDetailSkeleton(includeCast = false, modifier = Modifier.fillMaxWidth())
        return
    }

    val backdropUri = detail.backdropUri
    val resolvedTitle =
        rememberResolvedTitle(
            name = detail.title.orEmpty(),
            logoUri = detail.logoUri?.let { android.net.Uri.parse(it) },
        )
    Column(modifier = Modifier.fillMaxWidth()) {
        // One gap size between every item - title, subtitle, metadata, overview and info - so
        // the sheet never mixes tight and loose spacing.
        if (backdropUri != null) {
            BackdropHeader(
                backdropUri = backdropUri,
                detail = detail,
                modifier = Modifier.appearOnLoad(index = 0, lift = 10.dp),
            )
        }
        Column(
            modifier =
                Modifier.padding(
                    start = MaterialTheme.spacings.default,
                    end = MaterialTheme.spacings.default,
                )
        ) {
            if (backdropUri == null) {
                detail.title?.let {
                    Text(
                        text = resolvedTitle.text,
                        style = MaterialTheme.typography.titleMedium.asLabelStyle(),
                        modifier = Modifier.appearOnLoad(index = 1, lift = 10.dp),
                    )
                    if (detail.subtitle != null) Spacer(LabelSublabelDefaults.Gap)
                }
                detail.subtitle?.let { subtitle ->
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium.asSublabelStyle(),
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                        modifier = Modifier.appearOnLoad(index = 2, lift = 8.dp),
                    )
                    Spacer(Modifier.height(MaterialTheme.spacings.gutter))
                }
            }
            MetadataRow(detail)
            Spacer(Modifier.height(MaterialTheme.spacings.gutter))
            detail.videoMetadata?.let { videoMetadata ->
                Box(modifier = Modifier.appearOnLoad(index = 4, lift = 8.dp)) {
                    VideoMetadataBar(videoMetadata)
                }
                Spacer(Modifier.height(MaterialTheme.spacings.gutter))
            }
            detail.overview
                ?.takeIf { it.isNotBlank() }
                ?.let { overview ->
                    OverviewText(
                        text = overview,
                        maxCollapsedLines = 4,
                        maxExpandedLines =
                            if (
                                androidx.compose.ui.platform.LocalConfiguration.current
                                    .smallestScreenWidthDp >= 600
                            ) {
                                8
                            } else {
                                6
                            },
                        modifier = Modifier.appearOnLoad(index = 5, lift = 8.dp),
                    )
                    Spacer(Modifier.height(MaterialTheme.spacings.gutter))
                }
            if (
                detail.directors.isNotEmpty() ||
                    detail.writers.isNotEmpty() ||
                    detail.studios.isNotEmpty() ||
                    !detail.originalLanguage.isNullOrBlank()
            ) {
                Box(modifier = Modifier.appearOnLoad(index = 6, lift = 8.dp)) {
                    InfoText(
                        directors = detail.directors,
                        writers = detail.writers,
                        studios = detail.studios,
                        originalLanguage = detail.originalLanguage,
                    )
                }
                Spacer(Modifier.height(MaterialTheme.spacings.gutter))
            }
        }
    }
}

/** Read-only media details shown in the player, mirroring the movie/episode detail page. */
@Composable
fun MediaDetailContent(detail: MediaDetailState) {
    if (detail.isLoading) {
        MediaDetailSkeleton(modifier = Modifier.fillMaxSize())
        return
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        MediaDetailHeader(detail)

        if (detail.actors.isNotEmpty()) {
            Column(
                modifier =
                    Modifier.padding(
                            start = MaterialTheme.spacings.default,
                            end = MaterialTheme.spacings.default,
                            bottom = MaterialTheme.spacings.default,
                        )
                        .appearOnLoad(index = 6, lift = 8.dp),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium),
            ) {
                Text(
                    text = stringResource(CoreR.string.cast_amp_crew),
                    style = MaterialTheme.typography.titleMedium,
                )
                detail.actors.forEach { person -> PersonRow(person = person) }
            }
        }

        if (detail.guestStars.isNotEmpty()) {
            Column(
                modifier =
                    Modifier.padding(
                            start = MaterialTheme.spacings.default,
                            end = MaterialTheme.spacings.default,
                            bottom = MaterialTheme.spacings.default,
                        )
                        .appearOnLoad(index = 6, lift = 8.dp),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium),
            ) {
                Text(
                    text = stringResource(CoreR.string.guest_stars),
                    style = MaterialTheme.typography.titleMedium,
                )
                detail.guestStars.forEach { person -> PersonRow(person = person) }
            }
        }
    }
}

/** Mirrors the player detail sheet - backdrop, title, facts, overview, info and cast rows. */
@Composable
private fun MediaDetailSkeleton(modifier: Modifier = Modifier, includeCast: Boolean = true) {
    val skeleton = rememberSkeletonStyle()
    val gutter = MaterialTheme.spacings.default
    val pill = RoundedCornerShape(percent = 50)
    Column(modifier = modifier.verticalScroll(rememberScrollState())) {
        SkeletonBox(
            modifier = Modifier.fillMaxWidth().aspectRatio(LocalBackdropRatios.current.playerSheet),
            style = skeleton,
            shape = RectangleShape,
        )
        Column(
            modifier = Modifier.padding(horizontal = gutter).padding(top = gutter),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.gutter),
        ) {
            SkeletonBox(
                modifier = Modifier.fillMaxWidth(0.55f).height(24.dp),
                style = skeleton,
                shape = SkeletonLineShape,
            )
            SkeletonBox(
                modifier = Modifier.fillMaxWidth(0.34f).height(14.dp),
                style = skeleton,
                shape = SkeletonLineShape,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small)) {
                listOf(44.dp, 62.dp, 50.dp).forEach { width ->
                    SkeletonBox(
                        modifier = Modifier.width(width).height(20.dp),
                        style = skeleton,
                        shape = pill,
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small)) {
                listOf(1f, 0.94f, 0.88f, 0.6f).forEach { fraction ->
                    SkeletonBox(
                        modifier = Modifier.fillMaxWidth(fraction).height(14.dp),
                        style = skeleton,
                        shape = SkeletonLineShape,
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small)) {
                repeat(3) { index ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SkeletonBox(
                            modifier =
                                Modifier.width(if (index == 1) 72.dp else 58.dp).height(14.dp),
                            style = skeleton,
                            shape = SkeletonLineShape,
                        )
                        SkeletonBox(
                            modifier =
                                Modifier.fillMaxWidth(if (index == 2) 0.45f else 0.36f)
                                    .height(14.dp),
                            style = skeleton,
                            shape = SkeletonLineShape,
                        )
                    }
                }
            }
            if (includeCast) {
                SkeletonBox(
                    modifier =
                        Modifier.padding(top = MaterialTheme.spacings.small)
                            .width(128.dp)
                            .height(20.dp),
                    style = skeleton,
                    shape = SkeletonLineShape,
                )
                Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium)) {
                    repeat(2) { index ->
                        MediaDetailPersonSkeleton(
                            skeleton = skeleton,
                            nameFraction = if (index == 0) 0.52f else 0.4f,
                        )
                    }
                }
            } else {
                Box(modifier = Modifier.height(MaterialTheme.spacings.default))
            }
        }
    }
}

@Composable
private fun MediaDetailPersonSkeleton(skeleton: SkeletonStyle, nameFraction: Float) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium),
    ) {
        SkeletonBox(modifier = Modifier.size(56.dp), style = skeleton, shape = CircleShape)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.extraSmall),
        ) {
            SkeletonBox(
                modifier = Modifier.fillMaxWidth(nameFraction).height(16.dp),
                style = skeleton,
                shape = SkeletonLineShape,
            )
            SkeletonBox(
                modifier = Modifier.fillMaxWidth(nameFraction * 0.6f).height(12.dp),
                style = skeleton,
                shape = SkeletonLineShape,
            )
        }
    }
}

@Composable
private fun MetadataRow(detail: MediaDetailState) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        detail.year?.let { year ->
            Text(
                text = year.toString(),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.appearOnLoad(index = 3, lift = 6.dp),
            )
        }
        detail.runtimeMinutes?.let { runtime ->
            Text(
                text = stringResource(CoreR.string.runtime_minutes, runtime),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.appearOnLoad(index = 4, lift = 6.dp),
            )
        }
        detail.officialRating?.let { rating ->
            Text(
                text = rating,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.appearOnLoad(index = 5, lift = 6.dp),
            )
        }
        detail.communityRating?.let { rating ->
            Text(
                text = "%.1f".format(rating),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.appearOnLoad(index = 6, lift = 6.dp),
            )
        }
    }
}

@Composable
private fun BackdropHeader(
    backdropUri: String,
    detail: MediaDetailState,
    modifier: Modifier = Modifier,
) {
    val backgroundColor = MaterialTheme.colorScheme.background
    val context = LocalContext.current
    val backdrop =
        remember(context, backdropUri) {
            ImageRequest.Builder(context)
                .data(backdropUri)
                // Backdrops are multi-megabyte bitmaps: served from disk, not the heap.
                .memoryCachePolicy(CachePolicy.DISABLED)
                .build()
        }
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .aspectRatio(LocalBackdropRatios.current.playerSheet)
                .clipToBounds()
    ) {
        Box(
            modifier =
                Modifier.fillMaxSize()
                    .backdropScrim(
                        backgroundColor,
                        androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
                            android.content.res.Configuration.ORIENTATION_LANDSCAPE,
                    )
        ) {
            AsyncImage(
                model = backdrop,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
        Column(
            modifier =
                Modifier.align(Alignment.BottomStart)
                    .padding(
                        start = MaterialTheme.spacings.default,
                        end = MaterialTheme.spacings.default,
                        bottom = MaterialTheme.spacings.gutter,
                    ),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.gutter),
        ) {
            BoxWithConstraints(modifier = Modifier.appearOnLoad(index = 1, lift = 10.dp)) {
                val resolvedTitle =
                    rememberResolvedTitle(
                        name = detail.title.orEmpty(),
                        logoUri = detail.logoUri?.let { android.net.Uri.parse(it) },
                    )
                ItemTitle(
                    title = resolvedTitle.text,
                    logoUri = resolvedTitle.logoUri,
                    compact = false,
                    alignStart = true,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Start,
                    // Half the sheet's width, not half the screen's.
                    widthDp = maxWidth * 0.5f,
                )
            }
            detail.subtitle?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                    modifier = Modifier.appearOnLoad(index = 2, lift = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun PersonRow(person: FindroidItemPerson) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val context = LocalContext.current
        val avatar =
            remember(context, person.image.uri) {
                ImageRequest.Builder(context)
                    .data(person.image.uri)
                    // Keep small avatars cached so scrolled rows don't show blanks.
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .build()
            }
        val blur =
            rememberBlurHashPainter(
                hash = person.image.blurHash,
                width = 56,
                height = 56,
            )
        AsyncImage(
            model = avatar,
            contentDescription = null,
            placeholder = blur ?: ColorPainter(MaterialTheme.colorScheme.surfaceContainerHigh),
            modifier =
                Modifier.size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainer),
            contentScale = ContentScale.Crop,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = person.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium.asLabelStyle(),
            )
            if (person.role.isNotBlank()) {
                Spacer(LabelSublabelDefaults.Gap)
                Text(
                    text = person.role,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall.asSublabelStyle(),
                )
            }
        }
    }
}
