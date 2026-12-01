package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.util.UUID

/**
 * Long-pressing a poster opens the refresh-metadata dialog, the way a right-click does in Jellyfin
 * web. Screens don't wire anything: the host sits once at the navigation root and every card reads
 * this local.
 */
val LocalRefreshMetadataRequest = compositionLocalOf<(UUID) -> Unit> { {} }

@Composable
fun RefreshMetadataHost(content: @Composable () -> Unit) {
    var targetId by remember { mutableStateOf<UUID?>(null) }

    androidx.compose.runtime.CompositionLocalProvider(
        LocalRefreshMetadataRequest provides { itemId -> targetId = itemId }
    ) {
        content()
        targetId?.let { itemId ->
            RefreshMetadataDialog(itemId = itemId, onDismiss = { targetId = null })
        }
    }
}
