package dev.anilbeesetti.nextplayer.core.media.sync

import android.os.FileObserver
import android.webkit.MimeTypeMap
import dev.anilbeesetti.nextplayer.core.media.services.MediaVideo
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.withContext

/**
 * Emits the path of each video file that finishes being written into one of the latest [folders].
 *
 * MediaStore can keep the size a file had while it was still being uploaded and reports no change
 * when the upload ends, so those files have to be scanned again.
 */
internal fun finishedVideoFiles(
    folders: Flow<Set<String>>,
    watch: (
        folder: String,
        onFileFinished: (name: String) -> Unit,
    ) -> AutoCloseable = ::watchFolder,
): Flow<String> = channelFlow {
    val watches = mutableMapOf<String, AutoCloseable>()
    try {
        folders.collect { current ->
            (watches.keys - current).forEach { watches.remove(it)?.close() }
            (current - watches.keys).forEach { folder ->
                watches[folder] = watch(folder) { name ->
                    if (isVideoFileName(name)) {
                        trySend(
                            File(
                                folder,
                                name,
                            ).path,
                        )
                    }
                }
            }
        }
        awaitCancellation()
    } finally {
        watches.values.forEach { it.close() }
    }
}

/** Paths of the [videos] that changed on disk without MediaStore noticing. */
internal suspend fun outdatedVideoPaths(videos: List<MediaVideo>): List<String> =
    withContext(Dispatchers.IO) {
        videos.filter { File(it.path).length() != it.size }.map { it.path }
    }

private fun isVideoFileName(name: String): Boolean {
    if (name.startsWith(".")) return false
    val extension = name.substringAfterLast(
        '.',
        missingDelimiterValue = "",
    ).lowercase()
    return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)?.startsWith("video/") ==
        true
}

@Suppress("DEPRECATION") // The File constructor needs API 29.
private fun watchFolder(folder: String, onFileFinished: (name: String) -> Unit): AutoCloseable {
    val observer = object : FileObserver(
        folder,
        CLOSE_WRITE or MOVED_TO,
    ) {
        override fun onEvent(event: Int, path: String?) {
            path?.let(onFileFinished)
        }
    }
    observer.startWatching()
    return AutoCloseable { observer.stopWatching() }
}
