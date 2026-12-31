package dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Stable
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.viewModelScope
import dev.anilbeesetti.nextplayer.core.common.extensions.prettyName
import dev.anilbeesetti.nextplayer.core.common.service.system.SystemService
import dev.anilbeesetti.nextplayer.core.common.storagePermission
import dev.anilbeesetti.nextplayer.core.data.repository.MediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.PlaylistRepository
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.data.repository.VaultPinRepository
import dev.anilbeesetti.nextplayer.core.data.repository.VaultRepository
import dev.anilbeesetti.nextplayer.core.domain.GetFolderTreeMediaUseCase
import dev.anilbeesetti.nextplayer.core.domain.GetSortedMediaUseCase
import dev.anilbeesetti.nextplayer.core.domain.GetSortedVideosUseCase
import dev.anilbeesetti.nextplayer.core.domain.MediaHolder
import dev.anilbeesetti.nextplayer.core.media.services.MediaOperationsService
import dev.anilbeesetti.nextplayer.core.media.services.TransferEvent
import dev.anilbeesetti.nextplayer.core.media.services.TransferMode
import dev.anilbeesetti.nextplayer.core.media.services.TransferProgress
import dev.anilbeesetti.nextplayer.core.media.services.TransferResult
import dev.anilbeesetti.nextplayer.core.media.sync.MediaSynchronizer
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.Folder
import dev.anilbeesetti.nextplayer.core.model.MediaViewMode
import dev.anilbeesetti.nextplayer.core.model.PlaylistArtwork
import dev.anilbeesetti.nextplayer.core.model.PlaylistSummary
import dev.anilbeesetti.nextplayer.core.model.PlaylistType
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.model.findClosestFolder
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.base.DataState
import dev.anilbeesetti.nextplayer.core.ui.base.MviViewModel
import dev.anilbeesetti.nextplayer.feature.videopicker.screens.vault.isValidVaultPin
import dev.anilbeesetti.nextplayer.feature.videopicker.state.SelectionItem
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.core.annotation.InjectedParam
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class MediaPickerViewModel(
    private val getSortedMediaUseCase: GetSortedMediaUseCase,
    private val getSortedVideosUseCase: GetSortedVideosUseCase,
    private val getFolderTreeMediaUseCase: GetFolderTreeMediaUseCase,
    private val mediaOperationsService: MediaOperationsService,
    private val mediaRepository: MediaRepository,
    private val playlistRepository: PlaylistRepository,
    private val preferencesRepository: PreferencesRepository,
    private val mediaSynchronizer: MediaSynchronizer,
    private val vaultRepository: VaultRepository,
    private val vaultPinRepository: VaultPinRepository,
    private val systemService: SystemService,
    private val context: Context,
    @InjectedParam private val input: Input,
    @InjectedParam internal var output: Output,
) : MviViewModel<MediaPickerUiState, MediaPickerAction>() {

    data class Input(val folderId: String?, val observePickerMedia: Boolean = true)

    data class Output(
        val navigateUp: () -> Unit,
        val playVideo: (Uri) -> Unit,
        val playVideos: (List<Uri>) -> Unit,
        val openFolder: (String) -> Unit,
        val openSettings: () -> Unit,
        val openSearch: () -> Unit,
        val openVault: () -> Unit,
    )

    val folderPath = input.folderId

    private val stateInternal = MutableStateFlow(
        value = MediaPickerUiState(
            folderName = folderPath?.let { File(folderPath).prettyName },
            preferences = preferencesRepository.applicationPreferences.value,
        ),
    )
    override val state: StateFlow<MediaPickerUiState> = stateInternal.asStateFlow()

    private var mediaCollectJob: Job? = null
    private var folderSelectionLikesJob: Job? = null
    private val folderLikesRequest = MutableStateFlow<FolderLikesRequest?>(null)
    private var transferJob: Job? = null
    private var pendingVaultPin: String? = null
    private var playlistSelectionJob: Job? = null
    private var playlistLibraryJob: Job? = null
    private val playlistQuery = MutableStateFlow("")

    init {
        if (input.observePickerMedia && ContextCompat.checkSelfPermission(
                context,
                storagePermission,
            ) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            startMediaCollection()
        }
        collectPreferences()
        collectPlaylists()
    }

    override fun onAction(action: MediaPickerAction) {
        when (action) {
            is MediaPickerAction.OnNavigateUpClick -> output.navigateUp()

            is MediaPickerAction.OnPlayVideo -> output.playVideo(action.uri)

            is MediaPickerAction.OnFolderClick -> output.openFolder(action.folderPath)

            is MediaPickerAction.OnSettingsClick -> output.openSettings()

            is MediaPickerAction.OnSearchClick -> output.openSearch()

            is MediaPickerAction.OnVaultClick -> output.openVault()

            is MediaPickerAction.Refresh -> refresh()

            is MediaPickerAction.RenameVideo -> renameVideo(
                action.uri,
                action.to,
            )

            is MediaPickerAction.UpdateMenu -> updateMenu(action.transform)

            is MediaPickerAction.OnPermissionAccepted -> startMediaCollection()

            MediaPickerAction.Shuffle -> shuffleVideos()

            is MediaPickerAction.PlaySelectedItems -> playSelectedItems(action.selectionItems)

            is MediaPickerAction.DeleteSelectedItems -> deleteSelectedItems(
                action.selectionItems,
                action.permanently,
            )

            is MediaPickerAction.SetVideosLiked -> viewModelScope.launch {
                val changedCount = mediaRepository.setVideosLiked(
                    uris = action.uris,
                    liked = action.liked,
                )
                val messageRes = if (action.liked) {
                    R.plurals.videos_added_to_favorites
                } else {
                    R.plurals.videos_removed_from_favorites
                }
                systemService.showToast(
                    text = systemService.getQuantityString(
                        messageRes,
                        changedCount,
                        changedCount,
                    ),
                    duration = Toast.LENGTH_SHORT,
                )
            }

            is MediaPickerAction.ObserveFolderSelectionLikes ->
                observeFolderSelectionLikes(action.selection)

            is MediaPickerAction.ShareSelectedItems -> shareSelectedItems(action.selectionItems)

            is MediaPickerAction.ShowMediaInfo -> showMediaInfo(action.video)

            is MediaPickerAction.DismissMediaInfo -> stateInternal.update {
                it.copy(mediaInfo = null)
            }

            is MediaPickerAction.CopySelectedItems -> transferSelectedItems(
                action.selectionItems,
                TransferMode.COPY,
            )

            is MediaPickerAction.MoveSelectedItems -> transferSelectedItems(
                action.selectionItems,
                TransferMode.MOVE,
            )

            is MediaPickerAction.CancelTransfer -> cancelTransfer()

            is MediaPickerAction.RequestHideSelectedItems -> requestHideSelectedItems(
                action.selectionItems,
            )

            is MediaPickerAction.SubmitHidePin -> submitHidePin(action.pin)

            is MediaPickerAction.CompleteBiometricSetup -> completeBiometricSetup(action.enabled)

            is MediaPickerAction.ConfirmHidePendingItems -> confirmHidePendingItems()

            MediaPickerAction.DismissHideFlow -> {
                pendingVaultPin = null
                stateInternal.update { it.copy(hideFlow = HideFlowState.Idle) }
            }

            is MediaPickerAction.ShowAddToPlaylist -> showAddToPlaylist(action.selectionItems)

            is MediaPickerAction.SearchPlaylistTargets -> playlistQuery.value = action.query.trim()

            MediaPickerAction.OpenPlaylistEditor -> openPlaylistEditor()

            MediaPickerAction.ClosePlaylistEditor -> closePlaylistEditor()

            is MediaPickerAction.TogglePlaylistTarget -> togglePlaylistTarget(action.playlistId)

            MediaPickerAction.AddSelectionToPlaylists -> addSelectionToPlaylists()

            is MediaPickerAction.CreatePlaylistWithSelection -> createPlaylistWithSelection(
                action.name,
                action.artwork,
                action.videoUris,
            )

            is MediaPickerAction.DismissAddToPlaylist -> dismissAddToPlaylist()
        }
    }

    private fun startMediaCollection() {
        mediaSynchronizer.startSync()
        collectMedia()
    }

    private fun collectMedia() {
        mediaCollectJob?.cancel()
        stateInternal.update { currentState ->
            currentState.copy(mediaDataState = DataState.Loading)
        }
        mediaCollectJob = viewModelScope.launch {
            getSortedMediaUseCase(folderPath).collect { content ->
                stateInternal.update {
                    it.copy(
                        mediaDataState = DataState.Success(value = content.media),
                        recentlyPlayedVideo = content.recentlyPlayedVideo,
                    )
                }
            }
        }
    }

    private fun collectPreferences() {
        viewModelScope.launch {
            preferencesRepository.applicationPreferences.collect {
                stateInternal.update { currentState -> currentState.copy(preferences = it) }
            }
        }
    }

    private fun observeFolderSelectionLikes(selection: Set<SelectionItem>) {
        if (folderLikesRequest.value?.selection.orEmpty() == selection) return
        folderLikesRequest.value = selection.takeIf { it.isNotEmpty() }?.let(::FolderLikesRequest)
        stateInternal.update { it.copy(folderSelectionLikes = null) }
        if (selection.isEmpty()) {
            folderSelectionLikesJob?.cancel()
            folderSelectionLikesJob = null
            return
        }
        if (folderSelectionLikesJob?.isActive == true) return

        folderSelectionLikesJob = viewModelScope.launch {
            combine(
                mediaRepository.observePickerVideos(folderPath),
                preferencesRepository.applicationPreferences,
                folderLikesRequest.filterNotNull(),
            ) { videos, preferences, request ->
                request to resolveFolderSelectionLikes(
                    request.selection,
                    videos,
                    preferences,
                )
            }.flowOn(Dispatchers.Default).collect { (request, likes) ->
                if (request === folderLikesRequest.value) {
                    stateInternal.update { it.copy(folderSelectionLikes = likes) }
                }
            }
        }
    }

    // Keep requests distinct when a drag returns to the same selection before collection catches up.
    private class FolderLikesRequest(val selection: Set<SelectionItem>)

    private fun collectPlaylists() {
        viewModelScope.launch {
            playlistRepository.observePlaylists().combine(playlistQuery) { playlists, query ->
                playlists.filter {
                    it.type == PlaylistType.LOCAL &&
                        it.name.contains(
                            other = query,
                            ignoreCase = true,
                        )
                }
            }.flowOn(Dispatchers.Default).collect { playlists ->
                stateInternal.update { it.copy(playlists = playlists) }
            }
        }
    }

    private var pendingPlaylistVideos: List<Video> = emptyList()

    private fun showAddToPlaylist(selectedItems: Set<SelectionItem>) {
        playlistSelectionJob?.cancel()
        playlistLibraryJob?.cancel()
        playlistQuery.value = ""
        pendingPlaylistVideos = emptyList()
        stateInternal.update {
            it.copy(
                addToPlaylistState = AddToPlaylistState(
                    isVisible = true,
                    isSaving = true,
                ),
            )
        }
        playlistSelectionJob = viewModelScope.launch {
            try {
                val videos = withContext(Dispatchers.Default) { selectedItems.toVideos() }
                pendingPlaylistVideos = videos
                stateInternal.update {
                    it.copy(
                        addToPlaylistState = AddToPlaylistState(
                            isVisible = true,
                            hasVideos = videos.isNotEmpty(),
                            playlistVideos = videos,
                            initialVideoUris = videos.map(Video::uriString),
                            errorRes = if (videos.isEmpty()) {
                                R.string.playlist_selection_empty
                            } else {
                                null
                            },
                        ),
                    )
                }
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (_: Throwable) {
                stateInternal.update {
                    it.copy(
                        addToPlaylistState = AddToPlaylistState(
                            isVisible = true,
                            errorRes = R.string.playlist_selection_read_failed,
                        ),
                    )
                }
            }
        }
    }

    private fun openPlaylistEditor() {
        val selected = pendingPlaylistVideos
        if (selected.isEmpty() || stateInternal.value.addToPlaylistState.isSaving) return
        stateInternal.update {
            it.copy(addToPlaylistState = it.addToPlaylistState.copy(isEditing = true))
        }
        playlistLibraryJob?.cancel()
        playlistLibraryJob = viewModelScope.launch {
            val candidates = withContext(Dispatchers.Default) {
                val library = getSortedVideosUseCase().catch { emit(emptyList()) }.first()
                (selected + library).distinctBy(Video::uriString)
            }
            stateInternal.update {
                it.copy(
                    addToPlaylistState = it.addToPlaylistState.copy(playlistVideos = candidates),
                )
            }
        }
    }

    private fun closePlaylistEditor() {
        playlistLibraryJob?.cancel()
        stateInternal.update {
            it.copy(addToPlaylistState = it.addToPlaylistState.copy(isEditing = false))
        }
    }

    private fun togglePlaylistTarget(playlistId: Long) {
        stateInternal.update { state ->
            val picker = state.addToPlaylistState
            if (!picker.isVisible || picker.isSaving || !picker.hasVideos) return@update state
            val checkedIds = picker.checkedPlaylistIds
            val updatedIds = if (playlistId in
                checkedIds
            ) {
                checkedIds - playlistId
            } else {
                checkedIds + playlistId
            }
            state.copy(
                addToPlaylistState = picker.copy(
                    checkedPlaylistIds = updatedIds,
                    errorRes = null,
                ),
            )
        }
    }

    private fun addSelectionToPlaylists() {
        val picker = stateInternal.value.addToPlaylistState
        val playlistIds = picker.checkedPlaylistIds
        if (playlistIds.isEmpty()) return
        savePlaylistSelection(multiplePlaylists = playlistIds.size > 1) {
            playlistRepository.addVideosToPlaylists(
                playlistIds,
                picker.initialVideoUris,
            )
        }
    }

    private fun createPlaylistWithSelection(
        name: String,
        artwork: PlaylistArtwork?,
        videoUris: List<String>,
    ) {
        savePlaylistSelection {
            playlistRepository.create(
                name = name,
                videoUris = videoUris,
                artwork = artwork,
            )
            videoUris.size
        }
    }

    private fun savePlaylistSelection(
        multiplePlaylists: Boolean = false,
        block: suspend () -> Int,
    ) {
        if (pendingPlaylistVideos.isEmpty() || stateInternal.value.addToPlaylistState.isSaving) {
            return
        }
        stateInternal.update {
            it.copy(
                addToPlaylistState = it.addToPlaylistState.copy(
                    isSaving = true,
                    errorRes = null,
                ),
            )
        }
        viewModelScope.launch {
            try {
                val addedCount = block()
                playlistLibraryJob?.cancel()
                pendingPlaylistVideos = emptyList()
                stateInternal.update { it.copy(addToPlaylistState = AddToPlaylistState()) }
                showPlaylistItemsAddedToast(
                    addedCount,
                    multiplePlaylists,
                )
            } catch (error: kotlinx.coroutines.CancellationException) {
                stateInternal.update {
                    it.copy(addToPlaylistState = it.addToPlaylistState.copy(isSaving = false))
                }
                throw error
            } catch (_: Throwable) {
                stateInternal.update {
                    it.copy(
                        addToPlaylistState = it.addToPlaylistState.copy(
                            isSaving = false,
                            errorRes = R.string.playlist_update_failed,
                        ),
                    )
                }
            }
        }
    }

    private fun dismissAddToPlaylist() {
        if (stateInternal.value.addToPlaylistState.isSaving) return
        playlistLibraryJob?.cancel()
        pendingPlaylistVideos = emptyList()
        stateInternal.update { it.copy(addToPlaylistState = AddToPlaylistState()) }
    }

    private fun showPlaylistItemsAddedToast(addedCount: Int, multiplePlaylists: Boolean) {
        val message = when {
            multiplePlaylists && addedCount == 0 -> systemService.getString(
                R.string.already_in_selected_playlists,
            )

            multiplePlaylists -> systemService.getString(R.string.added_to_selected_playlists)

            addedCount == 0 -> systemService.getString(R.string.already_in_playlist)

            else -> systemService.getQuantityString(
                R.plurals.added_videos_to_playlist,
                quantity = addedCount,
                addedCount,
            )
        }
        systemService.showToast(
            text = message,
            Toast.LENGTH_SHORT,
        )
    }

    private fun shuffleVideos() {
        viewModelScope.launch {
            val videos = getSortedVideosUseCase(folderPath).first()
            val visibleVideos = if (
                folderPath != null &&
                stateInternal.value.preferences.mediaViewMode == MediaViewMode.FOLDERS
            ) {
                videos.filter { it.parentPath == folderPath }
            } else {
                videos
            }
            val uris = visibleVideos.shuffled().map { it.uriString.toUri() }
            if (uris.isNotEmpty()) output.playVideos(uris)
        }
    }

    private fun playSelectedItems(selectedItems: Set<SelectionItem>) {
        viewModelScope.launch {
            val videoUris = selectedItems.toVideos(inTreePlaybackOrder = true).map {
                it.uriString.toUri()
            }
            output.playVideos(videoUris)
        }
    }

    private fun deleteSelectedItems(selectedItems: Set<SelectionItem>, permanently: Boolean) {
        viewModelScope.launch {
            val videoUris = selectedItems.toVideoUris()
            mediaOperationsService.deleteMedia(
                uris = videoUris,
                permanently = permanently,
            )
        }
    }

    private fun shareSelectedItems(selectedItems: Set<SelectionItem>) {
        viewModelScope.launch {
            val videoUris = selectedItems.toVideoUris()
            mediaOperationsService.shareMedia(uris = videoUris)
        }
    }

    private fun transferSelectedItems(selectedItems: Set<SelectionItem>, mode: TransferMode) {
        transferJob = viewModelScope.launch {
            val activeJob = currentCoroutineContext()[Job]
            val treeUri = systemService.pickFolder() ?: return@launch
            val videoUris = selectedItems.toVideoUris()
            if (videoUris.isEmpty()) return@launch

            stateInternal.update {
                it.copy(
                    transferFlow = TransferFlowState.Processing(
                        mode = mode,
                        progress = TransferProgress(totalFiles = videoUris.size),
                    ),
                )
            }

            mediaOperationsService.transferMedia(
                uris = videoUris,
                folderUri = treeUri,
                mode = mode,
            ).catch { error ->
                if (error is CancellationException) throw error
                showTransferCompleteToast(
                    mode = mode,
                    result = TransferResult(
                        succeeded = 0,
                        failed = videoUris.size,
                    ),
                )
            }.onCompletion {
                if (transferJob === activeJob) {
                    stateInternal.update { it.copy(transferFlow = TransferFlowState.Idle) }
                }
            }.collect { event ->
                when (event) {
                    is TransferEvent.Progress -> stateInternal.update {
                        (it.transferFlow as? TransferFlowState.Processing)?.let { state ->
                            it.copy(transferFlow = state.copy(progress = event.progress))
                        } ?: it
                    }

                    is TransferEvent.Completed -> {
                        stateInternal.update { it.copy(transferFlow = TransferFlowState.Idle) }
                        showTransferCompleteToast(
                            mode = mode,
                            event.result,
                        )
                    }
                }
            }
        }
    }

    private fun showTransferCompleteToast(mode: TransferMode, result: TransferResult) {
        val message = when {
            result.sameFolderSkipped > 0 && result.succeeded == 0 && result.failed == 0 ->
                systemService.getString(R.string.cannot_move_to_same_folder)

            result.failed > 0 -> systemService.getQuantityString(
                pluralsResId = if (mode == TransferMode.MOVE) {
                    R.plurals.move_failed
                } else {
                    R.plurals.copy_failed
                },
                result.failed,
                result.failed,
            )

            result.originalsNotDeleted -> systemService.getQuantityString(
                R.plurals.moved_videos_originals_remain,
                result.succeeded,
                result.succeeded,
            )

            mode == TransferMode.MOVE -> systemService.getQuantityString(
                R.plurals.moved_videos_result,
                result.succeeded,
                result.succeeded,
            )

            else -> systemService.getQuantityString(
                R.plurals.copied_videos_result,
                result.succeeded,
                result.succeeded,
            )
        }
        systemService.showToast(
            text = message,
            Toast.LENGTH_SHORT,
        )
    }

    private fun cancelTransfer() {
        transferJob?.cancel()
        transferJob = null
        stateInternal.update { it.copy(transferFlow = TransferFlowState.Idle) }
    }

    private fun showMediaInfo(video: Video) {
        viewModelScope.launch {
            val mediaInfo = mediaRepository.getMediaInfo(video.uriString)
            if (mediaInfo != null) {
                stateInternal.update { it.copy(mediaInfo = mediaInfo) }
            }
        }
    }

    private fun renameVideo(uri: Uri, to: String) {
        viewModelScope.launch {
            mediaOperationsService.renameMedia(
                uri = uri,
                to = to,
            )
        }
    }

    private fun refresh() {
        viewModelScope.launch {
            stateInternal.update { it.copy(refreshing = true) }
            mediaSynchronizer.refresh()
            stateInternal.update { it.copy(refreshing = false) }
        }
    }

    private fun updateMenu(transform: (ApplicationPreferences) -> ApplicationPreferences) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences { transform(it) }
        }
    }

    private fun requestHideSelectedItems(selectedItems: Set<SelectionItem>) {
        viewModelScope.launch {
            val videoItems = selectedItems.toVideos()
            if (videoItems.isEmpty()) return@launch
            stateInternal.update {
                it.copy(hideFlow = HideFlowState.ConfirmHide(items = videoItems))
            }
        }
    }

    private fun submitHidePin(pin: String) {
        val setup = stateInternal.value.hideFlow as? HideFlowState.SetupPin ?: return
        if (!pin.isValidVaultPin()) return
        val firstPin = pendingVaultPin
        if (firstPin == null) {
            pendingVaultPin = pin
            stateInternal.update { it.copy(hideFlow = setup.copy(isConfirming = true)) }
        } else if (firstPin != pin) {
            stateInternal.update { it.copy(hideFlow = setup.copy(showError = true)) }
        } else {
            pendingVaultPin = null
            stateInternal.update { it.copy(hideFlow = HideFlowState.Processing) }
            viewModelScope.launch {
                hideVideoItems(
                    videos = setup.items,
                    newPin = pin,
                )
            }
        }
    }

    private fun completeBiometricSetup(enabled: Boolean) {
        if (stateInternal.value.hideFlow != HideFlowState.BiometricSetup) return
        viewModelScope.launch {
            vaultPinRepository.setBiometricEnabled(enabled = enabled)
            stateInternal.update { it.copy(hideFlow = HideFlowState.Idle) }
        }
    }

    private fun confirmHidePendingItems() {
        val confirmation = stateInternal.value.hideFlow as? HideFlowState.ConfirmHide ?: return
        viewModelScope.launch {
            val hasPin = vaultPinRepository.hasPinSet()
            if (stateInternal.value.hideFlow !== confirmation) return@launch
            if (hasPin) {
                hideVideoItems(videos = confirmation.items)
            } else {
                pendingVaultPin = null
                val setup = HideFlowState.SetupPin(items = confirmation.items)
                stateInternal.update { it.copy(hideFlow = setup) }
            }
        }
    }

    private suspend fun hideVideoItems(videos: List<Video>, newPin: String? = null) {
        stateInternal.update { it.copy(hideFlow = HideFlowState.Processing) }
        try {
            if (newPin != null) vaultPinRepository.setPin(pin = newPin)
            vaultRepository.hideVideos(videos = videos)
            if (newPin != null) {
                stateInternal.update { it.copy(hideFlow = HideFlowState.BiometricSetup) }
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            systemService.showToast(
                text = systemService.getString(R.string.unknown_error),
                Toast.LENGTH_SHORT,
            )
        } finally {
            stateInternal.update {
                if (it.hideFlow == HideFlowState.Processing) {
                    it.copy(hideFlow = HideFlowState.Idle)
                } else {
                    it
                }
            }
        }
    }

    private suspend fun Set<SelectionItem>.toVideos(
        inTreePlaybackOrder: Boolean = false,
    ): List<Video> {
        val preferences = stateInternal.value.preferences
        return flatMap { selectionItem ->
            when (selectionItem) {
                is SelectionItem.Video -> listOfNotNull(
                    mediaRepository.getVideoByUri(selectionItem.uriString),
                )

                is SelectionItem.Folder -> {
                    if (inTreePlaybackOrder &&
                        preferences.mediaViewMode == MediaViewMode.FOLDER_TREE
                    ) {
                        return@flatMap getFolderTreeMediaUseCase.getPlaybackVideos(
                            folderPath = selectionItem.path,
                        )
                    }
                    val videos = getSortedVideosUseCase(selectionItem.path).first()
                    val filteredVideos = if (preferences.mediaViewMode == MediaViewMode.FOLDERS) {
                        videos.filter { it.parentPath == selectionItem.path }
                    } else {
                        videos
                    }
                    filteredVideos
                }
            }
        }.distinctBy(selector = Video::uriString)
    }

    private suspend fun Set<SelectionItem>.toVideoUris(): List<Uri> = toVideos().map {
        it.uriString.toUri()
    }
}

