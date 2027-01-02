package dev.anilbeesetti.nextplayer.core.data.repository

import android.content.Context
import androidx.core.net.toUri
import dev.anilbeesetti.nextplayer.core.model.Video
import io.github.anilbeesetti.nextlib.mediainfo.MediaInfoBuilder
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Single

/**
 * Reads the frame rate of a video, which MediaStore does not know.
 *
 * Every video is opened only once per process and one at a time, to keep scrolling smooth.
 */
@Single
class FrameRateLoader(private val context: Context) {

    private val mutex = Mutex()
    private val cache = ConcurrentHashMap<String, Double>()

    /** Returns the frames per second of [video], or 0 if unknown. */
    suspend fun load(video: Video): Double {
        val key = "${video.uriString}|${video.contentVersion}"
        return cache[key] ?: mutex.withLock {
            cache[key] ?: withContext(Dispatchers.IO) { probe(video.uriString) }
                .also { cache[key] = it }
        }
    }

    private fun probe(uri: String): Double = runCatching {
        val mediaInfo = MediaInfoBuilder().from(
            context = context,
            uri = uri.toUri(),
        ).build() ?: return 0.0
        try {
            mediaInfo.videoStream?.frameRate ?: 0.0
        } finally {
            mediaInfo.release()
        }
    }.getOrDefault(0.0)
}
