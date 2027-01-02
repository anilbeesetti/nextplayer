package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.core.common.extensions.getFilenameFromUri
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.feature.player.extensions.externalAudio
import dev.anilbeesetti.nextplayer.feature.player.extensions.externalAudioIndex
import dev.anilbeesetti.nextplayer.feature.player.extensions.getName
import dev.anilbeesetti.nextplayer.feature.player.state.rememberTracksState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(UnstableApi::class)
@Composable
fun BoxScope.AudioTrackSelectorView(
    modifier: Modifier = Modifier,
    show: Boolean,
    player: Player,
    onSelectAudioClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    OverlayView(
        modifier = modifier,
        show = show,
        title = stringResource(R.string.select_audio_track),
    ) {
        AudioTrackSelectorContent(
            player = player,
            onSelectAudioClick = onSelectAudioClick,
            onDismiss = onDismiss,
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
internal fun AudioTrackSelectorContent(
    player: Player,
    onSelectAudioClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val audioTracksState = rememberTracksState(
        player = player,
        C.TRACK_TYPE_AUDIO,
    )

    val context = LocalContext.current

    var audioNames by remember { mutableStateOf(value = emptyList<String>()) }

    LaunchedEffect(
        key1 = player,
        audioTracksState.tracks,
    ) {
        val uris = player.currentMediaItem?.mediaMetadata?.externalAudio.orEmpty()
        audioNames = withContext(Dispatchers.IO) {
            uris.map { context.getFilenameFromUri(uri = it) }
        }
    }

    Column(
        modifier = Modifier
            .verticalScroll(state = rememberScrollState())
            .padding(bottom = 24.dp)
            .padding(horizontal = 24.dp)
            .selectableGroup(),
    ) {
        audioTracksState.tracks.forEachIndexed { index, track ->
            RadioButtonRow(
                selected = track.isSelected,
                text = track.mediaTrackGroup.externalAudioIndex
                    ?.let { audioNames.getOrNull(index = it) }
                    ?: track.mediaTrackGroup.getName(
                        C.TRACK_TYPE_AUDIO,
                        index = index,
                    ),
                onClick = {
                    audioTracksState.switchTrack(index = index)
                    onDismiss()
                },
            )
        }

        RadioButtonRow(
            selected = audioTracksState.tracks.none { it.isSelected },
            text = stringResource(R.string.disable),
            onClick = {
                audioTracksState.switchTrack(index = -1)
                onDismiss()
            },
        )

        Spacer(modifier = Modifier.size(16.dp))

        FilledTonalButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                onSelectAudioClick()
                onDismiss()
            },
        ) {
            Text(text = stringResource(R.string.open_audio))
        }
    }
}
