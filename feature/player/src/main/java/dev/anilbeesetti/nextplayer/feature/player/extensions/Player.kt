package dev.anilbeesetti.nextplayer.feature.player.extensions

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.session.MediaController
import dev.anilbeesetti.nextplayer.core.common.Logger
import dev.anilbeesetti.nextplayer.feature.player.service.setMediaControllerIsScrubbingModeEnabled

/**
 * Switches to selected track.
 *
 * @param trackType The type of track to switch.
 * @param trackIndex The index of the track to switch to, or null to enable the track.
 *
 * if trackIndex is a negative number, the track will be disabled
 * if trackIndex is a valid index, the track will be switched to that index
 */
fun Player.switchTrack(trackType: @C.TrackType Int, trackIndex: Int) {
    val trackTypeText = when (trackType) {
        C.TRACK_TYPE_AUDIO -> "audio"
        C.TRACK_TYPE_TEXT -> "subtitle"
        else -> throw IllegalArgumentException("Invalid track type: $trackType")
    }

    if (trackIndex < 0) {
        Logger.logDebug(
            tag = "Player",
            message = "Disabling $trackTypeText",
        )
        trackSelectionParameters = trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(
                trackType,
                true,
            )
            .build()
    } else {
        val tracks = currentTracks.groups.filter { it.type == trackType }

        if (tracks.isEmpty() || trackIndex >= tracks.size) {
            Logger.logError(
                tag = "Player",
                message = "Operation failed: Invalid track index: $trackIndex",
            )
            return
        }

        Logger.logDebug(
            tag = "Player",
            message = "Setting $trackTypeText track: $trackIndex",
        )
        val trackSelectionOverride = TrackSelectionOverride(
            tracks[trackIndex].mediaTrackGroup,
            0,
        )

        // Override the track selection parameters to force the selection of the specified track.
        trackSelectionParameters = trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(
                trackType,
                false,
            )
            .setOverrideForType(trackSelectionOverride)
            .build()
    }
}

@UnstableApi
fun Player.getManuallySelectedTrackIndex(trackType: @C.TrackType Int): Int? {
    val isDisabled = trackSelectionParameters.disabledTrackTypes.contains(trackType)
    if (isDisabled) return -1

    val trackOverrides = trackSelectionParameters.overrides.values.map { it.mediaTrackGroup }
    val trackOverride = trackOverrides.firstOrNull { it.type == trackType } ?: return null
    val tracks = currentTracks.groups.filter { it.type == trackType }

    return tracks.indexOfFirst { it.mediaTrackGroup == trackOverride }.takeIf { it != -1 }
}

fun Player.addAdditionalSubtitleConfiguration(subtitle: MediaItem.SubtitleConfiguration) {
    val currentMediaItemLocal = currentMediaItem ?: return
    val existingSubConfigurations =
        currentMediaItemLocal.localConfiguration?.subtitleConfigurations ?: emptyList()

    if (existingSubConfigurations.any { it.id == subtitle.id }) {
        return
    }

    val textTracks = currentTracks.groups.filter { it.type == C.TRACK_TYPE_TEXT && it.isSupported }
    val position = currentPosition

    val updateMediaItem = currentMediaItemLocal
        .buildUpon()
        .setSubtitleConfigurations(existingSubConfigurations + listOf(element = subtitle))
        .build()
        .copy(
            positionMs = position,
            subtitleTrackIndex = textTracks.size,
        )

    reloadCurrentMediaItem(updateMediaItem)
}

/** Recreates only the current source, retaining the playlist, shuffle order and playback position. */
@androidx.annotation.OptIn(UnstableApi::class)
fun Player.reloadCurrentMediaItem(item: MediaItem) {
    val position = currentPosition
    val index = currentMediaItemIndex
    val exoPlayer = this as? ExoPlayer
    val shuffleOrder = exoPlayer?.shuffleOrder
    addMediaItem(
        index + 1,
        item.copy(positionMs = position),
    )
    seekToExactPosition(
        mediaItemIndex = index + 1,
        positionMs = position,
    )
    removeMediaItem(index)
    shuffleOrder?.let { exoPlayer.setShuffleOrder(it) }
}

private const val EXACT_SEEK_END_MS = 10_000L

/**
 * Fast seeking moves to a key frame. There is none after the last one, so a seek to the end lands
 * before it and replays the last part instead of finishing. Call this after a seek to make seeks
 * into the end exact. The parameters stay until the next seek, because a seek made while scrubbing
 * runs later.
 */
@OptIn(UnstableApi::class)
internal fun ExoPlayer.seekExactlyNearEnd(requestedMs: Long, configured: SeekParameters) {
    val duration = duration.takeIf { it != C.TIME_UNSET && it >= 0 } ?: return
    val nearEnd = requestedMs >= duration - EXACT_SEEK_END_MS
    val wanted = if (nearEnd) SeekParameters.EXACT else configured
    if (seekParameters == wanted) return

    setSeekParameters(wanted)
    // The seek that just happened still used the old parameters.
    if (nearEnd) seekTo(requestedMs)
}

// Source reloads and restored positions should retain the requested timestamp.
@OptIn(UnstableApi::class)
internal fun Player.seekToExactPosition(
    positionMs: Long,
    mediaItemIndex: Int = currentMediaItemIndex,
) {
    val exoPlayer = this as? ExoPlayer
    val previousSeekParameters = exoPlayer?.seekParameters
    exoPlayer?.setSeekParameters(SeekParameters.EXACT)
    try {
        seekTo(
            mediaItemIndex,
            positionMs,
        )
    } finally {
        exoPlayer?.setSeekParameters(previousSeekParameters)
    }
}

@OptIn(UnstableApi::class)
fun Player.setIsScrubbingModeEnabled(enabled: Boolean) {
    when (this) {
        is MediaController -> this.setMediaControllerIsScrubbingModeEnabled(enabled = enabled)
        is ExoPlayer -> this.isScrubbingModeEnabled = enabled
    }
}
