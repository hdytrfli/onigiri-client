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
        val topMargin =
            appPreferences.getValue(appPreferences.playerMpvSubMarginTop).toIntOrNull() ?: 5
        val bottomMargin =
            appPreferences.getValue(appPreferences.playerMpvSubMarginBottom).toIntOrNull() ?: 5

        return mapOf(
            "sub-font" to SubtitleFonts.fontOption(font, weight),
            "sub-font-size" to appPreferences.getValue(appPreferences.playerMpvSubFontSize),
            "sub-color" to appPreferences.getValue(appPreferences.playerMpvSubColor),
            "sub-pos" to subPos(topMargin, bottomMargin).toString(),
            "sub-margin-y" to marginY(topMargin).toString(),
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
     * Vertical alignment for the styling override. The plain style stays bottom-anchored, so a
     * plain or converted cue that carries its own top alignment (a `{\an8}` tag) still lands at the
     * top edge and picks up the top margin. Native ASS/SSA scripts keep their own alignment and
     * margins.
     */
    const val ALIGN_Y = "bottom"

    /**
     * `sub-pos` for the two margins.
     *
     * Bottom-anchored text sits `100 - sub-pos` percent up from the bottom edge plus the margin
     * from [marginY], while top-anchored text is placed by that margin measured from the top edge.
     * The margin therefore carries [topMargin], and `sub-pos` is pulled back by the same amount so
     * bottom subtitles end up at [bottomMargin].
     *
     * These options only reach plain text subtitles and converted formats such as SRT; native
     * ASS/SSA scripts keep the position and margins they carry.
     */
    fun subPos(topMargin: Int, bottomMargin: Int): Int =
        (100 - bottomMargin + topMargin).coerceIn(0, 150)

    /**
     * `sub-margin-y` for [topMargin], in mpv's scaled pixels: 720 of them are the screen height, so
     * a percentage maps straight onto the margin.
     */
    fun marginY(topMargin: Int): Int = topMargin * SCALED_PX_HEIGHT / 100

    private const val SCALED_PX_HEIGHT = 720
}
