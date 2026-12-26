package dev.anilbeesetti.nextplayer.core.domain

import dev.anilbeesetti.nextplayer.core.common.di.DiQualifiers
import dev.anilbeesetti.nextplayer.core.data.repository.MediaRepository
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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import org.koin.core.annotation.Factory
import org.koin.core.annotation.Named

@Factory
class GetSortedMediaUseCase(
    private val mediaRepository: MediaRepository,
    private val getFolderTreeMediaUseCase: GetFolderTreeMediaUseCase,
    private val preferencesRepository: PreferencesRepository,
    @Named(DiQualifiers.DEFAULT_DISPATCHER) private val defaultDispatcher: CoroutineDispatcher,
) {

    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(folderPath: String? = null): Flow<MediaPickerContent> {
        val preferences = preferencesRepository.applicationPreferences
            .distinctUntilChanged { previous, next ->
                previous.mediaViewMode == next.mediaViewMode &&
                    previous.excludeFolders == next.excludeFolders &&
                    previous.newVideoThresholdDays == next.newVideoThresholdDays &&
                    previous.sortBy == next.sortBy &&
                    previous.sortOrder == next.sortOrder
            }
        val clock = preferences
            .map { settings ->
                settings.mediaViewMode == MediaViewMode.FOLDER_TREE ||
                    (settings.mediaViewMode == MediaViewMode.FOLDERS && folderPath == null)
            }
            .distinctUntilChanged()
            .flatMapLatest { showFolders ->
                if (showFolders) newVideoClock() else flowOf(System.currentTimeMillis())
            }

        return combine(
            mediaRepository.observePickerVideos(folderPath = folderPath),
            preferences,
            clock,
        ) { videos, settings, nowMillis ->
            val directVideosOnly =
                settings.mediaViewMode == MediaViewMode.FOLDERS && folderPath != null
            val included = videos.filter {
                it.parentPath !in settings.excludeFolders &&
                    (!directVideosOnly || it.parentPath == folderPath)
            }
            val sort = Sort(
                by = settings.sortBy,
                order = settings.sortOrder,
            )
            val videoComparator = sort.videoComparator()
            val media = when {
                settings.mediaViewMode == MediaViewMode.FOLDER_TREE ->
                    getFolderTreeMediaUseCase.mediaForFolder(
                        folderPath,
                        included,
                        settings,
                        nowMillis,
                    )

                settings.mediaViewMode == MediaViewMode.FOLDERS && folderPath == null ->
                    MediaHolder(
                        videos = emptyList(),
                        folders = sortedFolders(
                            included,
                            settings,
                            nowMillis,
                        ),
                    )

                else -> MediaHolder(
                    videos = included.sortedWith(videoComparator),
                    folders = emptyList(),
                )
            }

            val recentlyPlayedVideo = included.asSequence()
                .filter { it.lastPlayedAt != null }
                .minWithOrNull(compareByDescending<Video> { it.lastPlayedAt }.then(videoComparator))
            MediaPickerContent(
                media.copy(sort = sort),
                recentlyPlayedVideo,
            )
        }.distinctUntilChanged().flowOn(context = defaultDispatcher)
    }
}

data class MediaPickerContent(val media: MediaHolder, val recentlyPlayedVideo: Video?)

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
