package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.models.FindroidItemPerson
import dev.hdytrfli.onigiri.models.FindroidMediaStream
import dev.hdytrfli.onigiri.ui.components.AppIconSize
import dev.hdytrfli.onigiri.ui.components.OptionRowDefaults
import dev.hdytrfli.onigiri.ui.theme.Yellow
import dev.hdytrfli.onigiri.ui.theme.spacings
import java.util.Locale
import org.jellyfin.sdk.model.api.MediaStreamType

private val InfoRowsResizeSpec =
    spring<IntSize>(
        dampingRatio = 0.8f,
        stiffness = 380f,
        visibilityThreshold = IntSize.VisibilityThreshold,
    )

/** One row for detail info cards: muted label and one or more right-aligned values. */
data class InfoListRow(
    val label: String,
    val value: String,
    val values: List<String> = emptyList(),
    /** Overrides the collapsed "and N more" count when values don't map 1:1 to tracks. */
    val overflowCount: Int? = null,
)

private data class InfoListEntry(
    val label: String,
    val value: String,
    val muted: Boolean = false,
)

private data class InfoListAction(
    val label: String,
    @DrawableRes val icon: Int,
    val onClick: () -> Unit,
)

/**
 * The shared detail-page info card under Overview: no leading icons, stacked right-aligned
 * multi-values, no divider between metadata rows, and the "View media details" footer attached
 * below a single divider. Every detail page uses this component so the card stays consistent.
 */
@Composable
fun DetailInfoCard(
    rows: List<InfoListRow>,
    onViewMediaDetails: () -> Unit,
    modifier: Modifier = Modifier,
) {
    InfoListCard(
        rows = rows,
        modifier = modifier,
        action =
            InfoListAction(
                label = stringResource(CoreR.string.view_media_details),
                icon = CoreR.drawable.ic_notification_box,
                onClick = onViewMediaDetails,
            ),
    )
}

@Composable
fun MediaOverviewSection(
    rows: List<InfoListRow>,
    onViewMediaDetails: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(CoreR.string.media_overview),
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.height(MaterialTheme.spacings.small))
        DetailInfoCard(rows = rows, onViewMediaDetails = onViewMediaDetails)
    }
}

@Composable
private fun InfoListCard(
    rows: List<InfoListRow>,
    modifier: Modifier = Modifier,
    action: InfoListAction? = null,
) {
    val visible = rows.filter { it.value.isNotBlank() }
    if (visible.isEmpty() && action == null) return
    Card(
        modifier = modifier.fillMaxWidth().animateContentSize(InfoRowsResizeSpec),
        shape = MaterialTheme.shapes.medium,
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (visible.isNotEmpty()) {
                // Match the media detail sheet's info card exactly: InfoRows with the same 16dp
                // horizontal / 12dp vertical padding, and extra values become their own trailing
                // rows with an empty label instead of stacked values or +N badges.
                val entries =
                    buildList {
                        visible.forEach { row ->
                            val rowValues = listOf(row.value) + row.values
                            val shownValues = rowValues.take(MaxVisibleInfoValues)
                            shownValues.forEachIndexed { index, value ->
                                add(
                                    InfoListEntry(
                                        label = if (index == 0) row.label else "",
                                        value = value,
                                    )
                                )
                            }
                            val hiddenCount =
                                row.overflowCount
                                    ?: (rowValues.size - shownValues.size).coerceAtLeast(0)
                            if (hiddenCount > 0) {
                                add(
                                    InfoListEntry(
                                        label = "",
                                        value =
                                            stringResource(
                                                CoreR.string.and_more,
                                                hiddenCount,
                                                streamMoreNoun(row.label, hiddenCount),
                                            ),
                                        muted = true,
                                    )
                                )
                            }
                        }
                    }
                InfoListEntries(
                    entries = entries,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
            if (action != null) {
                if (visible.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.background)
                }
                InfoListActionRow(action)
            }
        }
    }
}

