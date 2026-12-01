package dev.hdytrfli.onigiri.player.local.domain

import android.content.SharedPreferences
import java.util.UUID
import javax.inject.Inject

/** Per-item decoder overrides chosen from the player's options sheet. */
data class PlayerOptionOverrides(
    val videoOutput: String? = null,
    val audioOutput: String? = null,
    val hardwareDecoding: String? = null,
) {
    val isEmpty: Boolean
        get() = videoOutput == null && audioOutput == null && hardwareDecoding == null
}

/**
 * Remembers the decoder options chosen for each media item, so the player sheet's overrides survive
 * playback and apply the next time that item is opened. The global options in Settings remain the
 * defaults for items without an override.
 *
 * Entries are scoped to the active server + user, like [TrackSelectionStore].
 */
class PlayerOptionsStore @Inject constructor(private val sharedPreferences: SharedPreferences) {

    fun get(scope: String, itemId: UUID): PlayerOptionOverrides {
        ensureScope(scope)
        return PlayerOptionOverrides(
            videoOutput = sharedPreferences.getString(VIDEO_PREFIX + itemId, null),
            audioOutput = sharedPreferences.getString(AUDIO_PREFIX + itemId, null),
            hardwareDecoding = sharedPreferences.getString(HWDEC_PREFIX + itemId, null),
        )
    }

    fun set(scope: String, itemId: UUID, overrides: PlayerOptionOverrides) {
        ensureScope(scope)
        val editor = sharedPreferences.edit()
        editor.putNullable(VIDEO_PREFIX + itemId, overrides.videoOutput)
        editor.putNullable(AUDIO_PREFIX + itemId, overrides.audioOutput)
        editor.putNullable(HWDEC_PREFIX + itemId, overrides.hardwareDecoding)
        editor.apply()
    }

    private fun SharedPreferences.Editor.putNullable(key: String, value: String?) {
        if (value == null) remove(key) else putString(key, value)
    }

    private fun ensureScope(scope: String) {
        if (sharedPreferences.getString(SCOPE_KEY, null) == scope) return
        val editor = sharedPreferences.edit()
        sharedPreferences.all.keys
            .filter {
                it.startsWith(VIDEO_PREFIX) ||
                    it.startsWith(AUDIO_PREFIX) ||
                    it.startsWith(HWDEC_PREFIX)
            }
            .forEach(editor::remove)
        editor.putString(SCOPE_KEY, scope)
        editor.apply()
    }

    companion object {
        private const val VIDEO_PREFIX = "pref_player_vo_"
        private const val AUDIO_PREFIX = "pref_player_ao_"
        private const val HWDEC_PREFIX = "pref_player_hwdec_"
        private const val SCOPE_KEY = "pref_player_options_scope"
    }
}
