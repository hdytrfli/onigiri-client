package dev.hdytrfli.onigiri.ui.theme

import androidx.compose.ui.unit.dp

/** Repeated layout dimensions that have no Material role. */
object Dimens {
    /** Max width of the wide, centred content columns (settings, identify, subtitles). */
    val contentMaxWidth = 640.dp

    /**
     * Width of a page content column itself, with the page gutter taken out: what a page's cards
     * actually span, so dialogs and full-screen flows can line up with them.
     */
    val contentColumnMaxWidth = contentMaxWidth - Spacings.gutter * 2

    /** Max width of the music player artwork itself, independent of the swipe viewport. */
    val playerArtworkMaxWidth = 480.dp

    /** Max width of the setup/login forms and narrow dialogs. */
    val formMaxWidth = 480.dp

    /** Width of the app banner/logo. */
    val logoWidth = 250.dp

    /** Max height of a full-width dialog card. */
    val dialogMaxHeight = 540.dp
}