@Composable
private fun InfoListActionRow(action: InfoListAction) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .heightIn(min = OptionRowDefaults.MinHeight)
                .clickable(onClick = action.onClick)
                .padding(
                    horizontal = OptionRowDefaults.SheetHorizontalPadding,
                    vertical = OptionRowDefaults.VerticalPadding,
                ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(action.icon),
            contentDescription = null,
            modifier = Modifier.size(AppIconSize),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(OptionRowDefaults.IconSpacing))
        Text(
            text = action.label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            painter = painterResource(CoreR.drawable.ic_lucide_chevron_right),
            contentDescription = null,
            modifier = Modifier.size(AppIconSize),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun mediaInfoRows(
    directors: List<FindroidItemPerson>,
    writers: List<FindroidItemPerson>,
    studios: List<String>,
    originalLanguage: String?,
    mediaStreams: List<FindroidMediaStream>? = null,
): List<InfoListRow> {
    val directorNames = directors.map { it.name.trim() }.filter { it.isNotEmpty() }.distinct()
    val writerNames = writers.map { it.name.trim() }.filter { it.isNotEmpty() }.distinct()
    val studioNames = studios.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    return buildList {
        if (mediaStreams != null) {
            addAll(mediaStreamSummaryRows(mediaStreams))
        }
        if (directorNames.isNotEmpty()) {
            add(
                InfoListRow(
                    label = stringResource(CoreR.string.director),
                    value = directorNames.first(),
                    values = directorNames.drop(1),
                )
            )
        }
        if (writerNames.isNotEmpty()) {
            add(
                InfoListRow(
                    label = stringResource(CoreR.string.writers),
                    value = writerNames.first(),
                    values = writerNames.drop(1),
                )
            )
        }
        if (studioNames.isNotEmpty()) {
            add(
                InfoListRow(
                    label = stringResource(CoreR.string.media_info_studio),
                    value = studioNames.first(),
                    values = studioNames.drop(1),
                )
            )
        }
        languageDisplayName(originalLanguage)?.let {
            add(
                InfoListRow(
                    label = stringResource(CoreR.string.media_info_original_language),
                    value = it,
                )
            )
        }
    }
}

/** Shared info card rows for the player's read-only media detail header. */
@Composable
fun InfoText(
    directors: List<FindroidItemPerson>,
    writers: List<FindroidItemPerson>,
    studios: List<String>,
    originalLanguage: String?,
    modifier: Modifier = Modifier,
    mediaStreams: List<FindroidMediaStream>? = null,
) {
    // Rows can stream in after the main item (director/writers); the card animates its size so
    // the sections below settle instead of snapping to their new position.
    InfoListCard(
        rows =
            mediaInfoRows(
                directors = directors,
                writers = writers,
                studios = studios,
                originalLanguage = originalLanguage,
                mediaStreams = mediaStreams,
            ),
        modifier = modifier,
    )
}

@Composable
private fun mediaStreamSummaryRows(streams: List<FindroidMediaStream>): List<InfoListRow> =
    buildList {
        streamSummaryRow(
                labelRes = CoreR.string.subtitle,
                streams = streams.filter { it.type == MediaStreamType.SUBTITLE },
                preferTrackTitle = true,
            )
            ?.let(::add)
        streamSummaryRow(
                labelRes = CoreR.string.audio,
                streams = streams.filter { it.type == MediaStreamType.AUDIO },
                preferTrackTitle = false,
            )
            ?.let(::add)
    }

@Composable
private fun streamSummaryRow(
    @StringRes labelRes: Int,
    streams: List<FindroidMediaStream>,
    preferTrackTitle: Boolean,
): InfoListRow? {
    val orderedStreams = streams.sortedByDescending { it.isDefault }
    val trackLabels = orderedStreams.mapNotNull { it.streamLanguageLabel(preferTrackTitle) }
    val distinctLabels = trackLabels.distinct()
    if (distinctLabels.isEmpty()) return null
    val visibleCount = minOf(distinctLabels.size, MaxVisibleInfoValues)
    val hiddenTracks = (trackLabels.size - visibleCount).coerceAtLeast(0)
    return InfoListRow(
        label = stringResource(labelRes),
        value = distinctLabels.first(),
        values = distinctLabels.drop(1),
        overflowCount = hiddenTracks,
    )
}

private const val MaxVisibleInfoValues = 3

/** Pluralized noun for the collapsed "and N more ..." row, derived from the row's label key. */
private fun streamMoreNoun(label: String, count: Int): String {
    val lower = label.trim().lowercase(Locale.getDefault())
    val base = if (lower == "audio") "audio track" else lower
    val plural = base.endsWith("s")
    val singular = if (plural) base.dropLast(1) else base
    return when {
        count == 1 -> singular
        plural -> base
        else -> "${base}s"
    }
}

private val StreamCodecTokens =
    listOf(
        "AAC",
        "AC3",
        "EAC3",
        "DTS",
        "FLAC",
        "MP3",
        "OPUS",
        "VORBIS",
        "TRUEHD",
        "H.264",
        "HEVC",
        "AV1",
        "VVC",
        "DEFAULT",
        "5.1",
        "7.1",
        "2.0",
    )

/**
 * Resolves the track's language name. Some servers leave `language` unset and only fill
 * `displayTitle` with codec details such as "AAC - 5.1 - Default"; those must not replace the
 * language, so codec-looking fallbacks are ignored.
 */
private fun FindroidMediaStream.streamLanguageLabel(preferTrackTitle: Boolean = false): String? {
    if (preferTrackTitle) {
        val trackTitle = title.trim()
        if (
            trackTitle.isNotEmpty() &&
                StreamCodecTokens.none { token -> trackTitle.contains(token, ignoreCase = true) }
        ) {
            return trackTitle
        }
    }
    languageDisplayName(language)?.takeIf { it.isNotBlank() }?.let { return it }
    val trackTitle = title.trim()
    if (
        trackTitle.isNotEmpty() &&
            StreamCodecTokens.none { token -> trackTitle.contains(token, ignoreCase = true) }
    ) {
        return trackTitle
    }
    return null
}

internal fun languageDisplayName(code: String?): String? {
    if (code.isNullOrBlank() || code.equals("und", ignoreCase = true)) return null
    val name = Locale.forLanguageTag(code).displayLanguage
    return if (name.isBlank() || name.equals(code, ignoreCase = true)) code else name
}

/** Label/value rows with the exact same spacing as the media detail sheet's info card. */
@Composable
private fun InfoListEntries(entries: List<InfoListEntry>, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.animateContentSize(animationSpec = InfoRowsResizeSpec),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium),
    ) {
        entries.forEach { entry ->
            if (entry.value.isNotBlank()) {
                InfoRow(label = entry.label, value = entry.value, muted = entry.muted)
            }
        }
    }
}

/** Generic label/value metadata rows, shared by every detail page. */
@Composable
fun InfoRows(rows: List<Pair<String, String>>, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.animateContentSize(animationSpec = InfoRowsResizeSpec),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium),
    ) {
        rows.forEach { (label, value) ->
            if (value.isNotBlank()) {
                InfoRow(label = label, value = value)
            }
        }
    }
}

/** Rating row using the same star + value treatment as the detail header badges. */
@Composable
fun InfoRatingRow(
    label: String,
    rating: Float,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.width(MaterialTheme.spacings.medium))
        Row(
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(CoreR.drawable.ic_star),
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = Yellow,
            )
            Text(
                text = "%.1f".format(Locale.getDefault(), rating),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String, muted: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.width(MaterialTheme.spacings.medium))
        Text(
            text = value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color =
                if (muted) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
