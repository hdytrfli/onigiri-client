package dev.hdytrfli.onigiri.player.local.domain

import android.content.SharedPreferences
import java.util.UUID
import javax.inject.Inject

/** Per-item decoder overrides chosen from the player's options sheet. */
data class PlayerOptionOverrides(
    val videoOutput: String? = null,
    val audioOutput: String? = null,
    val hardwareDecoding: String? = null,
)

/**
 * Remembers the decoder options chosen for each media item, so the player sheet's choices survive
 * playback and apply the next time that item is opened. The global options in Settings remain the
 * defaults for items without an override.
 *
 * Keys include the server + user scope, so one account's choices never leak into another. Stale
 * keys from other scopes are simply never read.
 */
class PlayerOptionsStore @Inject constructor(private val sharedPreferences: SharedPreferences) {

    fun get(scope: String, itemId: UUID): PlayerOptionOverrides =
        PlayerOptionOverrides(
            videoOutput = sharedPreferences.getString(key(scope, itemId, VO_SUFFIX), null),
            audioOutput = sharedPreferences.getString(key(scope, itemId, AO_SUFFIX), null),
            hardwareDecoding = sharedPreferences.getString(key(scope, itemId, HWDEC_SUFFIX), null),
        )

    fun set(scope: String, itemId: UUID, overrides: PlayerOptionOverrides) {
        val editor = sharedPreferences.edit()
        editor.putOptional(key(scope, itemId, VO_SUFFIX), overrides.videoOutput)
        editor.putOptional(key(scope, itemId, AO_SUFFIX), overrides.audioOutput)
        editor.putOptional(key(scope, itemId, HWDEC_SUFFIX), overrides.hardwareDecoding)
        editor.apply()
    }

    private fun SharedPreferences.Editor.putOptional(key: String, value: String?) {
        if (value == null) remove(key) else putString(key, value)
    }

    private fun key(scope: String, itemId: UUID, suffix: String) =
        "pref_player_option_${scope}_${itemId}_$suffix"

    companion object {
        private const val VO_SUFFIX = "vo"
        private const val AO_SUFFIX = "ao"
        private const val HWDEC_SUFFIX = "hwdec"
    }
}
