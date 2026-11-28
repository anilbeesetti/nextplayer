package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import dev.anilbeesetti.nextplayer.core.common.Utils
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackStats
import dev.anilbeesetti.nextplayer.feature.player.service.getPlaybackStats
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
internal fun BoxScope.PlaybackStatsView(
    player: Player,
    preferences: PlayerPreferences,
    isTv: Boolean,
    dpadUpDown: Int?,
    onDismiss: () -> Unit,
) {
    var page by remember { mutableStateOf(StatsPage.OVERVIEW) }
    val showLiveStats = page != StatsPage.CONTROLS
    var stats by remember(player) { mutableStateOf<PlaybackStats?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(
        player,
        lifecycle,
        showLiveStats,
    ) {
        if (!showLiveStats) return@LaunchedEffect
        val controller = player as? MediaController ?: return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (controller.isConnected) {
                stats = controller.getPlaybackStats()
                delay(1_000)
            }
            stats = null
        }
    }

    OverlayView(
        show = true,
        title = stringResource(R.string.stats_for_nerds),
    ) {
        Column(Modifier.navigationBarsPadding()) {
            SecondaryScrollableTabRow(
                selectedTabIndex = page.ordinal,
                edgePadding = 12.dp,
            ) {
                StatsPage.entries.forEach { tab ->
                    Tab(
                        selected = page == tab,
                        onClick = { page = tab },
                        text = { Text(stringResource(tab.title)) },
                    )
                }
            }
            key(page) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(
                            horizontal = 24.dp,
                            vertical = 8.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    when (page) {
                        StatsPage.OVERVIEW -> OverviewStats(
                            player,
                            stats,
                        )

                        StatsPage.FRAMES -> FrameStats(stats)

                        StatsPage.BUFFER -> BufferStats(stats)

                        StatsPage.CONTROLS -> ControlStats(
                            preferences,
                            isTv,
                            dpadUpDown,
                        )

                        StatsPage.TRACKS -> TrackStats(
                            player,
                            stats,
                        )
                    }
                }
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.End).padding(horizontal = 16.dp),
            ) {
                Text(stringResource(R.string.done))
            }
        }
    }
}

private enum class StatsPage(val title: Int) {
    OVERVIEW(R.string.playback_stats_overview),
    FRAMES(R.string.playback_stats_frames),
    BUFFER(R.string.playback_stats_buffer_tab),
    CONTROLS(R.string.playback_stats_controls),
    TRACKS(R.string.playback_stats_tracks),
}

@OptIn(UnstableApi::class)
@Composable
private fun OverviewStats(player: Player, snapshot: PlaybackStats?) {
    if (snapshot == null || (snapshot.video == null && snapshot.audio == null)) {
        Text(stringResource(R.string.playback_stats_unavailable))
    }
    if (snapshot != null && (snapshot.video != null || snapshot.audio != null)) {
        StatsHeading(stringResource(R.string.playback))
        StatsRow(
            R.string.title,
            player.mediaMetadata.title?.toString(),
        )
        StatsRow(
            R.string.format,
            snapshot.video?.containerMimeType ?: snapshot.audio?.containerMimeType,
        )
        StatsRow(
            R.string.duration,
            player.duration.takeIf {
                it != C.TIME_UNSET
            }?.let(Utils::formatDurationMillis),
        )
        StatsRow(
            R.string.playback_stats_buffer,
            stringResource(
                R.string.playback_stats_seconds,
                snapshot.bufferedMs / 1_000.0,
            ),
        )
    }
    snapshot?.video?.let { video ->
        StatsHeading(stringResource(R.string.video))
        StatsRow(
            R.string.codec,
            video.codecs ?: video.sampleMimeType,
        )
        StatsRow(
            R.string.decoder,
            snapshot.videoDecoder,
        )
        VideoResolutionAndRate(video)
        StatsRow(
            R.string.bitrate,
            Utils.formatBitrate(video.bitrate.toLong()),
        )
        video.colorInfo?.let { color ->
            StatsRow(
                R.string.playback_stats_hdr_transfer,
                when (color.colorTransfer) {
                    C.COLOR_TRANSFER_ST2084 -> "PQ"
                    C.COLOR_TRANSFER_HLG -> "HLG"
                    else -> null
                },
            )
            if (color.lumaBitdepth > 0) {
                StatsRow(
                    R.string.playback_stats_bit_depth,
                    stringResource(
                        R.string.playback_stats_bits,
                        color.lumaBitdepth,
                    ),
                )
            }
        }
        StatsRow(
            R.string.playback_stats_dropped_frames,
            snapshot.droppedFrames?.toString(),
        )
    }
    snapshot?.audio?.let { audio ->
        StatsHeading(stringResource(R.string.audio))
        StatsRow(
            R.string.codec,
            audio.codecs ?: audio.sampleMimeType,
        )
        StatsRow(
            R.string.decoder,
            snapshot.audioDecoder,
        )
        AudioChannelsAndSampleRate(audio)
        StatsRow(
            R.string.bitrate,
            Utils.formatBitrate(audio.bitrate.toLong()),
        )
    }
}

@Composable
internal fun StatsHeading(text: String) {
    Text(
        text,
        Modifier.padding(top = 8.dp),
        style = MaterialTheme.typography.titleSmall,
    )
}

@Composable
internal fun StatsRow(label: Int, value: String?) {
    if (value.isNullOrBlank()) return
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(label),
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
        Text(
            text = value,
            modifier = Modifier.weight(1.5f),
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
