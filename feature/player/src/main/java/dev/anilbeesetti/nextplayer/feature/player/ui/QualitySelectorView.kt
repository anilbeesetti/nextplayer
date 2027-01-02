package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.feature.player.state.rememberTracksState
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
@Composable
internal fun QualitySelectorContent(player: Player, onDismiss: () -> Unit) {
    val videoTracksState = rememberTracksState(
        player = player,
        trackType = C.TRACK_TYPE_VIDEO,
    )

    var trackSelectionParameters by remember(player) {
        mutableStateOf(player.trackSelectionParameters)
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onTrackSelectionParametersChanged(parameters: TrackSelectionParameters) {
                trackSelectionParameters = parameters
            }
        }

        player.addListener(listener)

        onDispose {
            player.removeListener(listener)
        }
    }

    val qualityTracks = remember(videoTracksState.tracks) {
        videoTracksState.tracks
            .flatMap { group ->
                (0 until group.length).mapNotNull { trackIndex ->
                    if (!group.isTrackSupported(trackIndex)) {
                        return@mapNotNull null
                    }

                    VideoQualityTrack(
                        group = group,
                        trackIndex = trackIndex,
                        format = group.getTrackFormat(trackIndex),
                    )
                }
            }
            .sortedWith(
                compareByDescending<VideoQualityTrack> {
                    it.format.height.takeIf { height -> height != Format.NO_VALUE } ?: 0
                }.thenByDescending {
                    it.format.width.takeIf { width -> width != Format.NO_VALUE } ?: 0
                }.thenByDescending {
                    it.format.bitrate
                },
            )
    }

    val selectedVideoOverride = qualityTracks.firstNotNullOfOrNull { quality ->
        trackSelectionParameters.overrides[quality.group.mediaTrackGroup]
    }

    Column(
        modifier = Modifier
            .verticalScroll(state = rememberScrollState())
            .padding(bottom = 24.dp)
            .padding(horizontal = 24.dp)
            .selectableGroup(),
    ) {
        if (qualityTracks.isEmpty()) {
            Text(
                text = stringResource(R.string.no_video_tracks_found),
                modifier = Modifier.padding(4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            if (qualityTracks.size > 1) {
                RadioButtonRow(
                    selected = selectedVideoOverride == null,
                    text = stringResource(R.string.auto),
                    onClick = {
                        player.trackSelectionParameters = player.trackSelectionParameters
                            .buildUpon()
                            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                            .setTrackTypeDisabled(
                                C.TRACK_TYPE_VIDEO,
                                false,
                            )
                            .build()

                        onDismiss()
                    },
                )
            }

            qualityTracks.forEach { quality ->
                val isSelected = selectedVideoOverride?.let { override ->
                    quality.group.mediaTrackGroup == override.mediaTrackGroup &&
                        quality.trackIndex in override.trackIndices
                } ?: (
                    qualityTracks.size == 1 &&
                        quality.group.isTrackSelected(quality.trackIndex)
                    )

                val format = quality.format

                val resolutionText = if (
                    format.width > 0 && format.height > 0
                ) {
                    stringResource(
                        R.string.playback_stats_resolution,
                        format.width,
                        format.height,
                    )
                } else {
                    format.label?.takeIf { it.isNotBlank() }
                        ?: stringResource(R.string.unknown)
                }

                RadioButtonRow(
                    selected = isSelected,
                    text = listOfNotNull(
                        resolutionText,
                        format.bitrateText(),
                    ).joinToString(" • "),
                    onClick = {
                        player.trackSelectionParameters = player.trackSelectionParameters
                            .buildUpon()
                            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                            .setTrackTypeDisabled(
                                C.TRACK_TYPE_VIDEO,
                                false,
                            )
                            .addOverride(
                                TrackSelectionOverride(
                                    quality.group.mediaTrackGroup,
                                    quality.trackIndex,
                                ),
                            )
                            .build()

                        onDismiss()
                    },
                )
            }
        }
    }
}

private data class VideoQualityTrack(
    val group: Tracks.Group,
    val trackIndex: Int,
    val format: Format,
)

private fun Format.bitrateText(): String? {
    if (bitrate <= 0 || bitrate == Format.NO_VALUE) return null

    return if (bitrate >= 1_000_000) {
        String.format(
            Locale.getDefault(),
            "%.1f Mbps",
            bitrate / 1_000_000f,
        )
    } else {
        "${(bitrate / 1_000f).roundToInt()} Kbps"
    }
}
