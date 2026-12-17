package dev.hdytrfli.onigiri.presentation.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.R
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.player.local.domain.StreamInfo
import dev.hdytrfli.onigiri.player.local.mpv.PlaybackStats
import dev.hdytrfli.onigiri.ui.theme.Radius
import dev.hdytrfli.onigiri.ui.theme.spacings
import kotlinx.coroutines.delay

/** How often mpv is polled for the panel. */
private const val SAMPLE_INTERVAL_MS = 500L

/** How many mpv readings pass between refreshes of the server's view of the session (~4s). */
private const val SESSION_REFRESH_TICKS = 8

/** Stands in for a reading mpv did not provide, so the panel never changes shape. */
private const val NO_VALUE = "—"

/** Separator between the parts of one row, e.g. `aac · 2 ch`. */
private const val VALUE_SEPARATOR = " · "

private val PANEL_WIDTH = 300.dp
private val PANEL_CORNER = Radius.sheet
private val LABEL_WIDTH = 78.dp

/**
 * mpv's playback statistics: what is being decoded, how, and how well it is keeping up.
 *
 * The panel is a fixed-size table - every row is always present and reads [NO_VALUE] when mpv has
 * nothing to report - so the box neither resizes nor reflows as readings come and go. [loadStats]
 * is polled only while the panel is on screen.
 */
@Composable
fun PlayerStatsPanel(
    loadStats: () -> PlaybackStats,
    streamInfo: StreamInfo?,
    onRefreshStream: () -> Unit,
    modifier: Modifier = Modifier,
    sampleIntervalMs: Long = SAMPLE_INTERVAL_MS,
) {
    var stats by remember { mutableStateOf(PlaybackStats()) }

    LaunchedEffect(sampleIntervalMs) {
        var tick = 0
        while (true) {
            // Read on the main thread: an mpv property read is cheap, and staying on the same
            // thread as the player's teardown means a reading can never race the native handle
            // being destroyed.
            val next = loadStats()
            // While a new (e.g. transcoded) stream is loading mpv reports nothing yet; keep the
            // last reading instead of blanking every row for a few frames.
            val hasReading =
                next.width > 0 ||
                    next.videoCodec != null ||
                    next.audioCodec != null ||
                    next.fps != null ||
                    stats.width == 0
            if (hasReading) stats = next
            // How the server is delivering the stream barely changes, and costs a request to ask,
            // so it is refreshed far less often than mpv's counters.
            if (tick % SESSION_REFRESH_TICKS == 0) {
                onRefreshStream()
            }
            tick++
            delay(sampleIntervalMs)
        }
    }

    Column(
        modifier =
            modifier
                .width(PANEL_WIDTH)
                .clip(RoundedCornerShape(PANEL_CORNER))
                .background(colorResource(CoreR.color.player_background))
                .padding(
                    horizontal = 18.dp,
                    vertical = MaterialTheme.spacings.medium,
                ),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.extraSmall),
    ) {
        val stream = streamInfo
        val videoParts =
            listOfNotNull(
                if (stats.width > 0 && stats.height > 0) {
                    stringResource(R.string.player_stats_resolution, stats.width, stats.height)
                } else {
                    null
                },
                stats.fps?.let { stringResource(R.string.player_stats_fps_value, decimal(it, 2)) },
            )
        StatsRow(
            label = stringResource(R.string.player_stats_video),
            value = videoParts.joinToString(VALUE_SEPARATOR).ifBlank { NO_VALUE },
        )
        val codecParts = listOfNotNull(stats.videoCodec?.let(::shortCodec), stats.hardwareDecoder)
        StatsRow(
            label = stringResource(R.string.player_stats_codec),
            value = codecParts.joinToString(VALUE_SEPARATOR).ifBlank { NO_VALUE },
        )
        val bitrateValue =
            stats.videoBitrate?.let { bitrate ->
                stringResource(R.string.player_stats_mbps, decimal(bitrate / 1_000_000, 1))
            }
                ?: stream?.bitrate?.let { bitrate ->
                    stringResource(R.string.player_stats_mbps, decimal(bitrate / 1_000_000.0, 1))
                }
        StatsRow(
            label = stringResource(R.string.player_stats_bitrate),
            value = bitrateValue ?: NO_VALUE,
        )
        StatsRow(
            label = stringResource(R.string.player_stats_audio),
            value = audioValue(stats) ?: NO_VALUE,
        )
        StatsRow(label = stringResource(R.string.player_stats_dropped), value = droppedValue(stats))
        val timingParts =
            listOfNotNull(
                stats.avSyncSeconds?.let {
                    stringResource(R.string.player_stats_seconds, decimal(it, 3))
                },
                stats.bufferSeconds?.let {
                    stringResource(R.string.player_stats_seconds, decimal(it, 1))
                },
            )
        StatsRow(
            label = stringResource(R.string.player_stats_timing),
            value = timingParts.joinToString(VALUE_SEPARATOR).ifBlank { NO_VALUE },
        )
        StatsRow(
            label = stringResource(R.string.player_stats_stream),
            value = streamInfo?.playMethod?.let { stringResource(it.labelRes()) } ?: NO_VALUE,
        )

        if (stream != null) {
            StatsRowOrNothing(
                label = R.string.player_stats_target,
                parts =
                    listOfNotNull(
                        stream.videoCodec?.let { codecValue(it, stream.videoIsDirect) },
                        stream.audioCodec?.let { codecValue(it, stream.audioIsDirect) },
                        stream.audioChannels?.let {
                            stringResource(R.string.player_stats_channels, it)
                        },
                        stream.bitrate?.let {
                            stringResource(R.string.player_stats_mbps, decimal(it / 1_000_000.0, 1))
                        },
                    ),
            )
            val encodeParts =
                listOfNotNull(
                    stream.framerate?.let {
                        stringResource(R.string.player_stats_fps_value, decimal(it.toDouble(), 0))
                    },
                    stream.completionPercentage?.let {
                        stringResource(R.string.player_stats_percent, decimal(it, 1))
                    },
                )
            if (encodeParts.isNotEmpty()) {
                StatsRow(
                    label = stringResource(R.string.player_stats_encode),
                    value = encodeParts.joinToString(VALUE_SEPARATOR),
                )
            }
        }
        StatsRowOrNothing(
            label = R.string.player_stats_reason,
            parts = stream?.reasons.orEmpty(),
            maxLines = 2,
        )
    }
}

