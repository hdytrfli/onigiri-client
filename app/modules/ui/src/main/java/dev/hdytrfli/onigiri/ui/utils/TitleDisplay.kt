package dev.hdytrfli.onigiri.ui.utils

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember

/** Whether headers prefer the original title text over the localized title text. */
val LocalUseOriginalTitles = compositionLocalOf { false }

/** Whether headers show the secondary title text below the logo at all. */
val LocalShowTitleText = compositionLocalOf { true }

/** The title text and logo actually shown by a header or title slot. */
@Immutable data class ResolvedTitle(val text: String, val logoUri: Uri?)

/**
 * Resolves the title slot: always keep the single title logo as-is. The localized/original
 * preference only switches the secondary title text below the logo in detail headers.
 */
@Composable
fun rememberResolvedTitle(name: String, logoUri: Uri?): ResolvedTitle {
    return remember(name, logoUri) { ResolvedTitle(text = name, logoUri = logoUri) }
}
