package dev.anilbeesetti.nextplayer.feature.playlist.screens.detail

import android.content.ContentResolver
import android.net.Uri
import android.widget.Toast
import androidx.core.net.toUri
import androidx.lifecycle.viewModelScope
import dev.anilbeesetti.nextplayer.core.common.di.DiQualifiers
import dev.anilbeesetti.nextplayer.core.common.service.system.SystemService
import dev.anilbeesetti.nextplayer.core.data.playlist.M3UDocumentPermissionManager
import dev.anilbeesetti.nextplayer.core.data.playlist.M3UParser
import dev.anilbeesetti.nextplayer.core.data.repository.PlaylistRepository
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.domain.GetSortedVideosUseCase
import dev.anilbeesetti.nextplayer.core.domain.ObservePlaylistUseCase
import dev.anilbeesetti.nextplayer.core.model.M3UPlaylist
import dev.anilbeesetti.nextplayer.core.model.Playlist
import dev.anilbeesetti.nextplayer.core.model.PlaylistArtwork
import dev.anilbeesetti.nextplayer.core.model.PlaylistItem
import dev.anilbeesetti.nextplayer.core.model.PlaylistType
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.base.ActionState
import dev.anilbeesetti.nextplayer.core.ui.base.DataState
import dev.anilbeesetti.nextplayer.core.ui.base.MviViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.core.annotation.InjectedParam
import org.koin.core.annotation.KoinViewModel
import org.koin.core.annotation.Named

