package dev.hdytrfli.onigiri.settings.presentation.models

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import dev.hdytrfli.onigiri.settings.domain.models.Preference as PreferenceBackend

data class PreferenceLongInput(
    @param:StringRes override val nameStringResource: Int,
    @param:StringRes override val descriptionStringRes: Int,
    @param:DrawableRes override val iconDrawableId: Int? = null,
    override val enabled: Boolean = true,
    override val dependencies: List<PreferenceBackend<Boolean>> = emptyList(),
    val onClick: (Preference) -> Unit = {},
    val backendPreference: PreferenceBackend<Long>,
    @param:StringRes val prefixRes: Int? = null,
    @param:StringRes val suffixRes: Int? = null,
    val value: Long = -1L,
    /** Backend milliseconds per displayed unit (e.g. 1000 for a value shown in seconds). */
    val unitScale: Long = 1L,
) : Preference
