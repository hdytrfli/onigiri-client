package dev.hdytrfli.onigiri.ui.utils

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember

/** Whether headers prefer the original title/logo over the localized title text. */
val LocalUseOriginalTitles = compositionLocalOf { false }

/** The title text and logo actually shown by a header or title slot. */
@Immutable data class ResolvedTitle(val text: String, val logoUri: Uri?)

/**
 * Resolves a title using the current preference:
 * - Localized (default): if the server provided a different original title, show the localized name
 *   as readable text and suppress the title logo (whose language cannot be detected); titles
 *   without a differing original keep their logo.
 * - Original: show the original title or keep the title logo.
 */
@Composable
fun rememberResolvedTitle(
    name: String,
    originalTitle: String?,
    logoUri: Uri?,
): ResolvedTitle {
    val useOriginal = LocalUseOriginalTitles.current
    return remember(name, originalTitle, logoUri, useOriginal) {
        val original = originalTitle?.trim()?.takeIf { it.isNotEmpty() }
        val localizedDiffers = original != null && original != name
        when {
            useOriginal -> ResolvedTitle(text = original ?: name, logoUri = logoUri)
            localizedDiffers -> ResolvedTitle(text = name, logoUri = null)
            else -> ResolvedTitle(text = name, logoUri = logoUri)
        }
    }
}
