package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.annotation.OptIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.core.common.Utils
import dev.anilbeesetti.nextplayer.core.model.DoubleTapGesture
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackStats
import dev.anilbeesetti.nextplayer.feature.player.state.rememberTracksState

@Composable
internal fun FrameStats(stats: PlaybackStats?) {
    if (stats?.renderedFrames == null) {
        Text(stringResource(R.string.playback_stats_no_frame_data))
        return
    }
    StatsRow(
        R.string.playback_stats_rendered_frames,
        stats.renderedFrames.toString(),
    )
    StatsRow(
        R.string.playback_stats_dropped_frames,
        stats.droppedFrames?.toString(),
    )
    StatsRow(
        R.string.playback_stats_skipped_frames,
        stats.skippedFrames?.toString(),
    )
    StatsRow(
        R.string.playback_stats_max_drops,
        stats.maxConsecutiveDroppedFrames?.toString(),
    )
    StatsRow(
        R.string.playback_stats_frame_offset,
        stats.meanFrameOffsetMs?.let {
            stringResource(
                R.string.playback_stats_milliseconds,
                it,
            )
        },
    )
}

@Composable
internal fun BufferStats(stats: PlaybackStats?) {
    if (stats == null) {
        Text(stringResource(R.string.playback_stats_unavailable))
        return
    }
    val state = when (stats.playbackState) {
        Player.STATE_BUFFERING -> R.string.playback_stats_buffering
        Player.STATE_READY -> R.string.playback_stats_ready
        Player.STATE_ENDED -> R.string.playback_stats_ended
        else -> R.string.playback_stats_idle
    }
    StatsRow(
        R.string.playback_stats_state,
        stringResource(state),
    )
    StatsRow(
        R.string.playback_stats_loading,
        stringResource(if (stats.isLoading) R.string.yes else R.string.no),
    )
    StatsRow(
        R.string.playback_stats_position,
        stats.positionMs.takeIf { it != C.TIME_UNSET }?.let(Utils::formatDurationMillis),
    )
    StatsRow(
        R.string.playback_stats_buffered_position,
        stats.bufferedPositionMs.takeIf { it != C.TIME_UNSET }?.let(Utils::formatDurationMillis),
    )
    StatsRow(
        R.string.playback_stats_buffer,
        stringResource(
            R.string.playback_stats_seconds,
            stats.bufferedMs / 1_000.0,
        ),
    )
}

