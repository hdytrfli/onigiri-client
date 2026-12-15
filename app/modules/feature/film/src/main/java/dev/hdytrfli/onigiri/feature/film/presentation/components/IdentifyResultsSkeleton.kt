package dev.hdytrfli.onigiri.feature.film.presentation.components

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.ui.components.LocalRootPageContentInset
import dev.hdytrfli.onigiri.ui.components.SkeletonBox
import dev.hdytrfli.onigiri.ui.components.SkeletonCardShape
import dev.hdytrfli.onigiri.ui.components.SkeletonLineShape
import dev.hdytrfli.onigiri.ui.components.SkeletonStyle
import dev.hdytrfli.onigiri.ui.components.rememberSkeletonStyle
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.GridSize
import dev.hdytrfli.onigiri.ui.utils.LocalGridGap
import dev.hdytrfli.onigiri.ui.utils.gridColumns

/**
 * Loading placeholder for the Identify results: poster-grid cards with a title, year and info
 * action slot, matching the loaded grid's columns, padding and spacing.
 */
@Composable
fun IdentifyResultsSkeleton(modifier: Modifier = Modifier) {
    val skeleton = rememberSkeletonStyle()
    val columns = gridColumns(GridSize.POSTER)
    val itemCount = (columns * 3).coerceAtLeast(6)
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = modifier.fillMaxSize(),
        contentPadding =
            PaddingValues(
                start = MaterialTheme.spacings.gutter,
                top = LocalRootPageContentInset.current + MaterialTheme.spacings.gutter,
                end = MaterialTheme.spacings.gutter,
                bottom = MaterialTheme.spacings.gutter,
            ),
        horizontalArrangement = Arrangement.spacedBy(LocalGridGap.current),
        verticalArrangement = Arrangement.spacedBy(LocalGridGap.current),
    ) {
        items(items = List(itemCount) { it }) { IdentifyResultCardSkeleton(skeleton = skeleton) }
    }
}

/** One candidate placeholder: poster, title and year lines, and the info icon slot. */
@Composable
private fun IdentifyResultCardSkeleton(skeleton: SkeletonStyle) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SkeletonBox(
            modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f),
            style = skeleton,
            shape = SkeletonCardShape,
        )
        Spacer(Modifier.height(MaterialTheme.spacings.small))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                SkeletonBox(
                    modifier = Modifier.fillMaxWidth(0.8f).height(14.dp),
                    style = skeleton,
                    shape = SkeletonLineShape,
                )
                Spacer(Modifier.height(MaterialTheme.spacings.extraSmall))
                SkeletonBox(
                    modifier = Modifier.width(32.dp).height(12.dp),
                    style = skeleton,
                    shape = SkeletonLineShape,
                )
            }
            Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                SkeletonBox(
                    modifier = Modifier.size(24.dp),
                    style = skeleton,
                    shape = CircleShape,
                )
            }
        }
    }
}
