package dev.anilbeesetti.nextplayer.feature.playlist

import androidx.core.net.toUri
import dev.anilbeesetti.nextplayer.core.data.playlist.M3UDocumentPermissionManager
import dev.anilbeesetti.nextplayer.core.data.repository.PlaylistRepository
import dev.anilbeesetti.nextplayer.core.model.PlaylistType
import kotlinx.coroutines.CancellationException

internal suspend fun PlaylistRepository.deleteWithDocumentGrant(
    playlistId: Long,
    type: PlaylistType,
    source: String?,
    permissionManager: M3UDocumentPermissionManager,
) {
    if (type != PlaylistType.M3U_FILE || source == null) {
        delete(playlistId)
        return
    }
    permissionManager.delete(source.toUri()) {
        delete(playlistId)
        try {
            countFilePlaylistsBySource(source) == 0
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            // The playlist was deleted even if the grant could not be released.
            false
        }
    }
}
