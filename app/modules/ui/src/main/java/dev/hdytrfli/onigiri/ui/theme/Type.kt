package dev.hdytrfli.onigiri.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import dev.hdytrfli.onigiri.ui.R

/**
 * Geist static weights so every device resolves the same weight instead of a variable font
 * fallback.
 */
val GeistFontFamily: FontFamily =
    FontFamily(
        Font(R.font.geist_regular, FontWeight.Normal),
        Font(R.font.geist_medium, FontWeight.Medium),
        Font(R.font.geist_semibold, FontWeight.SemiBold),
        Font(R.font.geist_bold, FontWeight.Bold),
    )

private val BaseTypography = Typography()

private fun Typography.medium(fontWeight: FontWeight = FontWeight.Medium): Typography =
    Typography(
        displayLarge = displayLarge.copy(fontFamily = GeistFontFamily, fontWeight = fontWeight),
        displayMedium = displayMedium.copy(fontFamily = GeistFontFamily, fontWeight = fontWeight),
        displaySmall = displaySmall.copy(fontFamily = GeistFontFamily, fontWeight = fontWeight),
        headlineLarge = headlineLarge.copy(fontFamily = GeistFontFamily, fontWeight = fontWeight),
        headlineMedium = headlineMedium.copy(fontFamily = GeistFontFamily, fontWeight = fontWeight),
        headlineSmall = headlineSmall.copy(fontFamily = GeistFontFamily, fontWeight = fontWeight),
        titleLarge = titleLarge.copy(fontFamily = GeistFontFamily, fontWeight = fontWeight),
        titleMedium = titleMedium.copy(fontFamily = GeistFontFamily, fontWeight = fontWeight),
        titleSmall = titleSmall.copy(fontFamily = GeistFontFamily, fontWeight = fontWeight),
        bodyLarge = bodyLarge.copy(fontFamily = GeistFontFamily),
        bodyMedium = bodyMedium.copy(fontFamily = GeistFontFamily),
        bodySmall = bodySmall.copy(fontFamily = GeistFontFamily),
        labelLarge = labelLarge.copy(fontFamily = GeistFontFamily, fontWeight = FontWeight.Medium),
        labelMedium =
            labelMedium.copy(fontFamily = GeistFontFamily, fontWeight = FontWeight.Medium),
        labelSmall = labelSmall.copy(fontFamily = GeistFontFamily, fontWeight = FontWeight.Medium),
    )

val GeistTypography: Typography = BaseTypography.medium()

/** Shared 14sp medium action text used by buttons, pills, settings labels and option rows. */
val Typography.actionLabel: TextStyle
    get() = labelLarge.copy(fontWeight = FontWeight.Medium)