@KoinViewModel
class PlaylistDetailViewModel(
    observePlaylist: ObservePlaylistUseCase,
    private val playlistRepository: PlaylistRepository,
    private val preferencesRepository: PreferencesRepository,
    private val m3uParser: M3UParser,
    private val documentPermissionManager: M3UDocumentPermissionManager,
    private val systemService: SystemService,
    getSortedVideos: GetSortedVideosUseCase,
    @Named(DiQualifiers.DEFAULT_DISPATCHER) private val defaultDispatcher: CoroutineDispatcher,
    @InjectedParam private val input: Input,
    @InjectedParam internal var output: Output,
) : MviViewModel<PlaylistDetailUiState, PlaylistDetailUiAction>() {

    data class Input(val playlistId: Long)

    data class Output(
        val navigateUp: () -> Unit,
        val playPlaylist: (
            playlistId: Long,
            startUri: Uri,
            itemId: Long,
            shuffled: Boolean,
        ) -> Unit,
    )

    private val stateInternal = MutableStateFlow(value = PlaylistDetailUiState())

    @OptIn(ExperimentalCoroutinesApi::class)
    override val state: StateFlow<PlaylistDetailUiState> = stateInternal
        .runningFold(PlaylistDetailUiState()) { previous, current ->
            current.withPresentation(previous)
        }
        .flowOn(defaultDispatcher)
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            PlaylistDetailUiState(),
        )

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val videosToAdd = stateInternal
        .map { it.isAddingVideos }
        .distinctUntilChanged()
        .flatMapLatest { adding ->
            if (adding) {
                val existingUris = stateInternal
                    .map { it.playlistDataState }
                    .distinctUntilChanged()
                    .map { data -> data.result?.items.orEmpty().mapTo(hashSetOf()) { it.uri } }
                getSortedVideos().combine(existingUris) { videos, existing ->
                    videos.filterNot { it.uriString in existing }
                }.flowOn(defaultDispatcher).catch {
                    showToast(systemService.getString(R.string.playlist_videos_load_failed))
                    emit(emptyList())
                }
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(),
            emptyList(),
        )

    private var refreshJob: Job? = null

    init {
        viewModelScope.launch {
            val playlistSort = preferencesRepository.storedApplicationPreferences
                .map { it.playlistItemSorts[input.playlistId] ?: Sort.DEFAULT_PLAYLIST_ORDER }
                .distinctUntilChanged()
            val playlists = observePlaylist(input.playlistId)
            val sortedPlaylist = playlists.combine(playlistSort) { playlist, sort ->
                Triple(
                    playlist,
                    sort,
                    playlist?.sortedItems(sort).orEmpty(),
                )
            }.flowOn(defaultDispatcher)
            sortedPlaylist.collect { (playlist, sort, items) ->
                stateInternal.update { currentState ->
                    val pendingRemovals = currentState.pendingRemovalUris
                    currentState.copy(
                        playlistDataState = DataState.Success(value = playlist),
                        sort = sort,
                        sortedItems = items,
                        isRemoving = currentState.isRemoving &&
                            playlist?.type == PlaylistType.LOCAL,
                        pendingRemovalUris = if (pendingRemovals.isEmpty()) {
                            pendingRemovals
                        } else {
                            playlist?.items.orEmpty().mapNotNullTo(mutableSetOf()) {
                                it.uri.takeIf(pendingRemovals::contains)
                            }
                        },
                        isReordering = currentState.isReordering &&
                            playlist?.type == PlaylistType.LOCAL &&
                            playlist.items.size > 1,
                    )
                }
            }
        }
    }

    override fun onAction(action: PlaylistDetailUiAction) {
        when (action) {
            is PlaylistDetailUiAction.OnNavigateUpClick -> output.navigateUp()

            is PlaylistDetailUiAction.OnSearchClick -> stateInternal.update {
                it.copy(
                    isSearching = true,
                    isReordering = false,
                )
            }

            is PlaylistDetailUiAction.OnSearchQueryChange -> stateInternal.update {
                it.copy(searchQuery = action.query)
            }

            is PlaylistDetailUiAction.OnCloseSearchClick -> stateInternal.update {
                it.copy(
                    isSearching = false,
                    searchQuery = "",
                )
            }

            is PlaylistDetailUiAction.OnReorderClick -> {
                if (currentPlaylist()?.type == PlaylistType.LOCAL) {
                    stateInternal.update {
                        it.copy(
                            isReordering = true,
                            isSearching = false,
                            searchQuery = "",
                        )
                    }
                }
            }

            is PlaylistDetailUiAction.OnFinishReorderingClick -> stateInternal.update {
                it.copy(isReordering = false)
            }

            is PlaylistDetailUiAction.ChangeSort -> updatePlaylist(
                block = { saveSort(action.sort) },
            )

            is PlaylistDetailUiAction.OnPlay -> play(
                startUri = action.startUri,
                itemId = action.itemId,
            )

            PlaylistDetailUiAction.Shuffle -> currentPlaylist()?.items?.randomOrNull()?.let {
                play(
                    startUri = it.uri.toUri(),
                    itemId = it.id,
                    shuffled = true,
                )
            }

            PlaylistDetailUiAction.ShowAddVideos -> {
                if (currentPlaylist()?.type == PlaylistType.LOCAL) {
                    stateInternal.update {
                        it.copy(
                            isAddingVideos = true,
                            updateActionState = ActionState.Idle,
                        )
                    }
                }
            }

            PlaylistDetailUiAction.HideAddVideos -> {
                if (!stateInternal.value.updateActionState.isRunning) {
                    stateInternal.update { it.copy(isAddingVideos = false) }
                }
            }

            is PlaylistDetailUiAction.AddVideos -> addVideos(action.uris)

            is PlaylistDetailUiAction.Refresh -> refreshM3U()

            is PlaylistDetailUiAction.ShowManagementDialog -> {
                if (!stateInternal.value.updateActionState.isRunning) {
                    stateInternal.update {
                        it.copy(
                            managementDialog = action.dialog,
                            updateActionState = ActionState.Idle,
                        )
                    }
                }
            }

            PlaylistDetailUiAction.DismissManagementDialog -> {
                if (!stateInternal.value.updateActionState.isRunning) closeManagementDialog()
            }

            is PlaylistDetailUiAction.EditPlaylist -> updatePlaylist(
                errorMessageRes = R.string.playlist_save_failed,
                block = {
                    playlistRepository.updateDetails(
                        input.playlistId,
                        name = action.name,
                        artwork = action.artwork,
                    )
                },
                onSuccess = ::closeManagementDialog,
            )

            PlaylistDetailUiAction.DeletePlaylist -> deletePlaylist()

            PlaylistDetailUiAction.EnterRemoveMode -> {
                if (currentPlaylist()?.type == PlaylistType.LOCAL &&
                    !stateInternal.value.updateActionState.isRunning
                ) {
                    stateInternal.update { it.copy(isRemoving = true) }
                }
            }

            is PlaylistDetailUiAction.StageVideoRemoval -> stageVideoRemoval(action.videoUri)

            PlaylistDetailUiAction.SaveVideoRemovals -> saveVideoRemovals()

            PlaylistDetailUiAction.DiscardVideoRemovals -> {
                if (!stateInternal.value.updateActionState.isRunning) {
                    stateInternal.update {
                        it.copy(
                            isRemoving = false,
                            pendingRemovalUris = emptySet(),
                        )
                    }
                }
            }

            is PlaylistDetailUiAction.ReplaceOrder -> replaceOrder(action.orderedUris)
        }
    }

    private fun addVideos(selectedUris: List<String>) {
        if (currentPlaylist()?.type != PlaylistType.LOCAL || selectedUris.isEmpty()) return
        updatePlaylist(
            block = {
                val availableVideos = videosToAdd.value
                val orderedUris = withContext(defaultDispatcher) {
                    val selected = selectedUris.toHashSet()
                    availableVideos.mapNotNull { video ->
                        video.uriString.takeIf(selected::contains)
                    }
                }
                if (orderedUris.isNotEmpty()) {
                    playlistRepository.addVideos(
                        playlistId = input.playlistId,
                        videoUris = orderedUris,
                    )
                }
            },
        )
    }

    private fun play(startUri: Uri, itemId: Long, shuffled: Boolean = false) {
        markVideoPlayed(itemId)
        output.playPlaylist(
            input.playlistId,
            startUri,
            itemId,
            shuffled,
        )
    }

    private fun closeManagementDialog() {
        stateInternal.update { it.copy(managementDialog = null) }
    }

    private fun deletePlaylist() {
        val playlist = currentPlaylist() ?: return
        updatePlaylist(
            errorMessageRes = R.string.playlist_delete_failed,
            block = {
                val source = playlist.source
                if (playlist.type == PlaylistType.M3U_FILE && source != null) {
                    documentPermissionManager.delete(source.toUri()) {
                        playlistRepository.delete(input.playlistId)
                        try {
                            playlistRepository.countFilePlaylistsBySource(source) == 0
                        } catch (cancellation: CancellationException) {
                            throw cancellation
                        } catch (_: Exception) {
                            // The playlist was deleted even if the grant could not be released.
                            false
                        }
                    }
                } else {
                    playlistRepository.delete(input.playlistId)
                }
            },
            onSuccess = {
                closeManagementDialog()
                output.navigateUp()
            },
        )
    }

    private fun refreshM3U() {
        val playlist = currentPlaylist() ?: return
        if (playlist.type == PlaylistType.LOCAL || refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            stateInternal.update { it.copy(isRefreshing = true) }
            try {
                val parsed = parseLinkedSource(playlist = playlist).getOrThrow()
                playlistRepository.replaceM3UItems(
                    input.playlistId,
                    parsed.items,
                )
                showToast(systemService.getString(R.string.playlist_refresh_succeeded))
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Throwable) {
                showToast(
                    message = error.message?.takeIf(predicate = String::isNotBlank)
                        ?: systemService.getString(R.string.playlist_refresh_failed),
                )
            } finally {
                stateInternal.update { it.copy(isRefreshing = false) }
            }
        }
    }

    private suspend fun parseLinkedSource(playlist: Playlist): Result<M3UPlaylist> {
        val source = playlist.source
            ?: return Result.failure(
                exception = IllegalStateException("Linked playlist source is missing"),
            )
        return when (playlist.type) {
            PlaylistType.M3U_URL -> m3uParser.parseUrl(url = source)

            PlaylistType.M3U_FILE -> m3uParser.parseUri(source.toUri())

            PlaylistType.LOCAL -> Result.failure(
                exception = IllegalStateException("Local playlists do not have a linked source"),
            )
        }
    }

    private fun stageVideoRemoval(videoUri: String) {
        val playlist = currentPlaylist() ?: return
        if (stateInternal.value.updateActionState.isRunning ||
            playlist.type != PlaylistType.LOCAL ||
            playlist.items.none { it.uri == videoUri }
        ) {
            return
        }
        stateInternal.update {
            it.copy(
                isRemoving = true,
                isSearching = false,
                searchQuery = "",
                pendingRemovalUris = it.pendingRemovalUris + videoUri,
            )
        }
    }

    private fun saveVideoRemovals() {
        val state = stateInternal.value
        if (!state.isRemoving || state.updateActionState.isRunning) return
        val videoUris = state.pendingRemovalUris
        if (videoUris.isEmpty()) {
            stateInternal.update { it.copy(isRemoving = false) }
            return
        }
        updatePlaylist(
            block = {
                playlistRepository.removeVideos(
                    input.playlistId,
                    videoUris,
                )
            },
            onSuccess = {
                // Keep staged rows hidden until the playlist observer publishes their removal.
                stateInternal.update { it.copy(isRemoving = false) }
            },
        )
    }

    private fun replaceOrder(orderedUris: List<String>) {
        updatePlaylist(
            block = {
                playlistRepository.replaceOrder(
                    input.playlistId,
                    orderedUris = orderedUris,
                )
                saveSort(stateInternal.value.sort.copy(by = Sort.By.DEFAULT))
            },
        )
    }

    private suspend fun saveSort(sort: Sort) {
        preferencesRepository.updateApplicationPreferences {
            it.copy(playlistItemSorts = it.playlistItemSorts + (input.playlistId to sort))
        }
    }

    private fun markVideoPlayed(itemId: Long) {
        viewModelScope.launch {
            try {
                playlistRepository.markVideoPlayed(
                    input.playlistId,
                    itemId = itemId,
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                // Playback should still start if saving the resume item fails.
            }
        }
    }

    private fun updatePlaylist(
        block: suspend () -> Unit,
        onSuccess: () -> Unit = {},
        errorMessageRes: Int = R.string.playlist_update_failed,
    ) {
        if (stateInternal.value.updateActionState.isRunning) return
        stateInternal.update { it.copy(updateActionState = ActionState.Running) }
        viewModelScope.launch {
            try {
                block()
                onSuccess()
                stateInternal.update { it.copy(updateActionState = ActionState.Success) }
            } catch (cancellation: CancellationException) {
                stateInternal.update { it.copy(updateActionState = ActionState.Idle) }
                throw cancellation
            } catch (error: Throwable) {
                val message = systemService.getString(errorMessageRes)
                stateInternal.update {
                    it.copy(
                        updateActionState = ActionState.Failed(
                            value = Error(
                                message,
                                error,
                            ),
                        ),
                    )
                }
                showToast(message = message)
            }
        }
    }

    private fun currentPlaylist(): Playlist? =
        (stateInternal.value.playlistDataState as? DataState.Success)?.value

    private fun showToast(message: String) {
        systemService.showToast(
            text = message,
            Toast.LENGTH_SHORT,
        )
    }
}

data class PlaylistDetailUiState(
    val playlistDataState: DataState<Playlist?> = DataState.Loading,
    val updateActionState: ActionState = ActionState.Idle,
    val isRefreshing: Boolean = false,
    val isSearching: Boolean = false,
    val isAddingVideos: Boolean = false,
    val searchQuery: String = "",
    val isReordering: Boolean = false,
    val isRemoving: Boolean = false,
    val pendingRemovalUris: Set<String> = emptySet(),
    val managementDialog: PlaylistManagementDialog? = null,
    val sort: Sort = Sort.DEFAULT_PLAYLIST_ORDER,
    val sortedItems: List<PlaylistItem>? = null,
    val coverUris: List<String> = emptyList(),
    val totalDuration: Long = 0L,
    val playbackStart: PlaylistItem? = null,
    val hasRemainingItems: Boolean = false,
    val visibleItems: List<PlaylistItem> = emptyList(),
)

internal fun PlaylistDetailUiState.withPresentation(
    previous: PlaylistDetailUiState? = null,
): PlaylistDetailUiState {
    val playlist = playlistDataState.result
    val items = playlist?.items.orEmpty()
    val samePlaylist = previous != null && playlist === previous.playlistDataState.result
    val sorted = sortedItems ?: items
    val sameOrdering = samePlaylist && sortedItems === previous.sortedItems
    val sameRemoval = sameOrdering && pendingRemovalUris == previous.pendingRemovalUris
    val (hasRemaining, visible) =
        if (sameRemoval && searchQuery == previous.searchQuery) {
            previous.hasRemainingItems to previous.visibleItems
        } else {
            val remaining = if (pendingRemovalUris.isEmpty()) {
                sorted
            } else {
                sorted.filterNot { it.uri in pendingRemovalUris }
            }
            val query = searchQuery.trim()
            val matching = if (query.isEmpty()) {
                remaining
            } else {
                remaining.filter {
                    it.displayTitle.contains(
                        other = query,
                        ignoreCase = true,
                    ) ||
                        it.supportingText.contains(
                            other = query,
                            ignoreCase = true,
                        )
                }
            }
            remaining.isNotEmpty() to matching
        }
    return copy(
        coverUris = if (samePlaylist) {
            previous.coverUris
        } else {
            items.asSequence()
                .mapNotNull { item ->
                    item.tvgLogo ?: item.uri.takeIf {
                        val scheme = it.toUri().normalizeScheme().scheme
                        scheme == ContentResolver.SCHEME_CONTENT ||
                            scheme == ContentResolver.SCHEME_FILE
                    }
                }.take(4).toList()
        },
        totalDuration = if (samePlaylist) {
            previous.totalDuration
        } else {
            items.sumOf {
                it.video?.duration?.coerceAtLeast(0) ?: (it.duration.coerceAtLeast(0) * 1000L)
            }
        },
        playbackStart = if (sameOrdering) {
            previous.playbackStart
        } else {
            playlist?.lastPlayedItem ?: sorted.firstOrNull()
        },
        hasRemainingItems = hasRemaining,
        visibleItems = visible,
    )
}

enum class PlaylistManagementDialog { Edit, Delete }

sealed interface PlaylistDetailUiAction {
    data object OnNavigateUpClick : PlaylistDetailUiAction
    data object OnSearchClick : PlaylistDetailUiAction
    data class OnSearchQueryChange(val query: String) : PlaylistDetailUiAction
    data object OnCloseSearchClick : PlaylistDetailUiAction
    data object OnReorderClick : PlaylistDetailUiAction
    data object OnFinishReorderingClick : PlaylistDetailUiAction
    data class ChangeSort(val sort: Sort) : PlaylistDetailUiAction
    data class OnPlay(val startUri: Uri, val itemId: Long) : PlaylistDetailUiAction
    data object Shuffle : PlaylistDetailUiAction
    data object ShowAddVideos : PlaylistDetailUiAction
    data object HideAddVideos : PlaylistDetailUiAction
    data class AddVideos(val uris: List<String>) : PlaylistDetailUiAction
    data object Refresh : PlaylistDetailUiAction
    data class ShowManagementDialog(val dialog: PlaylistManagementDialog) : PlaylistDetailUiAction
    data object DismissManagementDialog : PlaylistDetailUiAction
    data class EditPlaylist(val name: String, val artwork: PlaylistArtwork?) :
        PlaylistDetailUiAction
    data object DeletePlaylist : PlaylistDetailUiAction
    data object EnterRemoveMode : PlaylistDetailUiAction
    data class StageVideoRemoval(val videoUri: String) : PlaylistDetailUiAction
    data object SaveVideoRemovals : PlaylistDetailUiAction
    data object DiscardVideoRemovals : PlaylistDetailUiAction
    data class ReplaceOrder(val orderedUris: List<String>) : PlaylistDetailUiAction
}
