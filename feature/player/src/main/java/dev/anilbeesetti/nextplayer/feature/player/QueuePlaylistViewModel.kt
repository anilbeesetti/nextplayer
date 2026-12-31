package dev.anilbeesetti.nextplayer.feature.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.anilbeesetti.nextplayer.core.data.repository.MediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.PlaylistRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

internal enum class QueuePlaylistSaveState { IDLE, SAVING, SAVED, NO_LIBRARY_VIDEOS, FAILED }

@KoinViewModel
internal class QueuePlaylistViewModel(
    private val mediaRepository: MediaRepository,
    private val playlistRepository: PlaylistRepository,
) : ViewModel() {
    private val saveState = MutableStateFlow(QueuePlaylistSaveState.IDLE)
    val state = saveState.asStateFlow()

    fun save(name: String, queueUris: List<String>) {
        if (name.isBlank() || saveState.value == QueuePlaylistSaveState.SAVING) return
        saveState.value = QueuePlaylistSaveState.SAVING
        viewModelScope.launch {
            saveState.value = try {
                val library = mediaRepository.observeLibraryVideoLikes().first()
                val uris = queueUris.filter { it in library }
                if (uris.isEmpty()) {
                    QueuePlaylistSaveState.NO_LIBRARY_VIDEOS
                } else {
                    playlistRepository.create(
                        name = name.trim(),
                        videoUris = uris,
                    )
                    QueuePlaylistSaveState.SAVED
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                QueuePlaylistSaveState.FAILED
            }
        }
    }

    fun reset() {
        if (saveState.value != QueuePlaylistSaveState.SAVING) {
            saveState.value = QueuePlaylistSaveState.IDLE
        }
    }
}
