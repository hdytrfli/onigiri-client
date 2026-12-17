package dev.hdytrfli.onigiri.feature.film.presentation.music

import android.net.Uri
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.presentation.components.LocalMusicActionsRequest
import dev.hdytrfli.onigiri.feature.film.presentation.components.MusicActionTarget
import dev.hdytrfli.onigiri.ui.components.LabelSublabelDefaults
import dev.hdytrfli.onigiri.ui.components.asLabelStyle
import dev.hdytrfli.onigiri.ui.components.asSublabelStyle
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.pressScale
import java.util.UUID

@Composable
fun MusicCard(
    title: String,
    subtitle: String?,
    image: Uri?,
    circular: Boolean,
    modifier: Modifier = Modifier,
    placeholderIcon: Int = CoreR.drawable.ic_music,
    itemId: UUID? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val shape = if (circular) CircleShape else MaterialTheme.shapes.small
    val interactionSource = remember { MutableInteractionSource() }
    val requestMusicActions = LocalMusicActionsRequest.current
    val resolvedOnLongClick: (() -> Unit)? =
        onLongClick
            ?: itemId?.let { id ->
                {
                    requestMusicActions(
                        if (circular) MusicActionTarget.Artist(id) else MusicActionTarget.Album(id)
                    )
                }
            }
    val pressable = onClick != null || resolvedOnLongClick != null

    Column(
        modifier =
            modifier
                .pressScale(
                    interactionSource,
                    enabled = pressable,
                    pressedScale = 0.97f,
                )
                .fillMaxWidth()
                .then(
                    if (pressable) {
                        Modifier.combinedClickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { onClick?.invoke() },
                            onLongClick = resolvedOnLongClick,
                        )
                    } else {
                        Modifier
                    }
                ),
        horizontalAlignment = if (circular) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(shape),
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            if (image != null) {
                AsyncImage(
                    model = image,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(placeholderIcon),
                        contentDescription = null,
                        modifier = Modifier.size(28.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.asLabelStyle(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (circular) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.spacings.small),
        )
        subtitle
            ?.takeIf { it.isNotBlank() }
            ?.let {
                Spacer(LabelSublabelDefaults.Gap)
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall.asSublabelStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = if (circular) TextAlign.Center else TextAlign.Start,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
    }
}
