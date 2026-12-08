package dev.anilbeesetti.nextplayer.feature.more.screens.liked

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.anilbeesetti.nextplayer.core.common.di.DiQualifiers
import dev.anilbeesetti.nextplayer.core.data.repository.MediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.model.reversedCompat
import dev.anilbeesetti.nextplayer.core.ui.base.DataState
import dev.anilbeesetti.nextplayer.core.ui.base.SavedListSort
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.core.annotation.KoinViewModel
import org.koin.core.annotation.Named

@KoinViewModel
internal class LikedViewModel(
    mediaRepository: MediaRepository,
    preferencesRepository: PreferencesRepository,
    savedStateHandle: SavedStateHandle,
    @Named(DiQualifiers.DEFAULT_DISPATCHER) private val defaultDispatcher: CoroutineDispatcher,
) : ViewModel() {
    private val initialState = LikedUiState()
    private val listSort = SavedListSort(
        savedStateHandle,
        initialState.sort,
    )
    private val excludedFolders = preferencesRepository.applicationPreferences
        .map { it.excludeFolders }
        .distinctUntilChanged()

    val state = combine(
        mediaRepository.observeLikedVideos(),
        excludedFolders,
        listSort.changes,
    ) { videos, excluded, sort ->
        val excludedPaths = excluded.toHashSet()
        LikedUiState(
            data = DataState.Success(
                videos.filterNot { it.parentPath in excludedPaths }
                    .sortedWith(sort.likedVideoComparator()),
            ),
            sort = sort,
        )
    }
        .flowOn(defaultDispatcher)
        .catch { emit(initialState.copy(data = DataState.Error(it))) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = initialState,
        )

    fun changeSort(sort: Sort) = listSort.update(sort)

    fun play(uri: String?, onPlayVideos: (List<String>, String?) -> Unit) {
        val videos = state.value.data.result.orEmpty()
        viewModelScope.launch {
            val queue = withContext(defaultDispatcher) {
                val uris = videos.map(Video::uriString)
                if (uri == null) uris.shuffled() else uris
            }
            if (queue.isNotEmpty()) {
                onPlayVideos(
                    queue,
                    uri,
                )
            }
        }
    }
}

internal data class LikedUiState(
    val data: DataState<List<Video>> = DataState.Loading,
    val sort: Sort = Sort(
        by = Sort.By.DATE,
        order = Sort.Order.DESCENDING,
    ),
)

internal fun Sort.likedVideoComparator(): Comparator<Video> {
    if (by != Sort.By.DATE) return videoComparator()
    val comparator = compareBy<Video> { it.likedAt }.thenBy { it.uriString }
    return if (order == Sort.Order.DESCENDING) comparator.reversedCompat() else comparator
}
