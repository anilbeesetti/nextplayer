package dev.anilbeesetti.nextplayer.feature.player.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.state.PlayerStateObserver
import androidx.media3.ui.compose.state.observeState
import dev.anilbeesetti.nextplayer.feature.player.extensions.switchTrack

@UnstableApi
@Composable
fun rememberTracksState(player: Player?, trackType: @C.TrackType Int): TracksState {
    val tracksState = remember(
        player,
        trackType,
    ) {
        TracksState(
            player = player,
            trackType = trackType,
        )
    }
    LaunchedEffect(tracksState) { tracksState.observe() }
    return tracksState
}

@UnstableApi
class TracksState(private val player: Player?, private val trackType: @C.TrackType Int) {
    var tracks: List<Tracks.Group> by mutableStateOf(value = emptyList())
        private set

    private val playerStateObserver: PlayerStateObserver? =
        player?.observeState(Player.EVENT_TRACKS_CHANGED) { updateTracks() }

    fun switchTrack(index: Int) {
        val player = player ?: return
        if (!player.isCommandAvailable(Player.COMMAND_SET_TRACK_SELECTION_PARAMETERS)) return
        val trackIndex = if (index < 0) {
            index
        } else {
            val selected = tracks.getOrNull(index) ?: return
            player.currentTracks.groups.filter { it.type == trackType }
                .indexOfFirst { it.mediaTrackGroup == selected.mediaTrackGroup }
                .takeIf { it >= 0 } ?: return
        }
        player.switchTrack(
            trackType = trackType,
            trackIndex = trackIndex,
        )
    }

    suspend fun observe() {
        updateTracks()
        playerStateObserver?.observe()
    }

    private fun updateTracks() {
        tracks = player?.currentTracks?.groups
            ?.filter { it.type == trackType && it.isSupported } ?: emptyList()
    }
}
