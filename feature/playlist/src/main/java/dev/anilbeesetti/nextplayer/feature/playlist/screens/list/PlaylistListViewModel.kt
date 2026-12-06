package dev.anilbeesetti.nextplayer.feature.playlist.screens.list

import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.viewModelScope
import dev.anilbeesetti.nextplayer.core.common.service.system.SystemService
import dev.anilbeesetti.nextplayer.core.data.playlist.M3UDocumentPermissionManager
import dev.anilbeesetti.nextplayer.core.data.playlist.M3UParser
import dev.anilbeesetti.nextplayer.core.data.playlist.M3UUrlProgress
import dev.anilbeesetti.nextplayer.core.data.repository.PlaylistRepository
import dev.anilbeesetti.nextplayer.core.domain.GetSortedVideosUseCase
import dev.anilbeesetti.nextplayer.core.media.sync.MediaSynchronizer
import dev.anilbeesetti.nextplayer.core.model.M3UPlaylist
import dev.anilbeesetti.nextplayer.core.model.PlaylistArtwork
import dev.anilbeesetti.nextplayer.core.model.PlaylistSummary
import dev.anilbeesetti.nextplayer.core.model.PlaylistType
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.base.ActionState
import dev.anilbeesetti.nextplayer.core.ui.base.DataState
import dev.anilbeesetti.nextplayer.core.ui.base.MviViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.core.annotation.InjectedParam
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class PlaylistListViewModel(
    private val playlistRepository: PlaylistRepository,
    private val m3uParser: M3UParser,
    private val documentPermissionManager: M3UDocumentPermissionManager,
    private val mediaSynchronizer: MediaSynchronizer,
    private val systemService: SystemService,
    private val getSortedVideos: GetSortedVideosUseCase,
    @InjectedParam internal var output: Output,
) : MviViewModel<PlaylistListUiState, PlaylistUiAction>() {

    data class Output(val openPlaylist: (Long) -> Unit, val openSettings: () -> Unit)

    private var linkedLoadJob: Job? = null

    private val stateInternal = MutableStateFlow(value = PlaylistListUiState())
    override val state: StateFlow<PlaylistListUiState> = stateInternal.asStateFlow()

    init {
        viewModelScope.launch {
            state.map { it.creationDialog }.distinctUntilChanged().collectLatest {
                if (it == PlaylistCreationDialog.LOCAL_NAME) {
                    getSortedVideos().catch { emit(emptyList()) }.collect { videos ->
                        stateInternal.update { state -> state.copy(playlistVideos = videos) }
                    }
                }
            }
        }

        viewModelScope.launch {
            playlistRepository.observePlaylists().collect { playlists ->
                stateInternal.update {
                    it.copy(playlistsDataState = DataState.Success(value = playlists))
                }
            }
        }
    }

    override fun onAction(action: PlaylistUiAction) {
        when (action) {
            is PlaylistUiAction.Synchronize -> synchronize()

            is PlaylistUiAction.LoadM3UFile -> loadM3UFile(action.uri)

            is PlaylistUiAction.OnSettingsClick -> output.openSettings()

            is PlaylistUiAction.OnPlaylistClick -> output.openPlaylist(action.playlist.id)

            is PlaylistUiAction.ShowCreationChooser -> showCreationDialog(
                PlaylistCreationDialog.CHOOSER,
            )

            is PlaylistUiAction.ChooseLocalPlaylist -> showCreationDialog(
                PlaylistCreationDialog.LOCAL_NAME,
            )

            is PlaylistUiAction.ChooseM3UUrl -> showCreationDialog(PlaylistCreationDialog.M3U_URL)

            is PlaylistUiAction.DismissCreation -> showCreationDialog(PlaylistCreationDialog.NONE)

            is PlaylistUiAction.ShowRenameDialogFor -> stateInternal.update {
                it.copy(
                    showRenameDialogFor = action.playlist,
                    saveActionState = ActionState.Idle,
                )
            }

            is PlaylistUiAction.DismissRenameDialog -> stateInternal.update {
                it.copy(
                    showRenameDialogFor = null,
                    saveActionState = ActionState.Idle,
                )
            }

            is PlaylistUiAction.ShowDeleteDialogFor -> stateInternal.update {
                it.copy(
                    showDeleteDialogFor = action.playlist,
                    saveActionState = ActionState.Idle,
                )
            }

            is PlaylistUiAction.DismissDeleteDialog -> stateInternal.update {
                it.copy(
                    showDeleteDialogFor = null,
                    saveActionState = ActionState.Idle,
                )
            }

            is PlaylistUiAction.CreateLocal -> createLocal(
                action.name,
                action.artwork,
                action.videoUris,
            )

            is PlaylistUiAction.LoadM3UUrl -> loadM3UUrl(action.url)

            is PlaylistUiAction.CreateImportedM3U -> createImportedM3U(
                action.name,
                action.artwork,
            )

            is PlaylistUiAction.Rename -> rename(
                action.playlistId,
                action.name,
            )

            is PlaylistUiAction.Delete -> delete(action.playlistId)
        }
    }

    private fun synchronize() {
        mediaSynchronizer.startSync()
    }

    private fun loadM3UFile(uri: Uri) {
        if (linkedLoadJob?.isActive == true) return
        showCreationDialog(PlaylistCreationDialog.M3U_FILE_LOADING)
        loadM3U(
            PlaylistType.M3U_FILE,
            uri.toString(),
        ) { m3uParser.parseUri(uri) }
    }

    private fun showCreationDialog(dialog: PlaylistCreationDialog) {
        linkedLoadJob?.cancel()
        stateInternal.update {
            it.copy(
                creationDialog = dialog,
                importedM3U = null,
                m3uUrlProgress = null,
                saveActionState = ActionState.Idle,
            )
        }
    }

    private fun createLocal(name: String, artwork: PlaylistArtwork?, videoUris: List<String>) {
        save {
            val playlistId = playlistRepository.create(
                name = name,
                videoUris = videoUris,
                artwork = artwork,
            )
            stateInternal.update { it.copy(creationDialog = PlaylistCreationDialog.NONE) }
            output.openPlaylist(playlistId)
        }
    }

    private fun loadM3UUrl(url: String) {
        val source = url.trim()
        loadM3U(
            PlaylistType.M3U_URL,
            source,
        ) { onProgress ->
            m3uParser.parseUrl(
                url = source,
                onProgress = onProgress,
            )
        }
    }

    private fun loadM3U(
        type: PlaylistType,
        source: String,
        parse: suspend ((M3UUrlProgress) -> Unit) -> Result<M3UPlaylist>,
    ) {
        if (linkedLoadJob?.isActive == true) return
        stateInternal.update { it.copy(saveActionState = ActionState.Running) }
        linkedLoadJob = viewModelScope.launch {
            val job = coroutineContext.job
            try {
                val playlist = parse { progress ->
                    stateInternal.update {
                        if (job.isActive) it.copy(m3uUrlProgress = progress) else it
                    }
                }.getOrThrow()
                stateInternal.update {
                    it.copy(
                        creationDialog = PlaylistCreationDialog.M3U_REVIEW,
                        importedM3U = ImportedM3U(
                            type,
                            source,
                            playlist,
                        ),
                        m3uUrlProgress = null,
                        saveActionState = ActionState.Idle,
                    )
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                val message = error.message?.takeIf(String::isNotBlank)
                    ?: systemService.getString(R.string.playlist_load_failed)
                if (type == PlaylistType.M3U_URL) {
                    stateInternal.update {
                        it.copy(
                            m3uUrlProgress = null,
                            saveActionState = ActionState.Failed(
                                Error(
                                    message,
                                    error,
                                ),
                            ),
                        )
                    }
                } else {
                    stateInternal.update {
                        it.copy(
                            creationDialog = PlaylistCreationDialog.NONE,
                            saveActionState = ActionState.Idle,
                        )
                    }
                    systemService.showToast(
                        message,
                        Toast.LENGTH_SHORT,
                    )
                }
            }
        }
    }

    private fun createImportedM3U(name: String, artwork: PlaylistArtwork?) {
        val draft = stateInternal.value.importedM3U ?: return
        save(errorMessage = {
            it.message ?: systemService.getString(R.string.playlist_save_failed)
        }) {
            val playlistId = withContext(NonCancellable) {
                val grant = if (draft.type == PlaylistType.M3U_FILE) {
                    documentPermissionManager.acquire(Uri.parse(draft.source)).getOrElse {
                        throw IllegalStateException(
                            systemService.getString(R.string.m3u_file_permission_failed),
                            it,
                        )
                    }
                } else {
                    null
                }
                try {
                    playlistRepository.createM3U(
                        type = draft.type,
                        source = draft.source,
                        playlist = draft.playlist.copy(playlistName = name),
                        artwork = artwork,
                    )
                } catch (error: Throwable) {
                    grant?.let(documentPermissionManager::release)
                    throw error
                }
            }
            stateInternal.update {
                it.copy(
                    creationDialog = PlaylistCreationDialog.NONE,
                    importedM3U = null,
                )
            }
            output.openPlaylist(playlistId)
        }
    }

    private fun rename(playlistId: Long, name: String) {
        save {
            playlistRepository.rename(
                playlistId = playlistId,
                name = name,
            )
            stateInternal.update { it.copy(showRenameDialogFor = null) }
        }
    }

    private fun delete(playlistId: Long) {
        viewModelScope.launch {
            try {
                val playlist = playlistRepository.getPlaylist(playlistId = playlistId)
                playlistRepository.delete(playlistId = playlistId)
                if (
                    playlist?.type == PlaylistType.M3U_FILE &&
                    playlistRepository.countFilePlaylistsBySource(playlist.source.orEmpty()) == 0
                ) {
                    playlist.source?.let(
                        block = Uri::parse,
                    )?.let(block = documentPermissionManager::release)
                }
                stateInternal.update { it.copy(showDeleteDialogFor = null) }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                showToast(R.string.playlist_delete_failed)
            }
        }
    }

    private fun save(
        errorMessage: (
            Throwable,
        ) -> String = { systemService.getString(R.string.playlist_save_failed) },
        block: suspend () -> Unit,
    ) {
        if (stateInternal.value.saveActionState.isRunning) return
        stateInternal.update { it.copy(saveActionState = ActionState.Running) }
        viewModelScope.launch {
            try {
                block()
                stateInternal.update { it.copy(saveActionState = ActionState.Success) }
            } catch (cancellation: CancellationException) {
                stateInternal.update { it.copy(saveActionState = ActionState.Idle) }
                throw cancellation
            } catch (error: Throwable) {
                stateInternal.update {
                    it.copy(
                        saveActionState = ActionState.Failed(
                            value = Error(
                                errorMessage(error),
                                error,
                            ),
                        ),
                    )
                }
            }
        }
    }

    private fun showToast(messageRes: Int) {
        systemService.showToast(
            text = systemService.getString(stringResId = messageRes),
            duration = Toast.LENGTH_SHORT,
        )
    }
}

enum class PlaylistCreationDialog {
    NONE,
    CHOOSER,
    LOCAL_NAME,
    M3U_URL,
    M3U_FILE_LOADING,
    M3U_REVIEW,
}

data class ImportedM3U(val type: PlaylistType, val source: String, val playlist: M3UPlaylist)

data class PlaylistListUiState(
    val playlistsDataState: DataState<List<PlaylistSummary>> = DataState.Loading,
    val saveActionState: ActionState = ActionState.Idle,
    val creationDialog: PlaylistCreationDialog = PlaylistCreationDialog.NONE,
    val importedM3U: ImportedM3U? = null,
    val m3uUrlProgress: M3UUrlProgress? = null,
    val playlistVideos: List<Video> = emptyList(),
    val showRenameDialogFor: PlaylistSummary? = null,
    val showDeleteDialogFor: PlaylistSummary? = null,
)

sealed interface PlaylistUiAction {
    data object Synchronize : PlaylistUiAction
    data class LoadM3UFile(val uri: Uri) : PlaylistUiAction

    data object OnSettingsClick : PlaylistUiAction
    data class OnPlaylistClick(val playlist: PlaylistSummary) : PlaylistUiAction
    data object ShowCreationChooser : PlaylistUiAction
    data object ChooseLocalPlaylist : PlaylistUiAction
    data object ChooseM3UUrl : PlaylistUiAction
    data object DismissCreation : PlaylistUiAction
    data class ShowRenameDialogFor(val playlist: PlaylistSummary) : PlaylistUiAction
    data object DismissRenameDialog : PlaylistUiAction
    data class ShowDeleteDialogFor(val playlist: PlaylistSummary) : PlaylistUiAction
    data object DismissDeleteDialog : PlaylistUiAction
    data class CreateLocal(
        val name: String,
        val artwork: PlaylistArtwork? = null,
        val videoUris: List<String> = emptyList(),
    ) : PlaylistUiAction
    data class LoadM3UUrl(val url: String) : PlaylistUiAction
    data class CreateImportedM3U(val name: String, val artwork: PlaylistArtwork?) : PlaylistUiAction
    data class Rename(val playlistId: Long, val name: String) : PlaylistUiAction
    data class Delete(val playlistId: Long) : PlaylistUiAction
}
