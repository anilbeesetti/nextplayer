package dev.anilbeesetti.nextplayer.core.domain

import dev.anilbeesetti.nextplayer.core.common.di.DiQualifiers
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.model.Folder
import dev.anilbeesetti.nextplayer.core.model.MediaViewMode
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.model.Video
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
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
        preferencesRepository.applicationPreferences.flatMapLatest { preferences ->
            val sort = Sort(
                preferences.sortBy,
                preferences.sortOrder,
            )
            val preferencesSnapshot = flowOf(preferences)
            val media = when (preferences.mediaViewMode) {
                MediaViewMode.FOLDER_TREE -> {
                    getFolderTreeMediaUseCase(
                        folderPath,
                        preferencesSnapshot,
                    )
                }

                MediaViewMode.FOLDERS -> {
                    if (folderPath == null) {
                        // At root: show all folders as a flat list
                        getSortedFoldersUseCase(preferences = preferencesSnapshot).map { folders ->
                            MediaHolder(
                                videos = emptyList(),
                                folders = folders,
                            )
                        }
                    } else {
                        getSortedVideosUseCase(
                            folderPath,
                            preferencesSnapshot,
                        ).map { videos ->
                            val directVideos = videos.filter { it.parentPath == folderPath }
                            MediaHolder(
                                videos = directVideos,
                                folders = emptyList(),
                            )
                        }
                    }
                }

                MediaViewMode.VIDEOS -> {
                    getSortedVideosUseCase(
                        folderPath,
                        preferencesSnapshot,
                    ).map { videos ->
                        MediaHolder(
                            videos = videos,
                            folders = emptyList(),
                        )
                    }
                }
            }
            media.map { it.copy(sort = sort) }
        }.flowOn(context = defaultDispatcher)
}

/**
 * Container for media items (videos and folders) to be displayed in the UI.
 *
 * @property videos List of video items to display.
 * @property folders List of folder items to display.
 * @property sort The sort used for these items, when supplied by the media picker use case.
 */
data class MediaHolder(val videos: List<Video>, val folders: List<Folder>, val sort: Sort? = null)
