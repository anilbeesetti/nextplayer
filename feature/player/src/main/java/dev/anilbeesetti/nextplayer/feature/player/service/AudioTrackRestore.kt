package dev.anilbeesetti.nextplayer.feature.player.service

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.feature.player.extensions.audioTrackIndex
import dev.anilbeesetti.nextplayer.feature.player.extensions.externalAudio
import dev.anilbeesetti.nextplayer.feature.player.extensions.externalAudioIndex

@UnstableApi
internal fun MediaItem.audioTrackToRestore(
    tracks: Tracks,
    pendingSelection: Pair<String, Uri>?,
    rememberSelections: Boolean,
): Int? {
    if (pendingSelection != null && pendingSelection.first == mediaId) {
        val audioIndex = mediaMetadata.externalAudio.indexOf(pendingSelection.second)
        if (audioIndex >= 0) {
            val trackIndex = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
                .indexOfFirst {
                    it.isSupported(true) &&
                        it.mediaTrackGroup.externalAudioIndex == audioIndex
                }
            if (trackIndex >= 0) return trackIndex
        }
    }
    return mediaMetadata.audioTrackIndex.takeIf { rememberSelections }
}
