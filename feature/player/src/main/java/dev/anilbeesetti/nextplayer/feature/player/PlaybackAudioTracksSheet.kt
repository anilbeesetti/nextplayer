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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.feature.player.extensions.getName
import dev.anilbeesetti.nextplayer.feature.player.state.rememberTracksState
import dev.anilbeesetti.nextplayer.feature.player.ui.RadioButtonRow

@Composable
internal fun PlaybackAudioTrackButton(enabled: Boolean, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).tvFocusRing(),
    ) {
        Icon(
            painterResource(R.drawable.ic_audio_track),
            contentDescription = null,
        )
        Text(
            stringResource(R.string.audio),
            Modifier.padding(start = 8.dp),
        )
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaybackAudioTracksSheet(player: Player, onDismiss: () -> Unit) {
    val state = rememberTracksState(
        player,
        C.TRACK_TYPE_AUDIO,
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp).padding(bottom = 24.dp)
                .selectableGroup().testTag("playback_tracks"),
        ) {
            Text(
                stringResource(R.string.select_audio_track),
                Modifier.padding(bottom = 16.dp),
                style = MaterialTheme.typography.headlineSmall,
            )
            if (state.tracks.isEmpty()) {
                Text(stringResource(R.string.no_audio_tracks_found))
            }
            state.tracks.forEachIndexed { index, track ->
                RadioButtonRow(
                    selected = track.isSelected,
                    text = track.mediaTrackGroup.getName(
                        C.TRACK_TYPE_AUDIO,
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
