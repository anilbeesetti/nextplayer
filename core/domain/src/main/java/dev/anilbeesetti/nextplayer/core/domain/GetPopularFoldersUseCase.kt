package dev.anilbeesetti.nextplayer.core.domain

import dev.anilbeesetti.nextplayer.core.common.di.DiQualifiers
import dev.anilbeesetti.nextplayer.core.model.Folder
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import org.koin.core.annotation.Factory
import org.koin.core.annotation.Named

/**
 * Use case for retrieving the most popular folders based on video play history.
 *
 * Folders are ranked by:
 * 1. Number of videos played in the folder
 * 2. Most recent play time of any video in the folder
 * 3. Total video count in the folder
 */
@Factory
class GetPopularFoldersUseCase(
    private val getSortedFoldersUseCase: GetSortedFoldersUseCase,
    private val getSortedVideosUseCase: GetSortedVideosUseCase,
    @Named(DiQualifiers.DEFAULT_DISPATCHER) private val defaultDispatcher: CoroutineDispatcher,
) {

    operator fun invoke(limit: Int = 5): Flow<List<Folder>> = combine(
        flow = getSortedFoldersUseCase(),
        flow2 = getSortedVideosUseCase(),
    ) { folders, videos ->
        val playHistory = videos.groupBy { it.parentPath }.mapValues { (_, folderVideos) ->
            FolderPlayHistory(
                playedCount = folderVideos.count { it.lastPlayedAt != null },
                latestPlayTime = folderVideos.maxOf { it.lastPlayedAt?.time ?: 0L },
            )
        }
        folders.sortedWith(
            compareByDescending<Folder> { folder ->
                playHistory[folder.path]?.playedCount ?: 0
            }.thenByDescending { folder ->
                playHistory[folder.path]?.latestPlayTime ?: 0L
            }.thenByDescending { folder -> folder.videosCount },
        ).take(n = limit)
    }.flowOn(context = defaultDispatcher)

    private data class FolderPlayHistory(val playedCount: Int, val latestPlayTime: Long)
}