@Composable
internal fun ControlStats(preferences: PlayerPreferences, isTv: Boolean, dpadUpDown: Int?) {
    if (isTv || dpadUpDown != null) {
        StatsHeading(stringResource(R.string.playback_stats_remote))
        if (isTv) {
            StatsRow(
                R.string.playback_stats_media_play_pause,
                stringResource(R.string.play_pause),
            )
            StatsRow(
                R.string.playback_stats_dpad_center,
                stringResource(R.string.playback_stats_dpad_center_action),
            )
            StatsRow(
                R.string.playback_stats_dpad_horizontal,
                stringResource(
                    R.string.playback_stats_seek_step,
                    preferences.seekIncrement,
                ),
            )
        }
        StatsRow(
            R.string.playback_stats_dpad_vertical,
            stringResource(
                when (dpadUpDown) {
                    0 -> R.string.playback_stats_adjust_volume
                    1 -> R.string.playback_stats_switch_item
                    else -> R.string.playback_stats_show_controls
                },
            ),
        )
    }
    if (!isTv) {
        StatsHeading(stringResource(R.string.playback_stats_touch))
        StatsRow(
            R.string.playback_stats_tap,
            stringResource(R.string.playback_stats_toggle_controls),
        )
        val doubleTapAction = when (preferences.doubleTapGesture) {
            DoubleTapGesture.PLAY_PAUSE -> R.string.play_pause
            DoubleTapGesture.FAST_FORWARD_AND_REWIND -> R.string.ff_rewind
            DoubleTapGesture.BOTH -> R.string.play_pause_ff_rewind
            DoubleTapGesture.NONE -> R.string.off
        }
        StatsRow(
            R.string.double_tap,
            stringResource(doubleTapAction),
        )
        if (preferences.useSeekControls) {
            StatsRow(
                R.string.playback_stats_horizontal_swipe,
                stringResource(R.string.playback_stats_seek),
            )
        }
        if (preferences.enableBrightnessSwipeGesture) {
            StatsRow(
                R.string.playback_stats_left_swipe,
                stringResource(R.string.playback_stats_adjust_brightness),
            )
        }
        if (preferences.enableVolumeSwipeGesture) {
            StatsRow(
                R.string.playback_stats_right_swipe,
                stringResource(R.string.playback_stats_adjust_volume),
            )
        }
        if (preferences.useLongPressControls) {
            StatsRow(
                R.string.long_press_gesture,
                stringResource(
                    R.string.long_press_gesture_desc,
                    preferences.longPressControlsSpeed,
                ),
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
internal fun TrackStats(player: Player, stats: PlaybackStats?) {
    val subtitles = rememberTracksState(
        player,
        C.TRACK_TYPE_TEXT,
    ).tracks.flatMap { group ->
        (0 until group.length).filter(group::isTrackSelected).map(group::getTrackFormat)
    }
    stats?.video?.let {
        TrackFormatStats(
            C.TRACK_TYPE_VIDEO,
            it,
        )
    }
    stats?.audio?.let {
        TrackFormatStats(
            C.TRACK_TYPE_AUDIO,
            it,
        )
    }
    if (subtitles.isEmpty()) {
        StatsHeading(stringResource(R.string.subtitle))
        Text(stringResource(R.string.off))
    } else {
        subtitles.forEach {
            TrackFormatStats(
                C.TRACK_TYPE_TEXT,
                it,
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun TrackFormatStats(trackType: @C.TrackType Int, format: Format) {
    StatsHeading(
        stringResource(
            when (trackType) {
                C.TRACK_TYPE_VIDEO -> R.string.video
                C.TRACK_TYPE_AUDIO -> R.string.audio
                else -> R.string.subtitle
            },
        ),
    )
    StatsRow(
        R.string.playback_stats_track_id,
        format.id,
    )
    StatsRow(
        R.string.title,
        format.label,
    )
    StatsRow(
        R.string.language,
        Utils.formatLanguage(format.language),
    )
    StatsRow(
        R.string.format,
        format.sampleMimeType,
    )
    StatsRow(
        R.string.codec,
        format.codecs,
    )
    when (trackType) {
        C.TRACK_TYPE_VIDEO -> VideoResolutionAndRate(format)
        C.TRACK_TYPE_AUDIO -> AudioChannelsAndSampleRate(format)
    }
    StatsRow(
        R.string.bitrate,
        Utils.formatBitrate(format.bitrate.toLong()),
    )
    if (format.selectionFlags and C.SELECTION_FLAG_DEFAULT != 0) {
        StatsRow(
            R.string.default_name,
            stringResource(R.string.yes),
        )
    }
    if (format.selectionFlags and C.SELECTION_FLAG_FORCED != 0) {
        StatsRow(
            R.string.playback_stats_forced_track,
            stringResource(R.string.yes),
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
internal fun VideoResolutionAndRate(video: Format) {
    if (video.width > 0 && video.height > 0) {
        StatsRow(
            R.string.resolution,
            stringResource(
                R.string.playback_stats_resolution,
                video.width,
                video.height,
            ),
        )
    }
    if (video.frameRate > 0) {
        StatsRow(
            R.string.frame_rate,
            stringResource(
                R.string.playback_stats_fps,
                video.frameRate,
            ),
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
internal fun AudioChannelsAndSampleRate(audio: Format) {
    if (audio.sampleRate > 0) {
        StatsRow(
            R.string.sample_rate,
            stringResource(
                R.string.playback_stats_hz,
                audio.sampleRate,
            ),
        )
    }
    StatsRow(
        R.string.channels,
        audio.channelCount.takeIf { it > 0 }?.toString(),
    )
}
