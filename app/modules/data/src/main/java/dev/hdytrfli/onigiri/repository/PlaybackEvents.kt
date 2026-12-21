package dev.hdytrfli.onigiri.repository

import java.util.UUID
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** Playback updates emitted after the repository writes them locally (and to the server). */
sealed interface PlaybackEvent {
    val itemId: UUID

    /** A periodic progress report while the player is active. */
    data class Progress(override val itemId: UUID, val positionTicks: Long) : PlaybackEvent

    /** Playback stopped/exited; [playedPercentage] uses Jellyfin's 10% / 90% rules. */
    data class Stopped(
        override val itemId: UUID,
        val positionTicks: Long,
        val playedPercentage: Int,
    ) : PlaybackEvent
}

/**
 * App-wide in-memory stream for player changes. Repository implementations emit after they have
 * persisted the new user data, so the UI can update progress, Continue Watching, Next Up, and
 * episode counts without waiting for a pull refresh.
 */
object PlaybackEvents {
    private val _events = MutableSharedFlow<PlaybackEvent>(extraBufferCapacity = 64)
    val events = _events.asSharedFlow()

    fun publish(event: PlaybackEvent) {
        _events.tryEmit(event)
    }
}