/** A label/value line, e.g. `Codec h264 (High)`. */
@Composable
private fun StatsRow(label: String, value: String, maxLines: Int = 1) {
    Row {
        Text(
            text = label,
            modifier = Modifier.width(LABEL_WIDTH),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Drops the row entirely when there is nothing to put in it, so the panel stays tight. */
@Composable
private fun StatsRowOrNothing(label: Int, parts: List<String>, maxLines: Int = 1) {
    if (parts.isEmpty()) return
    StatsRow(
        label = stringResource(label),
        value = parts.joinToString(VALUE_SEPARATOR),
        maxLines = maxLines,
    )
}

/** mpv sometimes returns the full FFmpeg codec list; keep only its first name to avoid clipping. */
private fun shortCodec(codec: String): String =
    codec.substringBefore(" / ").substringBefore(" (").trim()

/** `H264`, or `H264 (direct)` while the server passes that stream through untouched. */
@Composable
private fun codecValue(codec: String, isDirect: Boolean): String =
    if (isDirect) {
        stringResource(R.string.player_stats_codec_direct, codec.uppercase())
    } else {
        codec.uppercase()
    }

/** The play method, worded the way Jellyfin's own clients word it. */
private fun StreamInfo.PlayMethod.labelRes(): Int =
    when (this) {
        StreamInfo.PlayMethod.DIRECT_PLAY -> R.string.player_stats_direct_play
        StreamInfo.PlayMethod.DIRECT_STREAM -> R.string.player_stats_direct_stream
        StreamInfo.PlayMethod.REMUX -> R.string.player_stats_remux
        StreamInfo.PlayMethod.TRANSCODE -> R.string.player_stats_transcode
    }

/** `aac · 2 ch · 128 kbps`, or null when there is no audio track to describe. */
@Composable
private fun audioValue(stats: PlaybackStats): String? {
    if (stats.audioCodec == null && stats.audioChannels == null && stats.audioBitrate == null) {
        return null
    }

    return listOfNotNull(
            stats.audioCodec?.let(::shortCodec),
            stats.audioChannels?.let { stringResource(R.string.player_stats_channels, it) },
            stats.audioBitrate?.let {
                stringResource(R.string.player_stats_kbps, decimal(it / 1_000, 0))
            },
        )
        .joinToString(VALUE_SEPARATOR)
}

/** The drop total, with the per-counter breakdown as soon as any counter is non-zero. */
@Composable
private fun droppedValue(stats: PlaybackStats): String =
    listOfNotNull(
            stats.totalDroppedFrames.toString(),
            if (stats.totalDroppedFrames > 0 || stats.delayedFrames > 0) {
                stringResource(
                    R.string.player_stats_dropped_detail,
                    stats.droppedFrames,
                    stats.decoderDroppedFrames,
                    stats.delayedFrames,
                )
            } else {
                null
            },
        )
        .joinToString(VALUE_SEPARATOR)

/** Formats [value] to [digits] decimals. */
private fun decimal(value: Double, digits: Int): String = "%.${digits}f".format(value)
