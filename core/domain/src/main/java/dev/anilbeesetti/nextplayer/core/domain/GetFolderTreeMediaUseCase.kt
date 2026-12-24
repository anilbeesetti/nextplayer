package dev.anilbeesetti.nextplayer.core.domain

import dev.anilbeesetti.nextplayer.core.common.di.DiQualifiers
import dev.anilbeesetti.nextplayer.core.common.extensions.prettyName
import dev.anilbeesetti.nextplayer.core.data.repository.MediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.Folder
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.model.isNew
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Factory
import org.koin.core.annotation.Named

/**
 * Produces the hierarchical (tree) view of media for a folder.
 *
 * Each level shows the videos directly inside the current folder plus a [Folder] for every
 * immediate subfolder that contains videos. The top level (folderPath == null) spans all storage
 * volumes: when more than one volume holds videos each volume is shown as a folder ("Internal
 * Storage", a USB drive, …); with a single volume its contents are shown directly.
 */
@Factory
class GetFolderTreeMediaUseCase(
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    @Named(DiQualifiers.DEFAULT_DISPATCHER) private val defaultDispatcher: CoroutineDispatcher,
) {

    operator fun invoke(folderPath: String? = null): Flow<MediaHolder> = combine(
        mediaRepository.observeVideos(folderPath = folderPath),
        preferencesRepository.applicationPreferences,
        flow3 = newVideoClock(),
    ) { videos, preferences, nowMillis ->
        val included = videos.filterNot { it.parentPath in preferences.excludeFolders }
        mediaForFolder(
            folderPath,
            included,
            preferences,
            nowMillis,
        )
    }.flowOn(context = defaultDispatcher)

    internal fun mediaForFolder(
        folderPath: String?,
        includedVideos: List<Video>,
        preferences: ApplicationPreferences,
        nowMillis: Long,
    ): MediaHolder {
        val sort = Sort(
            by = preferences.sortBy,
            order = preferences.sortOrder,
        )
        val thresholdDays = preferences.newVideoThresholdDays

        return if (folderPath != null) {
            mediaUnder(
                root = folderPath,
                videos = includedVideos,
                preferences.excludeFolders,
                sort = sort,
                thresholdDays = thresholdDays,
                nowMillis = nowMillis,
            )
        } else {
            topLevelMedia(
                videos = includedVideos,
                preferences.excludeFolders,
                sort = sort,
                thresholdDays = thresholdDays,
                nowMillis = nowMillis,
            )
        }
    }

    /** Visits each subfolder in display order, then adds the videos shown at the current level. */
    suspend fun getPlaybackVideos(folderPath: String): List<Video> =
        withContext(defaultDispatcher) {
            val preferences = preferencesRepository.applicationPreferences.first()
            val excludedFolders = preferences.excludeFolders
            val videos = mediaRepository.observeVideos(folderPath = folderPath).first()
                .filterNot { it.parentPath in excludedFolders }
            val sort = Sort(
                by = preferences.sortBy,
                order = preferences.sortOrder,
            )
            val nowMillis = System.currentTimeMillis()

            buildList {
                fun visit(path: String, videos: List<Video>) {
                    val media = mediaUnder(
                        root = path,
                        videos = videos,
                        excludedFolders = excludedFolders,
                        sort = sort,
                        thresholdDays = preferences.newVideoThresholdDays,
                        nowMillis = nowMillis,
                    )
                    media.folders.forEach { folder ->
                        visit(
                            path = folder.path,
                            videos = videosUnder(
                                path = folder.path,
                                videos = videos,
                            ),
                        )
                    }
                    addAll(media.videos)
                }
                visit(
                    path = folderPath,
                    videos = videos,
                )
            }
        }

    private fun topLevelMedia(
        videos: List<Video>,
        excludedFolders: Collection<String>,
        sort: Sort,
        thresholdDays: Int,
        nowMillis: Long,
    ): MediaHolder {
        val videosByVolume = videos.groupBy { volumeRootOf(it.path) }
        val volumeRoots = videosByVolume.keys.filterNotNull()
        if (volumeRoots.size <= 1) {
            val root = volumeRoots.firstOrNull()
                ?: return MediaHolder(
                    videos = emptyList(),
                    folders = emptyList(),
                )
            return mediaUnder(
                root = root,
                videos = videosByVolume.getValue(root),
                excludedFolders = excludedFolders,
                sort = sort,
                thresholdDays = thresholdDays,
                nowMillis = nowMillis,
            )
        }
        val folders = volumeRoots
            .filterNot { it in excludedFolders }
            .map { volumeRoot ->
                summarize(
                    path = volumeRoot,
                    descendantVideos = videosByVolume.getValue(volumeRoot),
                    thresholdDays = thresholdDays,
                    nowMillis = nowMillis,
                )
            }
        return MediaHolder(
            videos = emptyList(),
            folders = folders.sortedWith(sort.folderComparator()),
        )
    }

    /** The videos directly inside [root] plus a [Folder] for each immediate subfolder with videos. */
    private fun mediaUnder(
        root: String,
        videos: List<Video>,
        excludedFolders: Collection<String>,
        sort: Sort,
        thresholdDays: Int,
        nowMillis: Long,
    ): MediaHolder {
        val prefix = root + File.separator
        val directVideos = mutableListOf<Video>()
        val videosByChild = mutableMapOf<String, MutableList<Video>>()
        for (video in videos) {
            if (!video.path.startsWith(prefix)) continue
            if (video.parentPath == root) {
                directVideos.add(video)
            } else {
                val childPath = prefix + video.parentPath.removePrefix(prefix)
                    .substringBefore(File.separator)
                if (childPath !in excludedFolders) {
                    videosByChild.getOrPut(childPath) { mutableListOf() }.add(video)
                }
            }
        }
        val folders = videosByChild.map { (childPath, childVideos) ->
            summarize(
                path = childPath,
                descendantVideos = childVideos,
                thresholdDays = thresholdDays,
                nowMillis = nowMillis,
            )
        }

        return MediaHolder(
            videos = directVideos.sortedWith(sort.videoComparator()),
            folders = folders.sortedWith(sort.folderComparator()),
        )
    }

    /** Builds a [Folder] aggregating the stats of every video beneath [path]. */
    private fun summarize(
        path: String,
        descendantVideos: List<Video>,
        thresholdDays: Int,
        nowMillis: Long,
    ): Folder {
        val file = File(path)
        return Folder(
            name = file.prettyName,
            path = path,
            parentPath = file.parent,
            dateModified = descendantVideos.maxOfOrNull { it.dateModified } ?: 0L,
            totalSize = descendantVideos.sumOf { it.size },
            totalDuration = descendantVideos.totalDurationOrZero(),
            isDurationLoading = descendantVideos.any(Video::isDurationLoading),
            videosCount = descendantVideos.count { it.parentPath == path },
            foldersCount = immediateChildFolders(
                path = path,
                videos = descendantVideos,
            ).size,
            newVideosCount = descendantVideos.count {
                it.isNew(
                    nowMillis = nowMillis,
                    thresholdDays = thresholdDays,
                )
            },
        )
    }

    /** Distinct immediate subfolders of [path] that contain at least one of [videos] (which are all beneath [path]). */
    private fun immediateChildFolders(path: String, videos: List<Video>): List<String> {
        val prefix = path + File.separator
        return videos
            .filter { it.parentPath != path }
            .map {
                prefix +
                    it.parentPath.removePrefix(prefix = prefix).substringBefore(File.separator)
            }
            .distinct()
    }

    /** All videos located somewhere beneath [path]. */
    private fun videosUnder(path: String, videos: List<Video>): List<Video> {
        val prefix = path + File.separator
        return videos.filter { it.path.startsWith(prefix = prefix) }
    }

    /**
     * Infers the storage-volume root that contains [path] from its canonical MediaStore path:
     * "/storage/emulated/<user>" for emulated (internal) storage, or "/storage/<volume>" for
     * removable volumes (SD card / USB OTG). Returns null for unrecognised layouts.
     */
    private fun volumeRootOf(path: String): String? {
        val parts = path.split('/').filter { it.isNotEmpty() }
        return when {
            parts.size >= 3 && parts[0] == "storage" && parts[1] == "emulated" ->
                "/storage/emulated/${parts[2]}"

            parts.size >= 2 && parts[0] == "storage" -> "/storage/${parts[1]}"

            else -> null
        }
    }
}
