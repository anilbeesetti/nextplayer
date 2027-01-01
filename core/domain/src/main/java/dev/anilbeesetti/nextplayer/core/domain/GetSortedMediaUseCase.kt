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
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.yield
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
        val librarySettings = preferences.map {
            LibrarySettings(
                it.mediaViewMode,
                it.excludeFolders.toSet(),
                it.newVideoThresholdDays,
            )
        }.distinctUntilChanged()
        val clock = librarySettings
            .map { settings ->
                settings.viewMode == MediaViewMode.FOLDER_TREE ||
                    (settings.viewMode == MediaViewMode.FOLDERS && folderPath == null)
            }
            .distinctUntilChanged()
            .flatMapLatest { showFolders ->
                if (showFolders) newVideoClock() else flowOf(System.currentTimeMillis())
            }

        val library = combine(
            mediaRepository.observePickerVideos(folderPath = folderPath),
            librarySettings,
            clock,
        ) { videos, settings, nowMillis ->
            val directVideosOnly = settings.viewMode == MediaViewMode.FOLDERS && folderPath != null
            val included = videos.filter {
                it.parentPath !in settings.excludedFolders &&
                    (!directVideosOnly || it.parentPath == folderPath)
            }
            val media = when {
                settings.viewMode == MediaViewMode.FOLDER_TREE ->
                    getFolderTreeMediaUseCase.buildFolderMedia(
                        folderPath,
                        included,
                        settings.excludedFolders,
                        settings.newVideoThresholdDays,
                        nowMillis,
                    )

                settings.viewMode == MediaViewMode.FOLDERS && folderPath == null ->
                    MediaHolder(
                        videos = emptyList(),
                        folders = summarizeFolders(
                            included,
                            settings.excludedFolders,
                            settings.newVideoThresholdDays,
                            nowMillis,
                        ),
                    )

                else -> MediaHolder(
                    videos = included,
                    folders = emptyList(),
                )
            }

            val lastPlayedAt = included.maxOfOrNull { it.lastPlayedAt?.time ?: Long.MIN_VALUE }
            val recentCandidates = included.filter {
                it.lastPlayedAt?.time?.let { time -> time == lastPlayedAt } == true
            }
            MediaPickerContentSource(
                media,
                recentCandidates,
            )
        }.distinctUntilChanged()

        return library.flatMapLatest { source ->
            var previousMedia: MediaHolder? = null
            preferences.mediaSorts()
                .mapLatest { sort ->
                    // Let mapLatest observe newer requests while the CPU-bound sort runs.
                    yield()
                    // Sorting the previous order gives TimSort an existing run when the
                    // direction flips. Its stable ordering keeps equal items in place.
                    val media = previousMedia?.takeIf { it.sort?.by == sort.by } ?: source.media
                    val videoComparator = sort.videoComparator()
                    val sorted = media.copy(
                        videos = media.videos.sortedCancellable(videoComparator),
                        folders = media.folders.sortedCancellable(sort.folderComparator()),
                        sort = sort,
                    )
                    previousMedia = sorted
                    MediaPickerContent(
                        media = sorted,
                        recentlyPlayedVideo = source.recentCandidates.minWithOrNull(
                            videoComparator,
                        ),
                    )
                }.buffer(0)
        }
            .distinctUntilChanged()
            .flowOn(context = defaultDispatcher)
    }
}

private data class LibrarySettings(
    val viewMode: MediaViewMode,
    val excludedFolders: Set<String>,
    val newVideoThresholdDays: Int,
)

private data class MediaPickerContentSource(
    val media: MediaHolder,
    val recentCandidates: List<Video>,
)

internal suspend fun <T> List<T>.sortedCancellable(comparator: Comparator<T>): List<T> {
    val context = currentCoroutineContext()
    var comparisons = 0
    return sortedWith { first, second ->
        // TimSort has no suspension points. Check cancellation periodically in large lists.
        if (comparisons++ % 256 == 0) context.ensureActive()
        comparator.compare(
            first,
            second,
        )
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