@Stable
data class MediaPickerUiState(
    val folderName: String?,
    val refreshing: Boolean = false,
    val recentlyPlayedVideo: Video? = null,
    val mediaDataState: DataState<MediaHolder?> = DataState.Loading,
    val preferences: ApplicationPreferences = ApplicationPreferences(),
    val mediaInfo: dev.anilbeesetti.nextplayer.core.model.MediaInfo? = null,
    val hideFlow: HideFlowState = HideFlowState.Idle,
    val transferFlow: TransferFlowState = TransferFlowState.Idle,
    val playlists: List<PlaylistSummary> = emptyList(),
    val addToPlaylistState: AddToPlaylistState = AddToPlaylistState(),
    val folderSelectionLikes: FolderSelectionLikes? = null,
) {
    val recentlyPlayedFolder: Folder?
        get() = recentlyPlayedVideo?.let { video ->
            (mediaDataState as? DataState.Success)?.value?.folders?.findClosestFolder(video.path)
        }
}

@Stable
data class AddToPlaylistState(
    val isVisible: Boolean = false,
    val isSaving: Boolean = false,
    val hasVideos: Boolean = false,
    val errorRes: Int? = null,
    val isEditing: Boolean = false,
    val playlistVideos: List<Video> = emptyList(),
    val initialVideoUris: List<String> = emptyList(),
    val checkedPlaylistIds: Set<Long> = emptySet(),
)

