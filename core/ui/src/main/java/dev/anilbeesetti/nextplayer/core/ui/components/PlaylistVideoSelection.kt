package dev.anilbeesetti.nextplayer.core.ui.components

import dev.anilbeesetti.nextplayer.core.model.Video
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal suspend fun searchPlaylistVideos(videos: List<Video>, query: String): List<Video> =
    if (query.isEmpty()) {
        videos
    } else {
        withContext(Dispatchers.Default) {
            videos.filter {
                it.nameWithExtension.contains(
                    other = query,
                    ignoreCase = true,
                )
            }
        }
    }

fun List<String>.togglePlaylistVideo(uri: String): ArrayList<String> = ArrayList(this).apply {
    if (!remove(uri)) add(uri)
}
