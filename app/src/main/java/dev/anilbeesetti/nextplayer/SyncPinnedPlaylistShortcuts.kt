package dev.anilbeesetti.nextplayer

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.anilbeesetti.nextplayer.core.model.PlaylistSummary
import dev.anilbeesetti.nextplayer.core.ui.components.CapturePlaylistShortcutArtwork
import kotlinx.coroutines.CompletableDeferred

@Composable
internal fun SyncPinnedPlaylistShortcuts(viewModel: MainViewModel) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var capture by remember { mutableStateOf<ShortcutArtworkCapture?>(null) }

    LaunchedEffect(
        viewModel,
        lifecycle,
    ) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.syncPinnedPlaylists { playlist ->
                val request = ShortcutArtworkCapture(playlist)
                capture = request
                try {
                    request.result.await()
                } finally {
                    capture = null
                }
            }
        }
    }

    capture?.let { request ->
        key(request) {
            CapturePlaylistShortcutArtwork(playlist = request.playlist) { artwork ->
                request.result.complete(artwork)
            }
        }
    }
}

private class ShortcutArtworkCapture(val playlist: PlaylistSummary) {
    val result = CompletableDeferred<Bitmap?>()
}
