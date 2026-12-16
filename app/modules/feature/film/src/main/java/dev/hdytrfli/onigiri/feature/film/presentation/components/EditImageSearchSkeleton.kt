package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.ui.components.LocalRootPageContentInset
import dev.hdytrfli.onigiri.ui.components.SkeletonBox
import dev.hdytrfli.onigiri.ui.components.SkeletonCardShape
import dev.hdytrfli.onigiri.ui.components.SkeletonLineShape
import dev.hdytrfli.onigiri.ui.components.SkeletonStyle
import dev.hdytrfli.onigiri.ui.components.rememberSkeletonStyle
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.LocalGridGap

/**
 * Loading placeholder for the remote-image search results: a grid with the same columns, tile
 * ratio, content padding and card text slots as the loaded results.
 */
@Composable
fun EditImageSearchSkeleton(
    columns: Int,
    tileAspectRatio: Float,
    modifier: Modifier = Modifier,
    bannerLandscape: Boolean = false,
) {
    val skeleton = rememberSkeletonStyle()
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
        items(
            items = List(itemCount) { it },
            // A banner spans two columns in landscape, matching the loaded grid.
            span = { GridItemSpan(if (bannerLandscape) 2 else 1) },
        ) {
            RemoteImageTileSkeleton(aspectRatio = tileAspectRatio, skeleton = skeleton)
        }
    }
}

/** One result placeholder: the image preview, then provider and resolution lines. */
@Composable
private fun RemoteImageTileSkeleton(
    aspectRatio: Float,
    skeleton: SkeletonStyle,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SkeletonBox(
            modifier = Modifier.fillMaxWidth().aspectRatio(aspectRatio),
            style = skeleton,
            shape = SkeletonCardShape,
        )
        Spacer(Modifier.height(MaterialTheme.spacings.small))
        SkeletonBox(
            modifier = Modifier.fillMaxWidth(0.7f).height(14.dp),
            style = skeleton,
            shape = SkeletonLineShape,
        )
        Spacer(Modifier.height(MaterialTheme.spacings.extraSmall))
        SkeletonBox(
            modifier = Modifier.width(40.dp).height(12.dp),
            style = skeleton,
            shape = SkeletonLineShape,
        )
    }
}
