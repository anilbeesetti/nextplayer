package dev.anilbeesetti.nextplayer.core.domain

import dev.anilbeesetti.nextplayer.core.common.di.DiQualifiers
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.model.MediaViewMode
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.model.recentPlayed
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import org.koin.core.annotation.Factory
import org.koin.core.annotation.Named

/**
 * Use case for retrieving the most recently played video.
 *
 * Returns the video with the most recent play timestamp, optionally
 * filtered to a specific folder path based on the current view mode.
 */
@Factory
class GetRecentlyPlayedVideoUseCase(
    private val getSortedVideosUseCase: GetSortedVideosUseCase,
    private val preferencesRepository: PreferencesRepository,
    @Named(DiQualifiers.DEFAULT_DISPATCHER) private val defaultDispatcher: CoroutineDispatcher,
) {

    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(folderPath: String? = null): Flow<Video?> =
        preferencesRepository.applicationPreferences
            .map { it.mediaViewMode }
            .distinctUntilChanged()
            .flatMapLatest { mode ->
                // null folderPath scans all storage volumes.
                getSortedVideosUseCase.observeVideos(folderPath).map { videos ->
                    val visibleVideos = if (folderPath != null && mode == MediaViewMode.FOLDERS) {
                        videos.filter { it.parentPath == folderPath }
                    } else {
                        videos
                    }
                    visibleVideos.recentPlayed()
                }
            }.flowOn(context = defaultDispatcher)
}
