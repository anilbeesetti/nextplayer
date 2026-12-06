package dev.anilbeesetti.nextplayer

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.anilbeesetti.nextplayer.core.data.repository.PlaylistRepository
import dev.anilbeesetti.nextplayer.core.model.PlaylistSummary
import dev.anilbeesetti.nextplayer.core.ui.components.CapturePlaylistShortcutArtwork
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

@Composable
internal fun SyncPinnedPlaylistShortcuts() {
    val context = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val repository = koinInject<PlaylistRepository>()
    val updateMutex = remember { Mutex() }
    val playlists by produceState(
        emptyList<PlaylistSummary>(),
        repository,
        lifecycle,
    ) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            repository.observePlaylists().distinctUntilChanged().collect { playlists ->
                val pinnedIds =
                    withContext(Dispatchers.IO) { PlaylistShortcut.pinnedPlaylistIds(context) }
                value = playlists.filter { it.id in pinnedIds }
            }
        }
    }

    for (playlist in playlists) {
        key(
            playlist.id,
            playlist.name,
            playlist.artwork,
            playlist.collageVideoUris,
        ) {
            var attempt by remember { mutableIntStateOf(0) }
            var retryOnResume by remember { mutableStateOf(false) }
            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                if (retryOnResume) {
                    retryOnResume = false
                    attempt++
                }
            }
            key(attempt) {
                val captured = remember { CompletableDeferred<Bitmap?>() }
                var capturing by remember { mutableStateOf(true) }
                if (capturing) {
                    CapturePlaylistShortcutArtwork(playlist = playlist) {
                        capturing = false
                        captured.complete(it)
                    }
                }
                LaunchedEffect(captured) {
                    val artwork = captured.await()
                    val updated = updateMutex.withLock {
                        withContext(Dispatchers.IO) {
                            PlaylistShortcut.updatePinned(
                                context,
                                playlist,
                                artwork,
                            )
                        }
                    }
                    retryOnResume = !updated || artwork == null
                }
            }
        }
    }
}
