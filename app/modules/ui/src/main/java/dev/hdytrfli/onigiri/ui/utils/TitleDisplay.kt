package dev.hdytrfli.onigiri.ui.utils

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember

/** How the title sublabel under a header logo is chosen: none, original, localized or tagline. */
val LocalTitleSublabelMode = compositionLocalOf { "localized" }

/** The title text and logo actually shown by a header or title slot. */
@Immutable data class ResolvedTitle(val text: String, val logoUri: Uri?)

/**
 * Resolves the title slot: always keep the single title logo as-is. The title sublabel preference
 * only switches the secondary text below the logo in headers.
 */
@Composable
fun rememberResolvedTitle(name: String, logoUri: Uri?): ResolvedTitle {
    return remember(name, logoUri) { ResolvedTitle(text = name, logoUri = logoUri) }
}

/**
 * Resolves the header sublabel for the selected mode. Any missing non-none value falls back to the
 * original title (and finally to the localized title when no original title exists).
 */
@Composable
fun resolveTitleSublabel(
    localizedTitle: String?,
    originalTitle: String?,
    tagline: String?,
): String? {
    if (LocalTitleSublabelMode.current == "none") return null
    val localized = localizedTitle?.takeIf { it.isNotBlank() }
    val original = originalTitle?.takeIf { it.isNotBlank() }
    val taglines = tagline?.takeIf { it.isNotBlank() }
    return when (LocalTitleSublabelMode.current) {
        "original" -> original ?: localized
        "tagline" -> taglines ?: original ?: localized
        "localized" -> localized ?: original
        else -> localized ?: original
    }
}
