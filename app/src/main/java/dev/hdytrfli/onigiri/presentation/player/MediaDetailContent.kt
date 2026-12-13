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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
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
import dev.hdytrfli.onigiri.ui.components.AppLoadingIndicator
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.LocalBackdropRatios

/**
 * Everything shared by the media-detail, episodes and playback-options sheets: backdrop, title,
 * year/runtime/ratings, video metadata pills, description and the genres/director/writers table.
 */
@Composable
fun MediaDetailHeader(detail: MediaDetailState) {
    if (detail.isLoading) return

    val backdropUri = detail.backdropUri
    Column(modifier = Modifier.fillMaxWidth()) {
        // One gap size between every item - title, subtitle, metadata, overview and info - so
        // the sheet never mixes tight and loose spacing.
        if (backdropUri != null) {
            BackdropHeader(backdropUri = backdropUri, detail = detail)
        }
        Column(
            modifier =
                Modifier.padding(
                    start = MaterialTheme.spacings.default,
                    end = MaterialTheme.spacings.default,
                )
        ) {
            if (backdropUri == null) {
                detail.title?.let { title ->
                    Text(text = title, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(MaterialTheme.spacings.gutter))
                }
                detail.subtitle?.let { subtitle ->
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                    )
                    Spacer(Modifier.height(MaterialTheme.spacings.gutter))
                }
            }
            MetadataRow(detail)
            Spacer(Modifier.height(MaterialTheme.spacings.gutter))
            detail.videoMetadata?.let { videoMetadata ->
                VideoMetadataBar(videoMetadata)
                Spacer(Modifier.height(MaterialTheme.spacings.gutter))
            }
            detail.overview
                ?.takeIf { it.isNotBlank() }
                ?.let { overview ->
                    OverviewText(text = overview, maxCollapsedLines = 4)
                    Spacer(Modifier.height(MaterialTheme.spacings.gutter))
                }
            if (
                detail.genres.isNotEmpty() || detail.director != null || detail.writers.isNotEmpty()
            ) {
                InfoText(
                    genres = detail.genres,
                    director = detail.director,
                    writers = detail.writers,
                )
                Spacer(Modifier.height(MaterialTheme.spacings.gutter))
            }
        }
    }
}

/** Read-only media details shown in the player, mirroring the movie/episode detail page. */
@Composable
fun MediaDetailContent(detail: MediaDetailState) {
    if (detail.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            AppLoadingIndicator()
        }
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
                    ),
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
                    ),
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

@Composable
private fun MetadataRow(detail: MediaDetailState) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        detail.year?.let { year ->
            Text(text = year.toString(), style = MaterialTheme.typography.bodyMedium)
        }
        detail.runtimeMinutes?.let { runtime ->
            Text(
                text = stringResource(CoreR.string.runtime_minutes, runtime),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        detail.officialRating?.let { rating ->
            Text(text = rating, style = MaterialTheme.typography.bodyMedium)
        }
        detail.communityRating?.let { rating ->
            Text(text = "%.1f".format(rating), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun BackdropHeader(backdropUri: String, detail: MediaDetailState) {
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
            Modifier.fillMaxWidth()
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
            BoxWithConstraints {
                ItemTitle(
                    title = detail.title.orEmpty(),
                    logoUri = detail.logoUri?.let { android.net.Uri.parse(it) },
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
                style = MaterialTheme.typography.bodyMedium,
            )
            if (person.role.isNotBlank()) {
                Text(
                    text = person.role,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
