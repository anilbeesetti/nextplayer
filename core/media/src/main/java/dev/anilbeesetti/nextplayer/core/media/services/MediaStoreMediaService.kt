package dev.anilbeesetti.nextplayer.core.media.services

import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.util.LruCache
import androidx.annotation.RequiresApi
import dev.anilbeesetti.nextplayer.core.common.di.DiQualifiers
import dev.anilbeesetti.nextplayer.core.common.extensions.VIDEO_COLLECTION_URI
import dev.anilbeesetti.nextplayer.core.common.extensions.prettyName
import io.github.anilbeesetti.nextlib.mediainfo.MediaInfoBuilder
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import org.koin.core.annotation.Named
import org.koin.core.annotation.Single

/**
 * [MediaService] implementation that queries the Android MediaStore for video files.
 *
 * This implementation provides a simple, flat view of media:
 * - Videos are fetched recursively from the specified folder path
 * - Folders are derived from video parent directories
 */
@Single
class MediaStoreMediaService(
    private val context: Context,
    @Named(DiQualifiers.APPLICATION_SCOPE) private val applicationScope: CoroutineScope,
    @Named(DiQualifiers.IO_DISPATCHER)
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : MediaService {

    private data class MetadataKey(val uri: Uri, val size: Long, val modified: Long)
    private data class VideoMetadata(val duration: Long, val width: Int, val height: Int)
    private val metadataProbeLock = Any()
    private val missingMetadata = LruCache<MetadataKey, VideoMetadata>(256)

    companion object {
        private const val OBSERVER_DEBOUNCE_MS = 250L

        private val VIDEO_PROJECTION = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DATA,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_MODIFIED,
            MediaStore.Video.Media.DATE_ADDED,
        )
    }

    /**
     * A single, shared signal of MediaStore changes.
     *
     * One [ContentObserver] is registered for all observers (regardless of folder path),
     * and bursts of change notifications (common during media scans) are coalesced via
     * [debounce] so downstream collectors re-query at most once per quiet window.
     */
    @OptIn(FlowPreview::class)
    private val mediaChanges = callbackFlow {
        val observer = object : ContentObserver(null) {
            override fun onChange(selfChange: Boolean) {
                trySend(element = false)
            }
        }
        context.contentResolver.registerContentObserver(
            VIDEO_COLLECTION_URI,
            true,
            observer,
        )
        trySend(element = true)
        awaitClose { context.contentResolver.unregisterContentObserver(observer) }
    }
        // The snapshot after registration is independent of the change-notification debounce.
        .debounce { initial -> if (initial) 0L else OBSERVER_DEBOUNCE_MS }
        .shareIn(
            scope = applicationScope,
            started = SharingStarted.WhileSubscribed(
                stopTimeoutMillis = 5_000,
                replayExpirationMillis = 0,
            ),
            replay = 1,
        )

    override fun observeFolders(folderPath: String?): Flow<List<MediaFolder>> = observeMedia {
        fetchFolders(folderPath = folderPath)
    }

    override fun observeVideos(folderPath: String?): Flow<List<MediaVideo>> = observeMedia {
        fetchVideos(folderPath = folderPath)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observePickerVideos(folderPath: String?): Flow<List<MediaVideo>> = mediaChanges
        .transformLatest {
            val indexedVideos = queryAvailableMedia {
                queryVideos(
                    folderPath = folderPath,
                    loadMissingMetadata = false,
                )
            }
            emit(indexedVideos)
            if (indexedVideos.none { it.needsMetadataProbe }) return@transformLatest

            // Publish at most one correction per read to avoid repeatedly sorting the picker.
            val correctedVideos = indexedVideos.map { video ->
                if (!video.needsMetadataProbe) return@map video
                // Let the observer process a new change while native probes are in flight.
                yield()
                video.withMissingMetadata()
            }
            if (correctedVideos != indexedVideos) emit(correctedVideos)
        }
        .flowOn(ioDispatcher)
        .distinctUntilChanged()

    // Reconciliation must distinguish a failed read from a genuinely empty library.
    override fun observeVideoUris(): Flow<Set<String>> = mediaChanges
        .mapNotNull {
            try {
                queryVideoUris()
            } catch (e: IllegalArgumentException) {
                if (e.isMissingVolume()) null else throw e
            }
        }
        .flowOn(ioDispatcher)
        .distinctUntilChanged()

    private fun queryVideoUris(): Set<String> {
        val cursor = checkNotNull(
            context.contentResolver.query(
                VIDEO_COLLECTION_URI,
                arrayOf(
                    MediaStore.Video.Media._ID,
                    MediaStore.Video.Media.DATA,
                ),
                null,
                null,
                null,
            ),
        ) { "MediaStore returned no cursor for the video identity query" }
        return cursor.use {
            val idIndex = it.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val pathIndex = it.getColumnIndexOrThrow(MediaStore.Video.Media.DATA)
            buildSet {
                while (it.moveToNext()) {
                    val path = it.getString(pathIndex) ?: continue
                    if (File(path).exists()) {
                        add(
                            ContentUris.withAppendedId(
                                VIDEO_COLLECTION_URI,
                                it.getLong(idIndex),
                            ).toString(),
                        )
                    }
                }
            }
        }
    }

    override fun observeTrashVideos(): Flow<List<MediaVideo>> = observeMedia {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) queryTrashVideos() else emptyList()
    }

    override fun observeTrashedVideoUris(): Flow<List<Uri>> = observeMedia(::fetchTrashedVideoUris)

    override suspend fun fetchTrashedVideoUris(): List<Uri> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return@withContext emptyList()
        val cursor = checkNotNull(
            context.contentResolver.query(
                VIDEO_COLLECTION_URI,
                arrayOf(MediaStore.MediaColumns._ID),
                trashedQueryArgs(MediaStore.MATCH_ONLY),
                null,
            ),
        ) { "MediaStore returned no cursor for the trashed video query" }
        cursor.use {
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        ContentUris.withAppendedId(
                            VIDEO_COLLECTION_URI,
                            cursor.getLong(0),
                        ),
                    )
                }
            }
        }
    }

    override suspend fun isTrashedMedia(uri: Uri): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R ||
            uri.scheme != "content" || uri.authority != MediaStore.AUTHORITY
        ) {
            return false
        }
        return withContext(Dispatchers.IO) {
            try {
                context.contentResolver.query(
                    uri,
                    arrayOf(MediaStore.MediaColumns.IS_TRASHED),
                    trashedQueryArgs(MediaStore.MATCH_INCLUDE),
                    null,
                )?.use { cursor -> cursor.moveToFirst() && cursor.getInt(0) != 0 } ?: false
            } catch (_: IllegalArgumentException) {
                false
            } catch (_: SecurityException) {
                false
            }
        }
    }

    private fun <T> observeMedia(query: suspend () -> List<T>): Flow<List<T>> = mediaChanges
        .map { queryAvailableMedia(query) }
        .flowOn(ioDispatcher)
        .distinctUntilChanged()

    private suspend fun <T> queryAvailableMedia(query: suspend () -> List<T>): List<T> = try {
        query()
    } catch (e: IllegalArgumentException) {
        // A removable volume can disappear before the provider opens it.
        if (e.isMissingVolume()) {
            emptyList()
        } else {
            throw e
        }
    }

    private fun IllegalArgumentException.isMissingVolume(): Boolean =
        message?.startsWith("Volume ") == true && message?.endsWith(" not found") == true

    override suspend fun fetchFolders(folderPath: String?): List<MediaFolder> =
        withContext(ioDispatcher) {
            val videos = fetchVideos(folderPath = folderPath)

            val videosByFolder = videos.groupBy { File(it.path).parentFile }

            return@withContext videosByFolder.mapNotNull { (folder, folderVideos) ->
                folder?.let {
                    MediaFolder(
                        path = it.path,
                        name = it.prettyName,
                        dateModified =
                            folderVideos.maxOfOrNull { video -> video.dateModified } ?: 0L,
                        totalSize = folderVideos.sumOf { video -> video.size },
                        totalDuration = folderVideos.sumOf { video -> video.duration },
                        videosCount = folderVideos.size,
                        foldersCount = 0,
                    )
                }
            }
        }

    override suspend fun fetchVideos(folderPath: String?): List<MediaVideo> =
        withContext(ioDispatcher) { queryVideos(folderPath = folderPath) }

    override suspend fun findVideo(uri: Uri): MediaVideo? = withContext(ioDispatcher) {
        return@withContext try {
            context.contentResolver.query(
                uri,
                VIDEO_PROJECTION,
                null,
                null,
                null,
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@withContext null
                cursor.toMediaVideo()?.withMissingMetadata()
            }
        } catch (e: Exception) {
            // uri isn't a MediaStore video uri (e.g. a vault FileProvider uri) and the
            // provider rejected the MediaStore-specific projection outright. Not finding a
            // MediaStore row for it is the correct outcome, not a crash.
            null
        }
    }

    override suspend fun findFolder(path: String): MediaFolder? = withContext(ioDispatcher) {
        val folderFile = File(path)
        if (!folderFile.exists()) return@withContext null

        val allVideos = fetchVideos(folderPath = path)
        if (allVideos.isEmpty()) return@withContext null

        val directVideos = allVideos.filter { File(it.path).parent == path }
        val directSubfolders = allVideos
            .mapNotNull { video ->
                File(video.path).parentFile?.walkUp()?.firstOrNull { it.parent == path }
            }
            .distinctBy { it.path }

        return@withContext MediaFolder(
            path = folderFile.path,
            name = folderFile.prettyName,
            dateModified = allVideos.maxOfOrNull { it.dateModified } ?: folderFile.lastModified(),
            totalSize = allVideos.sumOf { it.size },
            totalDuration = allVideos.sumOf { it.duration },
            videosCount = directVideos.size,
            foldersCount = directSubfolders.size,
        )
    }

    /**
     * Walks up the directory tree from this file's parent to the root.
     */
    private fun File.walkUp() = generateSequence(seed = parentFile) { it.parentFile }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun queryTrashVideos(): List<MediaVideo> = queryVideoCursor {
        context.contentResolver.query(
            VIDEO_COLLECTION_URI,
            VIDEO_PROJECTION + MediaStore.MediaColumns.DATE_EXPIRES,
            trashedQueryArgs(MediaStore.MATCH_ONLY),
            null,
        )
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun trashedQueryArgs(match: Int) = Bundle().apply {
        putInt(
            MediaStore.QUERY_ARG_MATCH_TRASHED,
            match,
        )
    }

    private fun queryVideos(
        folderPath: String?,
        loadMissingMetadata: Boolean = true,
    ): List<MediaVideo> {
        // A null folderPath scans every storage volume (e.g. SD cards / USB OTG). For a specific
        // folder, match it and its descendants, escaping LIKE metacharacters ('%', '_') in the path.
        val selection = if (folderPath == null) {
            null
        } else {
            "${MediaStore.Video.Media.DATA} LIKE ? ESCAPE '\\'"
        }
        val selectionArgs = if (folderPath == null) {
            null
        } else {
            arrayOf("${folderPath.escapeLike()}/%")
        }
        val sortOrder = "${MediaStore.Video.Media.DISPLAY_NAME} ASC"
        return queryVideoCursor(loadMissingMetadata = loadMissingMetadata) {
            context.contentResolver.query(
                VIDEO_COLLECTION_URI,
                VIDEO_PROJECTION,
                selection,
                selectionArgs,
                sortOrder,
            )
        }
    }

    private fun queryVideoCursor(
        loadMissingMetadata: Boolean = true,
        query: () -> Cursor?,
    ): List<MediaVideo> {
        val mediaVideos = mutableListOf<MediaVideo>()
        val cursor = checkNotNull(value = query()) {
            "MediaStore returned no cursor for the video query"
        }
        cursor.use {
            while (cursor.moveToNext()) {
                val video = cursor.toMediaVideo() ?: continue
                mediaVideos.add(element = video.withMissingMetadata(loadMissingMetadata))
            }
        }
        return mediaVideos
    }

    /**
     * Escapes SQL LIKE metacharacters so a path is matched literally (used with `ESCAPE '\'`).
     */
    private fun String.escapeLike(): String = replace(
        oldValue = "\\",
        newValue = "\\\\",
    ).replace(
        oldValue = "%",
        newValue = "\\%",
    ).replace(
        oldValue = "_",
        newValue = "\\_",
    )

    /**
     * Converts the current row to a [MediaVideo], or null if this cursor doesn't actually
     * expose MediaStore's video columns.
     *
     * [findVideo] runs this against whatever content uri it's given, which isn't always a
     * MediaStore uri - vault playback, for example, passes a [androidx.core.content.FileProvider]
     * uri whose cursor only ever has DISPLAY_NAME/SIZE columns. Querying MediaStore-specific
     * columns (DATA, DURATION, etc) against that cursor has no matching column, and
     * [Cursor.getColumnIndexOrThrow] throws IllegalArgumentException in that case. That
     * exception was previously unhandled here, which crashed the coroutine awaiting this result
     * and made vault playback close immediately. Resolving column indices safely up front avoids
     * that crash and simply reports "not found" for any uri that isn't a MediaStore video uri.
     */
    private fun Cursor.toMediaVideo(): MediaVideo? {
        val dataIndex =
            getColumnIndex(MediaStore.Video.Media.DATA).takeIf { it >= 0 } ?: return null
        val idIndex = getColumnIndex(MediaStore.Video.Media._ID).takeIf { it >= 0 } ?: return null
        val displayNameIndex =
            getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME).takeIf { it >= 0 } ?: return null
        val durationIndex =
            getColumnIndex(MediaStore.Video.Media.DURATION).takeIf { it >= 0 } ?: return null
        val widthIndex =
            getColumnIndex(MediaStore.Video.Media.WIDTH).takeIf { it >= 0 } ?: return null
        val heightIndex =
            getColumnIndex(MediaStore.Video.Media.HEIGHT).takeIf { it >= 0 } ?: return null
        val sizeIndex =
            getColumnIndex(MediaStore.Video.Media.SIZE).takeIf { it >= 0 } ?: return null
        val dateModifiedIndex =
            getColumnIndex(MediaStore.Video.Media.DATE_MODIFIED).takeIf { it >= 0 } ?: return null
        val dateAddedIndex =
            getColumnIndex(MediaStore.Video.Media.DATE_ADDED).takeIf { it >= 0 } ?: return null

        val path = getString(dataIndex) ?: return null
        val file = File(path)
        if (!file.exists()) return null
        val id = getLong(idIndex)
        return MediaVideo(
            id = id,
            path = path,
            title = file.name,
            parentPath = file.parent ?: "/",
            uri = ContentUris.withAppendedId(
                VIDEO_COLLECTION_URI,
                id,
            ),
            displayName = getString(displayNameIndex) ?: file.name,
            duration = getLong(durationIndex),
            width = getInt(widthIndex),
            height = getInt(heightIndex),
            size = getLong(sizeIndex),
            dateModified = getLong(dateModifiedIndex),
            dateAdded = getLong(dateAddedIndex),
            expiresAtEpochSeconds = getColumnIndex(MediaStore.MediaColumns.DATE_EXPIRES)
                .takeIf { it >= 0 && !isNull(it) }
                ?.let { getLong(it).takeIf { seconds -> seconds > 0 } },
        )
    }

    private val MediaVideo.needsMetadataProbe: Boolean
        get() = duration <= 0 || width <= 0 || height <= 0 || hasEstimatedAviDuration

    // Android's AVI duration estimate can be wrong for interleaved/VBR audio.
    private val MediaVideo.hasEstimatedAviDuration: Boolean
        get() = path.endsWith(
            ".avi",
            ignoreCase = true,
        )

    private fun MediaVideo.withMissingMetadata(loadMissingMetadata: Boolean = true): MediaVideo {
        if (!needsMetadataProbe) return this
        val key = MetadataKey(
            uri,
            size,
            dateModified,
        )
        val cached = missingMetadata.get(key)
        val metadata = cached ?: if (loadMissingMetadata) probeMetadata(key) else null
        if (metadata == null) {
            // The picker uses zero to represent an unknown duration until the AVI is probed.
            return if (!loadMissingMetadata && hasEstimatedAviDuration) {
                copy(duration = 0L)
            } else {
                this
            }
        }
        return copy(
            duration = if (hasEstimatedAviDuration && metadata.duration > 0) {
                metadata.duration
            } else {
                duration.takeIf { it > 0 } ?: metadata.duration
            },
            width = width.takeIf { it > 0 } ?: metadata.width,
            height = height.takeIf { it > 0 } ?: metadata.height,
        )
    }

    private fun probeMetadata(key: MetadataKey): VideoMetadata? = synchronized(metadataProbeLock) {
        missingMetadata.get(key) ?: try {
            context.contentResolver.openFileDescriptor(
                key.uri,
                "r",
            )?.use { descriptor ->
                val info = MediaInfoBuilder().from(descriptor).build() ?: return@use null
                try {
                    VideoMetadata(
                        duration = info.duration.coerceAtLeast(0),
                        width = info.videoStream?.frameWidth ?: 0,
                        height = info.videoStream?.frameHeight ?: 0,
                    ).also {
                        if (it.duration > 0 && it.width > 0 && it.height > 0) {
                            missingMetadata.put(
                                key,
                                it,
                            )
                        }
                    }
                } finally {
                    info.release()
                }
            }
        } catch (_: Exception) {
            null
        }
    }
}
