package dev.anilbeesetti.nextplayer.feature.more.screens.trash

import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import dev.anilbeesetti.nextplayer.core.common.di.DiQualifiers
import dev.anilbeesetti.nextplayer.core.data.repository.MediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.media.services.MediaOperationsService
import dev.anilbeesetti.nextplayer.core.media.services.MediaService
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.model.reversedCompat
import dev.anilbeesetti.nextplayer.core.ui.base.DataState
import dev.anilbeesetti.nextplayer.core.ui.base.MviViewModel
import dev.anilbeesetti.nextplayer.core.ui.base.SavedListSort
import dev.anilbeesetti.nextplayer.feature.videopicker.state.SelectionItem
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.core.annotation.InjectedParam
import org.koin.core.annotation.KoinViewModel
import org.koin.core.annotation.Named

@KoinViewModel
class TrashViewModel(
    private val mediaOperationsService: MediaOperationsService,
    private val mediaService: MediaService,
    mediaRepository: MediaRepository,
    preferencesRepository: PreferencesRepository,
    @InjectedParam internal var output: Output,
    savedStateHandle: SavedStateHandle = SavedStateHandle(),
    @Named(
        DiQualifiers.DEFAULT_DISPATCHER,
    ) defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : MviViewModel<TrashUiState, TrashAction>() {

    data class Output(val navigateUp: () -> Unit, val playVideo: (String) -> Unit)

    private val stateInternal = MutableStateFlow(value = TrashUiState())
    private val listSort = SavedListSort(
        savedStateHandle,
        stateInternal.value.sort,
    )
    override val state: StateFlow<TrashUiState> = stateInternal.asStateFlow()

    init {
        viewModelScope.launch {
            mediaRepository.observeTrashVideos()
                .combine(listSort.changes) { videos, sort -> sort to videos.sortedForTrash(sort) }
                .flowOn(defaultDispatcher)
                .catch { error ->
                    stateInternal.update { it.copy(videos = DataState.Error(value = error)) }
                }
                .collect { (sort, videos) ->
                    stateInternal.update {
                        it.copy(
                            videos = DataState.Success(value = videos),
                            sort = sort,
                        )
                    }
                }
        }
        viewModelScope.launch {
            state.map { it.videos.result.orEmpty().isNotEmpty() }
                .distinctUntilChanged()
                .collectLatest { hasVideos ->
                    while (hasVideos) {
                        stateInternal.update {
                            it.copy(
                                nowSeconds =
                                    System.currentTimeMillis() / 1000,
                            )
                        }
                        delay(60_000)
                    }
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
            is TrashAction.ChangeSort -> listSort.update(action.sort)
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
            val candidates = selectionItems.toUris()
            if (candidates.isEmpty()) return@launch
            val stillTrashed = try {
                withContext(Dispatchers.Default) {
                    val trash = mediaService.fetchTrashedVideoUris().toHashSet()
                    candidates.filter { it in trash }
                }
            } catch (_: SecurityException) {
                return@launch
            } catch (_: IllegalArgumentException) {
                return@launch
            } catch (_: IllegalStateException) {
                return@launch
            }
            if (stillTrashed.isNotEmpty()) {
                mediaOperationsService.deleteMedia(
                    stillTrashed,
                    permanently = true,
                )
            }
        }
    }

    private fun Set<SelectionItem>.toUris(): List<Uri> =
        filterIsInstance<SelectionItem.Video>().map { it.uriString.toUri() }
}

data class TrashUiState(
    val sort: Sort = Sort(
        by = Sort.By.DATE,
        order = Sort.Order.DESCENDING,
    ),
    val videos: DataState<List<Video>> = DataState.Loading,
    val preferences: ApplicationPreferences = ApplicationPreferences(),
    val nowSeconds: Long = System.currentTimeMillis() / 1000,
)

sealed interface TrashAction {
    data class ChangeSort(val sort: Sort) : TrashAction
    data object NavigateUp : TrashAction
    data class PlayVideo(val uri: String) : TrashAction

    data class Restore(val selectionItems: Set<SelectionItem>) : TrashAction
    data class DeletePermanently(val selectionItems: Set<SelectionItem>) : TrashAction
}

internal fun List<Video>.sortedForTrash(sort: Sort): List<Video> {
    if (sort.by != Sort.By.DATE) return sortedWith(sort.videoComparator())
    val byExpiry = compareBy<Video> { it.expiresAtEpochSeconds }
    val byDateDeleted = if (sort.order ==
        Sort.Order.ASCENDING
    ) {
        byExpiry
    } else {
        byExpiry.reversedCompat()
    }
    // MediaStore exposes expiration, which is calculated when a video is moved to Trash.
    return sortedWith(compareBy<Video> { it.expiresAtEpochSeconds == null }.then(byDateDeleted))
}

internal fun Video.trashDaysRemaining(nowSeconds: Long): Int? {
    val expiry = expiresAtEpochSeconds ?: return null
    val totalSeconds = expiry - nowSeconds
    if (totalSeconds <= 0) return 0
    return ((totalSeconds - 1) / 86_400 + 1).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
}
