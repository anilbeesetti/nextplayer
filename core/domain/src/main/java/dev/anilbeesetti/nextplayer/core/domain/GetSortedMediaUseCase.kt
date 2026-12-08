package dev.anilbeesetti.nextplayer.core.domain

import dev.anilbeesetti.nextplayer.core.common.di.DiQualifiers
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.Folder
import dev.anilbeesetti.nextplayer.core.model.MediaViewMode
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.model.Video
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import org.koin.core.annotation.Factory
import org.koin.core.annotation.Named

/**
 * Use case for retrieving sorted media (videos and folders) based on the current view mode.
 *
 * This is the main entry point for the media picker UI. It delegates to specialized use cases
 * based on the user's selected [MediaViewMode]:
 * - [MediaViewMode.FOLDER_TREE]: Uses [GetFolderTreeMediaUseCase] for hierarchical folder view
 * - [MediaViewMode.FOLDERS]: Shows flat list of folders, or videos when inside a folder
 * - [MediaViewMode.VIDEOS]: Shows flat list of all videos
 */
@Factory
class GetSortedMediaUseCase(
    private val getSortedVideosUseCase: GetSortedVideosUseCase,
    private val getSortedFoldersUseCase: GetSortedFoldersUseCase,
    private val getFolderTreeMediaUseCase: GetFolderTreeMediaUseCase,
    private val preferencesRepository: PreferencesRepository,
    @Named(DiQualifiers.DEFAULT_DISPATCHER) private val defaultDispatcher: CoroutineDispatcher,
) {

    /**
     * Retrieves sorted media based on the current view mode and folder path.
     *
     * @param folderPath The folder path to display. When null, shows root-level content
     *                   based on the view mode.
     * @return A flow emitting [MediaHolder] with videos and folders appropriate for the view mode.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(folderPath: String? = null): Flow<MediaHolder?> =
        preferencesRepository.applicationPreferences
            .map { it.mediaViewMode }
            .distinctUntilChanged()
            .flatMapLatest { mode ->
                when {
                    mode == MediaViewMode.FOLDER_TREE -> {
                        getFolderTreeMediaUseCase.observeMedia(folderPath)
                    }

                    mode == MediaViewMode.FOLDERS && folderPath == null -> {
                        getSortedFoldersUseCase.observeFolders(folderPath).map { folders ->
                            MediaHolder(
                                videos = emptyList(),
                                folders = folders,
                            )
                        }
                    }

                    else -> {
                        getSortedVideosUseCase.observeVideos(folderPath).map { videos ->
                            val visibleVideos = if (mode == MediaViewMode.FOLDERS) {
                                videos.filter { it.parentPath == folderPath }
                            } else {
                                videos
                            }
                            MediaHolder(
                                videos = visibleVideos,
                                folders = emptyList(),
                            )
                        }
                    }
                }
            }
            .sortMedia(preferencesRepository.applicationPreferences.mediaSorts())
            .flowOn(context = defaultDispatcher)
}

/**
 * Container for media items (videos and folders) to be displayed in the UI.
 *
 * @property videos List of video items to display.
 * @property folders List of folder items to display.
 * @property sort The sort used for these items, when supplied by the media picker use case.
 */
data class MediaHolder(val videos: List<Video>, val folders: List<Folder>, val sort: Sort? = null)

internal fun Flow<ApplicationPreferences>.mediaSorts(): Flow<Sort> = map {
    Sort(
        by = it.sortBy,
        order = it.sortOrder,
    )
}.distinctUntilChanged()

internal fun Flow<MediaHolder>.sortMedia(sorts: Flow<Sort>): Flow<MediaHolder> =
    combine(sorts) { media, sort ->
        MediaHolder(
            videos = media.videos.sortedWith(sort.videoComparator()),
            folders = media.folders.sortedWith(sort.folderComparator()),
            sort = sort,
        )
    }
