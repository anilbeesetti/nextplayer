package dev.anilbeesetti.nextplayer.feature.player

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.feature.player.extensions.getName
import dev.anilbeesetti.nextplayer.feature.player.state.rememberTracksState
import dev.anilbeesetti.nextplayer.feature.player.ui.RadioButtonRow

@Composable
internal fun PlaybackTrackButton(trackType: Int, enabled: Boolean, onClick: () -> Unit) {
    val subtitle = trackType == C.TRACK_TYPE_TEXT
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).tvFocusRing(),
    ) {
        Icon(
            painterResource(
                if (subtitle) R.drawable.ic_subtitle_track else R.drawable.ic_audio_track,
            ),
            contentDescription = null,
        )
        Text(
            stringResource(if (subtitle) R.string.subtitle else R.string.audio),
            Modifier.padding(start = 8.dp),
        )
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaybackTracksSheet(player: Player, trackType: Int, onDismiss: () -> Unit) {
    val subtitle = trackType == C.TRACK_TYPE_TEXT
    val state = rememberTracksState(
        player,
        trackType,
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        val isTv = LocalContext.current.isTelevision
        val initialFocus = remember { FocusRequester() }
        val focusedTrack = state.tracks.indexOfFirst { it.isSelected }.coerceAtLeast(0)
        LaunchedEffect(
            isTv,
            state.tracks.isNotEmpty(),
        ) {
            if (isTv && state.tracks.isNotEmpty()) initialFocus.requestFocus()
        }
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp).padding(bottom = 24.dp)
                .selectableGroup().testTag("playback_tracks"),
        ) {
            Text(
                stringResource(
                    if (subtitle) R.string.select_subtitle_track else R.string.select_audio_track,
                ),
                Modifier.padding(bottom = 16.dp),
                style = MaterialTheme.typography.headlineSmall,
            )
            if (state.tracks.isEmpty()) {
                val emptyMessage = if (subtitle) {
                    R.string.no_subtitle_tracks_found
                } else {
                    R.string.no_audio_tracks_found
                }
                Text(stringResource(emptyMessage))
            }
            if (subtitle && state.tracks.isNotEmpty()) {
                RadioButtonRow(
                    selected = state.tracks.none { it.isSelected },
                    text = stringResource(R.string.off),
                    onClick = {
                        state.switchTrack(-1)
                        onDismiss()
                    },
                )
            }
            state.tracks.forEachIndexed { index, track ->
                RadioButtonRow(
                    modifier = if (isTv && index == focusedTrack) {
                        Modifier.focusRequester(initialFocus)
                    } else {
                        Modifier
                    },
                    selected = track.isSelected,
                    text = track.mediaTrackGroup.getName(
                        trackType,
                        index,
                    ),
                    onClick = {
                        state.switchTrack(index)
                        onDismiss()
                    },
                )
            }
        }
    }
}
