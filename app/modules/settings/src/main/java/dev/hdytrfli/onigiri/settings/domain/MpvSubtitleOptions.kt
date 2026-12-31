package dev.hdytrfli.onigiri.settings.domain

/**
 * Builds mpv `sub-*` options from [AppPreferences].
 *
 * Applied at playback start in `MPVPlayer` (like `hwdec`/`vo`/`ao`). Manual `mpv.conf` entries
 * still take precedence for advanced overrides.
 *
 * The subtitle box is controlled by the border settings: with `sub-border-style=opaque-box` the
 * border colour/size draw a box tightly around each line of text (the "background").
 */
object MpvSubtitleOptions {
    fun yesNo(value: Boolean): String = if (value) "yes" else "no"

    /**
     * Combine an `#RRGGBB` or `#AARRGGBB` color with a 0-255 opacity into mpv `#AARRGGBB` format.
     */
    fun colorWithAlpha(rgbHex: String, opacity: String): String {
        val alphaInt = opacity.toIntOrNull()?.coerceIn(0, 255) ?: return rgbHex
        val clean = rgbHex.removePrefix("#")
        val rrggbb =
            when (clean.length) {
                6 -> clean
                8 -> clean.substring(2)
                else -> return rgbHex
            }
        val alphaHex = alphaInt.toString(16).padStart(2, '0').uppercase()
        return "#$alphaHex$rrggbb"
    }

    /** Raw option values for `MPVLib.setOptionString`. */
    fun buildOptions(appPreferences: AppPreferences): Map<String, String> {
        // In mpv, sub-use-margins=yes places subtitles in the black borders, i.e. across the whole
        // screen; =no confines them to the video frame.
        val anchoredToScreen = appPreferences.getValue(appPreferences.playerMpvSubAnchor) != "frame"
        val subUseMargins = yesNo(anchoredToScreen)
        val borderEnabled = appPreferences.getValue(appPreferences.playerMpvSubBorderEnabled)
        val borderSize =
            if (borderEnabled) {
                appPreferences.getValue(appPreferences.playerMpvSubBorderSize)
            } else {
                "0"
            }
        val borderColor =
            colorWithAlpha(
                appPreferences.getValue(appPreferences.playerMpvSubBorderColor),
                appPreferences.getValue(appPreferences.playerMpvSubBorderOpacity),
            )
        // The weight travels inside the family name, because mpv has no weight option of its own.
        val font = appPreferences.getValue(appPreferences.playerMpvSubFont)
        val weight =
            appPreferences.getValue(appPreferences.playerMpvSubFontWeight).toIntOrNull()
                ?: SubtitleFonts.DEFAULT_WEIGHT
        val position =
            appPreferences.getValue(appPreferences.playerMpvSubPosition).toIntOrNull() ?: 100

        return mapOf(
            "sub-font" to SubtitleFonts.fontOption(font, weight),
            "sub-font-size" to appPreferences.getValue(appPreferences.playerMpvSubFontSize),
            "sub-color" to appPreferences.getValue(appPreferences.playerMpvSubColor),
            "sub-pos" to position.toString(),
            "sub-margin-y" to marginY(position).toString(),
            "sub-use-margins" to subUseMargins,
            "sub-ass-force-margins" to subUseMargins,
            "sub-outline-size" to borderSize,
            "sub-outline-color" to borderColor,
            "sub-back-color" to "#00000000",
            "sub-shadow-offset" to "0",
            "sub-border-style" to appPreferences.getValue(appPreferences.playerMpvSubBorderStyle),
            "sub-ass-override" to appPreferences.getValue(appPreferences.playerMpvSubAssOverride),
        )
    }

    /**
     * Positions below [TOP_ANCHOR_LIMIT] are measured from the top of the screen.
     *
     * libass anchors plain text subtitles by their bottom edge, and the position it is given is
     * where that edge ends up. The bottom half of the range needs exactly that, but near the top
     * the requested line eats into the gap - the text is drawn as high as its own height allows -
     * and at the very top libass clamps the text against the screen edge. Anchoring the top half by
     * the top edge instead keeps the configured gap and lets multi line subtitles grow downward
     * from it.
     */
    fun isTopAnchored(positionPercent: Int): Boolean = positionPercent < TOP_ANCHOR_LIMIT

    /** `sub-align-y` for [positionPercent]. */
    fun alignY(positionPercent: Int): String =
        if (isTopAnchored(positionPercent)) "top" else "bottom"

    /**
     * `sub-margin-y` for [positionPercent], in mpv's scaled pixels: 720 of them are the screen
     * height, so a percentage maps straight onto the margin.
     */
    fun marginY(positionPercent: Int): Int =
        if (isTopAnchored(positionPercent)) positionPercent * SCALED_PX_HEIGHT / 100 else 0

    private const val TOP_ANCHOR_LIMIT = 50
    private const val SCALED_PX_HEIGHT = 720
}
