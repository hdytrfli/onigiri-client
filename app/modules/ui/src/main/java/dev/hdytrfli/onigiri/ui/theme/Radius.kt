package dev.hdytrfli.onigiri.ui.theme

import androidx.compose.ui.unit.dp

/**
 * The app's rounded-rectangle radii: [rounded] is used by cards, tiles, badges and the thumbnail
 * background; [sheet] is the large radius shared by dialogs, bottom sheets, the player sheets and
 * the player stats panel. Buttons are pills and do not read either.
 *
 * The matching XML values are `@dimen/radius_rounded` and `@dimen/radius_sheet`; change them
 * together.
 */
object Radius {
    val rounded = 12.dp
    val sheet = 28.dp
}
