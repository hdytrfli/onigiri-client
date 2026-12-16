package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.feature.film.presentation.editimages.imageTypeAspectRatio
import dev.hdytrfli.onigiri.ui.components.LocalRootPageContentInset
import dev.hdytrfli.onigiri.ui.components.SkeletonBox
import dev.hdytrfli.onigiri.ui.components.SkeletonCardShape
import dev.hdytrfli.onigiri.ui.components.SkeletonLineShape
import dev.hdytrfli.onigiri.ui.components.SkeletonStyle
import dev.hdytrfli.onigiri.ui.components.rememberSkeletonStyle
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.GridSize
import dev.hdytrfli.onigiri.ui.utils.gridColumns
import org.jellyfin.sdk.model.api.ImageType

/**
 * Loading placeholder for the image editor: the same padded column, section order and grid column
 * counts as the loaded page, with shimmering tiles standing in for each image slot.
 */
@Composable
fun EditImagesSkeleton(
    modifier: Modifier = Modifier,
    isEpisode: Boolean = false,
    music: Boolean = false,
) {
    val skeleton = rememberSkeletonStyle()
    val thumbnailColumns = gridColumns(GridSize.THUMBNAIL)
    val primaryColumns = gridColumns(if (isEpisode) GridSize.THUMBNAIL else GridSize.POSTER)
    val primaryRatio =
        imageTypeAspectRatio(ImageType.PRIMARY, isEpisode = isEpisode, isMusic = music)
    val backdropRatio = imageTypeAspectRatio(ImageType.BACKDROP)
    val miscTypes =
        if (music) listOf(ImageType.LOGO)
        else listOf(ImageType.THUMB, ImageType.LOGO, ImageType.ART)

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .padding(horizontal = MaterialTheme.spacings.gutter)
                .verticalScroll(rememberScrollState())
                .padding(
                    top = LocalRootPageContentInset.current + MaterialTheme.spacings.gutter,
                    bottom = MaterialTheme.spacings.gutter,
                ),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.large),
    ) {
        // Primary is a single poster/frame tile on the same grid as the loaded page - never a
        // page-wide block.
        GridRows(
            items = listOf(0),
            columns = primaryColumns,
        ) {
            ImageSlotSkeleton(
                ratio = primaryRatio,
                skeleton = skeleton,
                showLabel = true,
            )
        }

        // Backdrop is a multi-image type laid out on the thumbnail grid.
        GridRows(
            items = List(thumbnailColumns) { it },
            columns = thumbnailColumns,
        ) { index ->
            ImageSlotSkeleton(
                ratio = backdropRatio,
                skeleton = skeleton,
                showLabel = index == 0,
            )
        }

        // The Thumb/Logo/Art section (only Logo for music items), each with its real ratio.
        GridRows(
            items = miscTypes,
            columns = thumbnailColumns,
        ) { type ->
            ImageSlotSkeleton(
                ratio = imageTypeAspectRatio(type),
                skeleton = skeleton,
                showLabel = true,
            )
        }
    }
}

/** One tile placeholder: a type label line, the image preview, and the resolution/size rows. */
@Composable
private fun ImageSlotSkeleton(
    ratio: Float,
    skeleton: SkeletonStyle,
    showLabel: Boolean,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.extraSmall),
    ) {
        // The label row is always present so that tiles with a hidden label stay aligned.
        if (showLabel) {
            SkeletonBox(
                modifier = Modifier.width(64.dp).height(20.dp),
                style = skeleton,
                shape = SkeletonLineShape,
            )
        } else {
            Spacer(Modifier.height(20.dp))
        }
        SkeletonBox(
            modifier = Modifier.fillMaxWidth().aspectRatio(ratio),
            style = skeleton,
            shape = SkeletonCardShape,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                SkeletonBox(
                    modifier = Modifier.width(64.dp).height(14.dp),
                    style = skeleton,
                    shape = SkeletonLineShape,
                )
                Spacer(Modifier.height(MaterialTheme.spacings.extraSmall))
                SkeletonBox(
                    modifier = Modifier.width(44.dp).height(12.dp),
                    style = skeleton,
                    shape = SkeletonLineShape,
                )
            }
            // The overflow actions button beside the image details.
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
