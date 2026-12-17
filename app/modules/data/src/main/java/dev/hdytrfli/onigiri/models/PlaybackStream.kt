package dev.hdytrfli.onigiri.models

/** A resolved stream URL plus the server playback session used for transcoded streams. */
data class PlaybackStream(val url: String, val playSessionId: String? = null)