sealed interface TransferFlowState {
    data object Idle : TransferFlowState
    data class Processing(val mode: TransferMode, val progress: TransferProgress) :
        TransferFlowState
}

sealed interface HideFlowState {
    data object Idle : HideFlowState
    data class ConfirmHide(val items: List<Video>) : HideFlowState
    data class SetupPin(
        val items: List<Video>,
        val isConfirming: Boolean = false,
        val showError: Boolean = false,
    ) : HideFlowState
    data object BiometricSetup : HideFlowState

    data object Processing : HideFlowState
}

sealed interface MediaPickerAction {
    data object OnNavigateUpClick : MediaPickerAction
    data class OnPlayVideo(val uri: Uri) : MediaPickerAction
    data class OnFolderClick(val folderPath: String) : MediaPickerAction
    data object OnSettingsClick : MediaPickerAction
    data object OnSearchClick : MediaPickerAction
    data object OnVaultClick : MediaPickerAction
    data object Refresh : MediaPickerAction
    data object Shuffle : MediaPickerAction
    data class RenameVideo(val uri: Uri, val to: String) : MediaPickerAction
    data class UpdateMenu(val transform: (ApplicationPreferences) -> ApplicationPreferences) :
        MediaPickerAction
    data object OnPermissionAccepted : MediaPickerAction
    data class PlaySelectedItems(val selectionItems: Set<SelectionItem>) : MediaPickerAction
    data class DeleteSelectedItems(
        val selectionItems: Set<SelectionItem>,
        val permanently: Boolean = false,
    ) : MediaPickerAction
    data class SetVideosLiked(val uris: Set<String>, val liked: Boolean) : MediaPickerAction
    data class ObserveFolderSelectionLikes(val selection: Set<SelectionItem>) : MediaPickerAction
    data class ShareSelectedItems(val selectionItems: Set<SelectionItem>) : MediaPickerAction
    data class CopySelectedItems(val selectionItems: Set<SelectionItem>) : MediaPickerAction
    data class MoveSelectedItems(val selectionItems: Set<SelectionItem>) : MediaPickerAction
    data object CancelTransfer : MediaPickerAction
    data class ShowMediaInfo(val video: Video) : MediaPickerAction
    data object DismissMediaInfo : MediaPickerAction
    data class RequestHideSelectedItems(val selectionItems: Set<SelectionItem>) : MediaPickerAction
    data class SubmitHidePin(val pin: String) : MediaPickerAction
    data class CompleteBiometricSetup(val enabled: Boolean) : MediaPickerAction
    data object ConfirmHidePendingItems : MediaPickerAction
    data object DismissHideFlow : MediaPickerAction
    data class ShowAddToPlaylist(val selectionItems: Set<SelectionItem>) : MediaPickerAction
    data class SearchPlaylistTargets(val query: String) : MediaPickerAction
    data object OpenPlaylistEditor : MediaPickerAction
    data object ClosePlaylistEditor : MediaPickerAction
    data class TogglePlaylistTarget(val playlistId: Long) : MediaPickerAction
    data object AddSelectionToPlaylists : MediaPickerAction
    data class CreatePlaylistWithSelection(
        val name: String,
        val videoUris: List<String>,
        val artwork: PlaylistArtwork? = null,
    ) : MediaPickerAction
    data object DismissAddToPlaylist : MediaPickerAction
}
