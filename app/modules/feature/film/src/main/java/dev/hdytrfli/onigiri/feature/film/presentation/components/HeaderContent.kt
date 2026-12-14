package dev.hdytrfli.onigiri.feature.film.presentation.components

import android.net.Uri
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.models.FindroidBook
import dev.hdytrfli.onigiri.models.FindroidBoxSet
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.models.FindroidMovie
import dev.hdytrfli.onigiri.models.FindroidShow
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.LocalHeaderWide

/** Header content sits bottom-left in landscape and bottom-centre otherwise. */
@Composable
fun BoxScope.headerContentModifier(paddingStart: Dp, paddingEnd: Dp): Modifier =
    Modifier.align(if (LocalHeaderWide.current) Alignment.BottomStart else Alignment.BottomCenter)
        .padding(start = paddingStart, end = paddingEnd)

/** Matching horizontal alignment for the header's content column. */
@Composable
fun headerHorizontalAlignment(): Alignment.Horizontal =
    if (LocalHeaderWide.current) Alignment.Start else Alignment.CenterHorizontally

/**
 * The facts line and the badge row, with the same content and spacing on every header. Every item
 * type gets badges - including episodes and seasons - so no header ends up with an empty row.
 */
@Composable
fun HeaderFacts(
    item: FindroidItem,
    modifier: Modifier = Modifier,
    factsOverride: String? = null,
    labelsOverride: List<String>? = null,
    ageRating: String? = null,
    rating: Float? = null,
) {
    val alignStart = LocalHeaderWide.current
    val textAlign = if (alignStart) TextAlign.Start else TextAlign.Center

    val genres =
        when (item) {
            is FindroidMovie -> item.genres
            is FindroidShow -> item.genres
            is FindroidBook -> item.genres
            is FindroidBoxSet -> item.genres
            else -> emptyList()
        }
    val year =
        when (item) {
            is FindroidMovie -> item.productionYear ?: item.premiereDate?.year
            is FindroidShow -> item.productionYear
            is FindroidEpisode -> item.premiereDate?.year
            is FindroidBook -> item.productionYear ?: item.premiereDate?.year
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
    val seasonsCount =
        when (item) {
            is FindroidShow ->
                item.seasonCount.takeIf { it > 0 } ?: item.seasons.size.takeIf { it > 0 }
            else -> null
        }
    val secondaryFact =
        seasonsCount?.let { count ->
            if (count == 1) {
                stringResource(CoreR.string.one_season)
            } else {
                stringResource(CoreR.string.seasons_count, count)
            }
        } ?: duration
    val originalTitle = item.originalTitle?.takeIf { it.isNotBlank() && it != item.name }
    val facts =
        factsOverride
            ?: when (item) {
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
                                    stringResource(CoreR.string.episode_number, item.indexNumber),
                                )
                                .joinToString(" ")
                                .takeIf { it.isNotBlank() },
                            duration,
                            year?.toString(),
                        )
                        .joinToString(" • ")
                else ->
                    listOfNotNull(originalTitle ?: kind, secondaryFact, year?.toString())
                        .joinToString(" • ")
            }
    val officialRating =
        when (item) {
            is FindroidMovie -> item.officialRating
            is FindroidShow -> item.officialRating
            is FindroidEpisode -> item.officialRating
            is FindroidBoxSet -> item.officialRating
            else -> null
        }?.takeIf { it.isNotBlank() }
    val communityRating =
        when (item) {
            is FindroidMovie -> item.communityRating
            is FindroidShow -> item.communityRating
            is FindroidEpisode -> item.communityRating
            is FindroidBoxSet -> item.communityRating
            else -> null
        }

    Column(
        modifier = modifier,
        horizontalAlignment = if (alignStart) Alignment.Start else Alignment.CenterHorizontally,
    ) {
        if (facts.isNotBlank()) {
            Text(
                text = facts,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                textAlign = textAlign,
            )
            Spacer(Modifier.height(MaterialTheme.spacings.small))
        }
        DetailBadgeRow(
            labels = (labelsOverride ?: genres).take(3),
            ageRating = ageRating ?: officialRating,
            rating = rating ?: communityRating,
        )
    }
}

/**
 * The one header content layout shared by the home hero and every detail page: title, facts and
 * badges, then the action row. Pages only supply their own callbacks and optional copy.
 */
@Composable
fun BoxScope.ItemHeaderContent(
    item: FindroidItem,
    paddingStart: Dp,
    paddingEnd: Dp,
    onPlayClick: (Boolean) -> Unit,
    onMarkAsPlayedClick: () -> Unit,
    onMarkAsFavoriteClick: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = item.name,
    logoUri: Uri? = item.images.logo,
    maxLines: Int = 2,
    titleCompact: Boolean = false,
    facts: String? = null,
    labels: List<String>? = null,
    ageRating: String? = null,
    rating: Float? = null,
    onShuffleClick: (() -> Unit)? = null,
    playLabel: String? = null,
    playIconRes: Int = CoreR.drawable.ic_play,
    canPlay: Boolean = true,
    downloadButton: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier.then(headerContentModifier(paddingStart, paddingEnd)),
        horizontalAlignment = headerHorizontalAlignment(),
    ) {
        ItemTitle(
            title = title,
            logoUri = logoUri,
            maxLines = maxLines,
            compact = titleCompact,
        )
        Spacer(Modifier.height(MaterialTheme.spacings.small))
        HeaderFacts(
            item = item,
            factsOverride = facts,
            labelsOverride = labels,
            ageRating = ageRating,
            rating = rating,
        )
        Spacer(Modifier.height(MaterialTheme.spacings.default))
        DetailActionBar(
            item = item,
            onPlayClick = onPlayClick,
            onMarkAsPlayedClick = onMarkAsPlayedClick,
            onMarkAsFavoriteClick = onMarkAsFavoriteClick,
            onShuffleClick = onShuffleClick,
            playLabel = playLabel,
            playIconRes = playIconRes,
            canPlay = canPlay,
            downloadButton = downloadButton,
        )
    }
}
