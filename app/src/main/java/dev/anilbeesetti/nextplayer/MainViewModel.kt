package dev.anilbeesetti.nextplayer

import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.viewModelScope
import dev.anilbeesetti.nextplayer.core.data.repository.PlaylistRepository
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.PlaylistSummary
import dev.anilbeesetti.nextplayer.core.ui.base.MviViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(
    private val preferencesRepository: PreferencesRepository,
    private val playlistRepository: PlaylistRepository,
    private val context: Context,
) : MviViewModel<MainActivityUiState, Nothing>() {

    private val updatedShortcuts = mutableMapOf<Long, PlaylistSummary>()

    val playerPreferences = preferencesRepository.playerPreferences

    private val stateInternal =
        MutableStateFlow<MainActivityUiState>(value = MainActivityUiState.Loading)
    override val state: StateFlow<MainActivityUiState> = stateInternal.asStateFlow()

    init {
        viewModelScope.launch {
            preferencesRepository.storedApplicationPreferences.collect { preferences ->
                stateInternal.update { MainActivityUiState.Success(preferences = preferences) }
            }
        }
    }

    internal suspend fun syncPinnedPlaylists(renderArtwork: suspend (PlaylistSummary) -> Bitmap?) {
        playlistRepository.observePlaylists().distinctUntilChanged().collectLatest { playlists ->
            val pinnedIds = withContext(Dispatchers.IO) {
                PlaylistShortcut.pinnedPlaylistIds(context)
            }
            updatedShortcuts.keys.retainAll(pinnedIds)
            for (playlist in playlists) {
                if (playlist.id !in pinnedIds) continue
                val appearance = playlist.copy(
                    itemCount = 0,
                    lastRefreshedAt = null,
                    createdAt = 0,
                )
                if (updatedShortcuts[playlist.id] == appearance) continue
                val artwork = renderArtwork(playlist)
                val updated = withContext(Dispatchers.IO) {
                    PlaylistShortcut.updatePinned(
                        context,
                        playlist,
                        artwork,
                    )
                }
                if (updated && artwork != null) updatedShortcuts[playlist.id] = appearance
            }
        }
    }

    override fun onAction(action: Nothing) = Unit
}

sealed interface MainActivityUiState {
    object Loading : MainActivityUiState
    data class Success(val preferences: ApplicationPreferences) : MainActivityUiState
}
