package dev.anilbeesetti.nextplayer.feature.more.screens.trash

import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.viewModelScope
import dev.anilbeesetti.nextplayer.core.data.repository.MediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.media.services.MediaOperationsService
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.ui.base.DataState
import dev.anilbeesetti.nextplayer.core.ui.base.MviViewModel
import dev.anilbeesetti.nextplayer.feature.videopicker.state.SelectionItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.InjectedParam
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class TrashViewModel(
    private val mediaOperationsService: MediaOperationsService,
    mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    @InjectedParam internal var output: Output,
) : MviViewModel<TrashUiState, TrashAction>() {

    data class Output(val navigateUp: () -> Unit, val playVideo: (String) -> Unit)

    private val stateInternal = MutableStateFlow(value = TrashUiState())
    override val state: StateFlow<TrashUiState> = stateInternal.asStateFlow()

    init {
        viewModelScope.launch {
            mediaRepository.observeTrashVideos()
                .catch { error ->
                    stateInternal.update { it.copy(videos = DataState.Error(value = error)) }
                }
                .collect { videos ->
                    stateInternal.update { it.copy(videos = DataState.Success(value = videos)) }
                }
        }
        viewModelScope.launch {
            preferencesRepository.applicationPreferences.collect { preferences ->
                stateInternal.update { it.copy(preferences = preferences) }
            }
        }
    }

    override fun onAction(action: TrashAction) {
        when (action) {
            is TrashAction.NavigateUp -> output.navigateUp()
            is TrashAction.PlayVideo -> output.playVideo(action.uri)
            is TrashAction.Restore -> restore(action.selectionItems)
            is TrashAction.DeletePermanently -> deletePermanently(action.selectionItems)
        }
    }

    private fun restore(selectionItems: Set<SelectionItem>) {
        viewModelScope.launch { mediaOperationsService.restoreMedia(selectionItems.toUris()) }
    }

    private fun deletePermanently(selectionItems: Set<SelectionItem>) {
        viewModelScope.launch {
            val uris = selectionItems.toUris()
            val direct = preferencesRepository.applicationPreferences.first().deletePermanently
            if (direct) {
                val deleted = mediaOperationsService.deleteMediaWithoutPrompt(uris)
                if (deleted != null) return@launch
            }
            mediaOperationsService.deleteMedia(
                uris,
                permanently = true,
            )
        }
    }

    private fun Set<SelectionItem>.toUris(): List<Uri> =
        filterIsInstance<SelectionItem.Video>().map { it.uriString.toUri() }
}

data class TrashUiState(
    val videos: DataState<List<Video>> = DataState.Loading,
    val preferences: ApplicationPreferences = ApplicationPreferences(),
)

sealed interface TrashAction {
    data object NavigateUp : TrashAction
    data class PlayVideo(val uri: String) : TrashAction

    data class Restore(val selectionItems: Set<SelectionItem>) : TrashAction
    data class DeletePermanently(val selectionItems: Set<SelectionItem>) : TrashAction
}
