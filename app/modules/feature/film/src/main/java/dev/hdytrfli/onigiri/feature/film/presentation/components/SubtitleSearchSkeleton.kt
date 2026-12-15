package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.ui.components.SkeletonBox
import dev.hdytrfli.onigiri.ui.components.SkeletonStyle
import dev.hdytrfli.onigiri.ui.components.rememberSkeletonStyle
import dev.hdytrfli.onigiri.ui.theme.spacings

private val ChipShape = RoundedCornerShape(4.dp)

/**
 * Result rows for the "available subtitles" card while a search is running. Mirrors a
 * RemoteSubtitleRow: the leading language glyph, the title with its language/format chips and the
 * trailing info/download actions.
 */
@Composable
fun SubtitleSearchResultsSkeleton(modifier: Modifier = Modifier, rowCount: Int = 4) {
    val skeleton = rememberSkeletonStyle()
    Column(modifier = modifier.fillMaxWidth()) {
        repeat(rowCount) { index ->
            SubtitleRowSkeleton(trailingActions = 2, skeleton = skeleton)
            if (index < rowCount - 1) SubtitleDivider()
        }
    }
}

/**
 * Rows for the "existing subtitles" card while the item's media sources are being loaded. Mirrors
 * an ExistingSubtitleRow: the language glyph, the title and the single delete action.
 */
@Composable
fun ExistingSubtitlesSkeleton(modifier: Modifier = Modifier, rowCount: Int = 3) {
    val skeleton = rememberSkeletonStyle()
    Column(modifier = modifier.fillMaxWidth()) {
        repeat(rowCount) { index ->
            SubtitleRowSkeleton(trailingActions = 1, skeleton = skeleton)
            if (index < rowCount - 1) SubtitleDivider()
        }
    }
}

@Composable
private fun SubtitleRowSkeleton(trailingActions: Int, skeleton: SkeletonStyle) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .padding(
                    horizontal = MaterialTheme.spacings.medium,
                    vertical = MaterialTheme.spacings.small,
                ),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) {
            SkeletonBox(modifier = Modifier.size(20.dp), style = skeleton)
        }
        Column(modifier = Modifier.weight(1f)) {
            SkeletonBox(
                modifier = Modifier.fillMaxWidth(0.72f).height(16.dp),
                style = skeleton,
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SkeletonBox(
                    modifier = Modifier.width(36.dp).height(10.dp),
                    style = skeleton,
                    shape = ChipShape,
                )
                SkeletonBox(
                    modifier = Modifier.width(26.dp).height(10.dp),
                    style = skeleton,
                    shape = ChipShape,
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(trailingActions) {
                SkeletonBox(
                    modifier = Modifier.size(48.dp),
                    style = skeleton,
                    shape = CircleShape,
                )
            }
        }
    }
}

@Composable
private fun SubtitleDivider() {
    HorizontalDivider(color = DividerDefaults.color.copy(alpha = 0.2f))
}
