package dev.anilbeesetti.nextplayer.feature.playlist.screens.list

import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import dev.anilbeesetti.nextplayer.core.common.di.DiQualifiers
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
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.model.nameOrDateComparator
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.base.ActionState
import dev.anilbeesetti.nextplayer.core.ui.base.DataState
import dev.anilbeesetti.nextplayer.core.ui.base.MviViewModel
import dev.anilbeesetti.nextplayer.core.ui.base.SavedListSort
import dev.anilbeesetti.nextplayer.feature.playlist.PlaylistFileActions
import dev.anilbeesetti.nextplayer.feature.playlist.deleteWithDocumentGrant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.core.annotation.InjectedParam
import org.koin.core.annotation.KoinViewModel
import org.koin.core.annotation.Named

@KoinViewModel
class PlaylistListViewModel(
    private val playlistRepository: PlaylistRepository,
    private val m3uParser: M3UParser,
    private val documentPermissionManager: M3UDocumentPermissionManager,
    private val mediaSynchronizer: MediaSynchronizer,
    private val systemService: SystemService,
    private val getSortedVideos: GetSortedVideosUseCase,
    private val playlistFileActions: PlaylistFileActions,
    @InjectedParam internal var output: Output,
    savedStateHandle: SavedStateHandle = SavedStateHandle(),
    @Named(
        DiQualifiers.DEFAULT_DISPATCHER,
    ) private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : MviViewModel<PlaylistListUiState, PlaylistUiAction>() {

    data class Output(val openPlaylist: (Long) -> Unit, val openSettings: () -> Unit)

    private var linkedLoadJob: Job? = null

    private val stateInternal = MutableStateFlow(value = PlaylistListUiState())
    private val listSort = SavedListSort(
        savedStateHandle,
        stateInternal.value.sort,
    )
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
            playlistRepository.observePlaylists()
                .combine(listSort.changes) { items, sort ->
                    val sortedItems = items.sortedWith(
                        sort.nameOrDateComparator(
                            name = PlaylistSummary::name,
                            createdAt = PlaylistSummary::createdAt,
                            id = PlaylistSummary::id,
                        ),
                    )
                    sort to sortedItems
                }
                .flowOn(defaultDispatcher)
                .collect { (sort, items) ->
                    stateInternal.update {
                        val selectedIds = items.filter { item -> item.id in it.selectedIds }
                            .mapTo(
                                mutableSetOf(),
                                PlaylistSummary::id,
                            )
                        it.copy(
                            sort = sort,
                            playlistsDataState = DataState.Success(value = items),
                            selectedIds = selectedIds,
                            batchDialog = it.batchDialog.takeIf { selectedIds.isNotEmpty() },
                        )
                    }
                }
        }
    }

    override fun onAction(action: PlaylistUiAction) {
        when (action) {
            is PlaylistUiAction.ChangeSort -> listSort.update(action.sort)

            is PlaylistUiAction.Synchronize -> synchronize()

            is PlaylistUiAction.LoadM3UFile -> loadM3UFile(action.uri)

            is PlaylistUiAction.OnSettingsClick -> output.openSettings()

            is PlaylistUiAction.OnPlaylistClick -> {
                if (state.value.selectedIds.isEmpty()) {
                    output.openPlaylist(action.playlist.id)
                } else {
                    toggleSelection(action.playlist.id)
                }
            }

            is PlaylistUiAction.ToggleSelection -> toggleSelection(action.id)

            is PlaylistUiAction.SetDragSelection -> stateInternal.update {
                if (it.batchRunning) it else it.copy(selectedIds = action.ids)
            }

            PlaylistUiAction.SelectAll -> stateInternal.update {
                if (it.batchRunning) {
                    it
                } else {
                    it.copy(
                        selectedIds = it.playlists.mapTo(
                            mutableSetOf(),
                            PlaylistSummary::id,
                        ),
                    )
                }
            }

            PlaylistUiAction.ClearSelection -> stateInternal.update {
                if (it.batchRunning) {
                    it
                } else {
                    it.copy(
                        selectedIds = emptySet(),
                        batchDialog = null,
                    )
                }
            }

            is PlaylistUiAction.ShowBatchDialog -> stateInternal.update {
                if (it.batchRunning) {
                    it
                } else {
                    it.copy(
                        batchDialog = action.dialog,
                        batchError = null,
                    )
                }
            }

            PlaylistUiAction.DeleteSelection -> deleteSelection()

            is PlaylistUiAction.MergeSelection -> mergeSelection(action.name)

            PlaylistUiAction.ExportSelection -> runBatch(
                errorRes = R.string.playlist_export_failed,
            ) { ids ->
                val folder = systemService.pickFolder() ?: return@runBatch
                playlistFileActions.export(
                    ids.mapNotNull {
                        playlistRepository.getPlaylist(it)
                    },
                    folder,
                )
                systemService.showToast(
                    systemService.getString(R.string.playlists_exported),
                    Toast.LENGTH_SHORT,
                )
            }

            PlaylistUiAction.ShareSelection -> runBatch(
                errorRes = R.string.playlist_share_failed,
            ) { ids ->
                playlistFileActions.share(ids.mapNotNull { playlistRepository.getPlaylist(it) })
            }

            is PlaylistUiAction.ShowImportChooser -> showCreationDialog(
                PlaylistCreationDialog.IMPORT_CHOOSER,
            )

            is PlaylistUiAction.ChooseLocalPlaylist -> showCreationDialog(
                PlaylistCreationDialog.LOCAL_NAME,
            )

            is PlaylistUiAction.ChooseM3UUrl -> showCreationDialog(PlaylistCreationDialog.M3U_URL)

            is PlaylistUiAction.DismissCreation -> showCreationDialog(PlaylistCreationDialog.NONE)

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
        }
    }

    private fun toggleSelection(id: Long) {
        stateInternal.update {
            if (it.batchRunning || it.playlists.none { item -> item.id == id }) {
                it
            } else {
                it.copy(
                    selectedIds = if (id in
                        it.selectedIds
                    ) {
                        it.selectedIds - id
                    } else {
                        it.selectedIds + id
                    },
                )
            }
        }
    }

    private fun deleteSelection() = runBatch(errorRes = R.string.playlist_delete_failed) { ids ->
        for (id in ids) {
            playlistRepository.getPlaylist(id)?.let { playlist ->
                playlistRepository.deleteWithDocumentGrant(
                    id,
                    playlist.type,
                    playlist.source,
                    documentPermissionManager,
                )
            }
            stateInternal.update { it.copy(selectedIds = it.selectedIds - id) }
        }
        stateInternal.update { it.copy(batchDialog = null) }
    }

    private fun mergeSelection(name: String) {
        val selected = state.value.selectedPlaylists
        if (selected.size < 2 || selected.any { it.type != PlaylistType.LOCAL }) return
        runBatch(errorRes = R.string.playlist_save_failed) { ids ->
            val uris = withContext(defaultDispatcher) {
                ids.mapNotNull { playlistRepository.getPlaylist(it) }
                    .flatMap { playlist -> playlist.items.map { it.uri } }
            }
            val id = playlistRepository.create(
                name = name,
                videoUris = uris,
            )
            stateInternal.update {
                it.copy(
                    batchDialog = null,
                    selectedIds = emptySet(),
                )
            }
            output.openPlaylist(id)
        }
    }

    private fun runBatch(errorRes: Int, action: suspend (List<Long>) -> Unit) {
        val current = state.value
        if (current.batchRunning || current.selectedIds.isEmpty()) return
        val ids = current.selectedPlaylists.map(PlaylistSummary::id)
        if (ids.isEmpty()) return
        stateInternal.update {
            it.copy(
                batchRunning = true,
                batchError = null,
            )
        }
        viewModelScope.launch {
            try {
                action(ids)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                val error = systemService.getString(errorRes)
                if (state.value.batchDialog != null) {
                    stateInternal.update { it.copy(batchError = error) }
                } else {
                    systemService.showToast(
                        error,
                        Toast.LENGTH_SHORT,
                    )
                }
            } finally {
                stateInternal.update { it.copy(batchRunning = false) }
            }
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
            val persist: suspend () -> Long = {
                playlistRepository.createM3U(
                    type = draft.type,
                    source = draft.source,
                    playlist = draft.playlist.copy(playlistName = name),
                    artwork = artwork,
                )
            }
            val playlistId = if (draft.type == PlaylistType.M3U_FILE) {
                documentPermissionManager.save(
                    uri = Uri.parse(draft.source),
                    permissionError = {
                        IllegalStateException(
                            systemService.getString(R.string.m3u_file_permission_failed),
                            it,
                        )
                    },
                    persist = persist,
                )
            } else {
                withContext(NonCancellable) { persist() }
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
}

enum class PlaylistCreationDialog {
    NONE,
    IMPORT_CHOOSER,
    LOCAL_NAME,
    M3U_URL,
    M3U_FILE_LOADING,
    M3U_REVIEW,
}

data class ImportedM3U(val type: PlaylistType, val source: String, val playlist: M3UPlaylist)

enum class PlaylistBatchDialog { DELETE, MERGE }

data class PlaylistListUiState(
    val sort: Sort = Sort(
        by = Sort.By.DATE,
        order = Sort.Order.ASCENDING,
    ),
    val playlistsDataState: DataState<List<PlaylistSummary>> = DataState.Loading,
    val saveActionState: ActionState = ActionState.Idle,
    val creationDialog: PlaylistCreationDialog = PlaylistCreationDialog.NONE,
    val importedM3U: ImportedM3U? = null,
    val m3uUrlProgress: M3UUrlProgress? = null,
    val playlistVideos: List<Video> = emptyList(),
    val selectedIds: Set<Long> = emptySet(),
    val batchDialog: PlaylistBatchDialog? = null,
    val batchRunning: Boolean = false,
    val batchError: String? = null,
) {
    val playlists: List<PlaylistSummary>
        get() = (playlistsDataState as? DataState.Success)?.value.orEmpty()

    val selectedPlaylists: List<PlaylistSummary>
        get() = playlists.filter { it.id in selectedIds }
}

sealed interface PlaylistUiAction {
    data class ChangeSort(val sort: Sort) : PlaylistUiAction
    data object Synchronize : PlaylistUiAction
    data class LoadM3UFile(val uri: Uri) : PlaylistUiAction

    data object OnSettingsClick : PlaylistUiAction
    data class OnPlaylistClick(val playlist: PlaylistSummary) : PlaylistUiAction
    data class ToggleSelection(val id: Long) : PlaylistUiAction
    data class SetDragSelection(val ids: Set<Long>) : PlaylistUiAction
    data object SelectAll : PlaylistUiAction
    data object ClearSelection : PlaylistUiAction
    data class ShowBatchDialog(val dialog: PlaylistBatchDialog?) : PlaylistUiAction
    data object DeleteSelection : PlaylistUiAction
    data class MergeSelection(val name: String) : PlaylistUiAction
    data object ExportSelection : PlaylistUiAction
    data object ShareSelection : PlaylistUiAction
    data object ShowImportChooser : PlaylistUiAction
    data object ChooseLocalPlaylist : PlaylistUiAction
    data object ChooseM3UUrl : PlaylistUiAction
    data object DismissCreation : PlaylistUiAction
    data class CreateLocal(
        val name: String,
        val artwork: PlaylistArtwork? = null,
        val videoUris: List<String> = emptyList(),
    ) : PlaylistUiAction
    data class LoadM3UUrl(val url: String) : PlaylistUiAction
    data class CreateImportedM3U(val name: String, val artwork: PlaylistArtwork?) : PlaylistUiAction
}
