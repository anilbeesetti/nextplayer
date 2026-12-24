package dev.anilbeesetti.nextplayer.feature.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.bottomSheetScrimColor
import dev.anilbeesetti.nextplayer.feature.player.extensions.getName
import dev.anilbeesetti.nextplayer.feature.player.state.rememberTracksState
import dev.anilbeesetti.nextplayer.feature.player.ui.TrackSelectorRow

@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
internal fun PlaybackTracksSheet(
    player: Player,
    trackType: @C.TrackType Int,
    onDismiss: () -> Unit,
) {
    val subtitle = trackType == C.TRACK_TYPE_TEXT
    val state = rememberTracksState(
        player,
        trackType,
    )
    ModalBottomSheet(
        scrimColor = bottomSheetScrimColor(),
        onDismissRequest = onDismiss,
        containerColor = BottomSheetDefaults.ContainerColor,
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
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            Text(
                stringResource(if (subtitle) R.string.subtitle else R.string.audio),
                Modifier.padding(bottom = 16.dp),
                style = MaterialTheme.typography.headlineSmallEmphasized,
            )
            if (state.tracks.isEmpty()) {
                Text(
                    stringResource(
                        when (trackType) {
                            C.TRACK_TYPE_TEXT -> R.string.no_subtitle_tracks_found
                            else -> R.string.no_audio_tracks_found
                        },
                    ),
                )
            }
            state.tracks.forEachIndexed { index, track ->
                TrackSelectorRow(
                    isFirstItem = index == 0,
                    isLastItem = !subtitle && index == state.tracks.lastIndex,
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
            if (subtitle && state.tracks.isNotEmpty()) {
                TrackSelectorRow(
                    isFirstItem = false,
                    isLastItem = true,
                    selected = state.tracks.none { it.isSelected },
                    text = stringResource(R.string.disable),
                    onClick = {
                        state.switchTrack(-1)
                        onDismiss()
                    },
                )
            }
        }
    }
}
