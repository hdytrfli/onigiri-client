package dev.hdytrfli.onigiri.feature.film.presentation.components

import android.net.Uri
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.models.FindroidBook
import dev.hdytrfli.onigiri.models.FindroidBoxSet
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.models.FindroidMovie
import dev.hdytrfli.onigiri.models.FindroidShow
import dev.hdytrfli.onigiri.ui.components.SkeletonBox
import dev.hdytrfli.onigiri.ui.components.rememberSkeletonStyle
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.AppMotion
import dev.hdytrfli.onigiri.ui.utils.LocalHeaderWide
import dev.hdytrfli.onigiri.ui.utils.LocalShowTitleText
import dev.hdytrfli.onigiri.ui.utils.LocalUseOriginalTitles
import dev.hdytrfli.onigiri.ui.utils.rememberResolvedTitle
import kotlinx.coroutines.delay

/** Header content sits bottom-left in landscape and bottom-centre otherwise. */
@Composable
fun BoxScope.headerContentModifier(paddingStart: Dp, paddingEnd: Dp): Modifier =
    Modifier.align(if (LocalHeaderWide.current) Alignment.BottomStart else Alignment.BottomCenter)
        .padding(start = paddingStart, end = paddingEnd)

/** Matching horizontal alignment for the header's content column. */
@Composable
fun headerHorizontalAlignment(): Alignment.Horizontal =
    if (LocalHeaderWide.current) Alignment.Start else Alignment.CenterHorizontally

private val HeaderRevealLift = 8.dp

private data class HeaderBadgeState(
    val labels: List<String>,
    val ageRating: String?,
    val rating: Float?,
)

/**
 * Staggers the title, facts/badges and action row into place on first load. The motion runs in the
 * graphics layer only, so the header geometry stays fixed, and is keyed on the item id so
 * optimistic state updates (favourite/played/download) never replay it.
 */
@Composable
private fun Modifier.headerReveal(key: Any, index: Int, enabled: Boolean): Modifier {
    if (!enabled) return this
    val progress = remember(key) { Animatable(0f) }
    LaunchedEffect(key) {
        val steps = index.coerceIn(0, 4)
        if (steps > 0) delay(steps * 45L)
        progress.animateTo(1f, animationSpec = AppMotion.defaultSpatial())
    }
    return graphicsLayer {
        alpha = progress.value.coerceIn(0f, 1f)
        translationY = (1f - progress.value) * HeaderRevealLift.toPx()
    }
}

/**
 * The facts line and the badge row, with the same content and spacing on every header. Every item
 * type gets badges - including episodes and seasons - so no header ends up with an empty row. When
 * [animateChanges] is set, facts and badges crossfade when their values change (for example the
 * collection item count after a refresh, or a rating updated by a metadata refresh).
 */
@Composable
fun HeaderFacts(
    item: FindroidItem,
    modifier: Modifier = Modifier,
    title: String = item.name,
    factsOverride: String? = null,
    labelsOverride: List<String>? = null,
    ageRating: String? = null,
    rating: Float? = null,
    animateChanges: Boolean = false,
    badgesLoading: Boolean = false,
    factsLoading: Boolean = false,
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
    val showTitleText = LocalShowTitleText.current
    val localizedTitle = title.takeIf { it.isNotBlank() } ?: item.name.takeIf { it.isNotBlank() }
    val originalTitle = item.originalTitle?.takeIf { it.isNotBlank() }
    val selectedTitle =
        if (LocalUseOriginalTitles.current) {
            originalTitle ?: localizedTitle
        } else {
            localizedTitle ?: originalTitle
        }
    val titleLine = if (showTitleText) selectedTitle else null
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
                else -> listOfNotNull(secondaryFact, year?.toString()).joinToString(" • ")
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

    val badgeLabels = (labelsOverride ?: genres).take(3)
    val resolvedAgeRating = ageRating ?: officialRating
    val resolvedRating = rating ?: communityRating
    val badgeState = HeaderBadgeState(badgeLabels, resolvedAgeRating, resolvedRating)

    Column(
        modifier = modifier,
        horizontalAlignment = if (alignStart) Alignment.Start else Alignment.CenterHorizontally,
    ) {
        if (!titleLine.isNullOrBlank()) {
            if (animateChanges) {
                Crossfade(
                    targetState = titleLine,
                    animationSpec = AppMotion.fadeIn,
                    label = "headerTitleLine",
                ) { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                        textAlign = textAlign,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Text(
                    text = titleLine,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                    textAlign = textAlign,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(MaterialTheme.spacings.extraSmall))
        }
        if (factsLoading) {
            val skeleton = rememberSkeletonStyle()
            SkeletonBox(
                modifier = Modifier.width(176.dp).height(14.dp),
                style = skeleton,
                shape = MaterialTheme.shapes.small,
            )
            Spacer(Modifier.height(MaterialTheme.spacings.small))
        } else if (facts.isNotBlank()) {
            if (animateChanges) {
                Crossfade(
                    targetState = facts,
                    animationSpec = AppMotion.fadeIn,
                    label = "headerFacts",
                ) { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                        textAlign = textAlign,
                    )
                }
            } else {
                Text(
                    text = facts,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                    textAlign = textAlign,
                )
            }
            Spacer(Modifier.height(MaterialTheme.spacings.small))
        }
        if (badgesLoading) {
            val skeleton = rememberSkeletonStyle()
            val badgeShape = RoundedCornerShape(percent = 50)
            Row(
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(64.dp, 52.dp, 58.dp, 42.dp).forEach { width ->
                    SkeletonBox(
                        modifier = Modifier.width(width).height(24.dp),
                        style = skeleton,
                        shape = badgeShape,
                    )
                }
            }
        } else if (animateChanges) {
            Crossfade(
                targetState = badgeState,
                animationSpec = AppMotion.fadeIn,
                label = "headerBadges",
            ) { badges ->
                DetailBadgeRow(
                    labels = badges.labels,
                    ageRating = badges.ageRating,
                    rating = badges.rating,
                )
            }
        } else {
            DetailBadgeRow(
                labels = badgeLabels,
                ageRating = resolvedAgeRating,
                rating = resolvedRating,
            )
        }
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
    animateEntrance: Boolean = false,
    badgesLoading: Boolean = false,
    factsLoading: Boolean = false,
) {
    val resolvedTitle = rememberResolvedTitle(title, logoUri)
    Column(
        modifier = modifier.then(headerContentModifier(paddingStart, paddingEnd)),
        horizontalAlignment = headerHorizontalAlignment(),
    ) {
        ItemTitle(
            title = resolvedTitle.text,
            logoUri = resolvedTitle.logoUri,
            maxLines = maxLines,
            compact = titleCompact,
            modifier = Modifier.headerReveal(item.id, 0, animateEntrance),
        )
        Spacer(Modifier.height(MaterialTheme.spacings.small))
        HeaderFacts(
            item = item,
            modifier = Modifier.headerReveal(item.id, 1, animateEntrance),
            title = title,
            factsOverride = facts,
            labelsOverride = labels,
            ageRating = ageRating,
            rating = rating,
            animateChanges = animateEntrance,
            badgesLoading = badgesLoading,
            factsLoading = factsLoading,
        )
        Spacer(Modifier.height(MaterialTheme.spacings.default))
        DetailActionBar(
            item = item,
            modifier = Modifier.headerReveal(item.id, 2, animateEntrance),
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
