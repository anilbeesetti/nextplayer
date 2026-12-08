package dev.anilbeesetti.nextplayer.core.domain

import dev.anilbeesetti.nextplayer.core.data.repository.MediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.PlaylistRepository
import dev.anilbeesetti.nextplayer.core.model.Playlist
import dev.anilbeesetti.nextplayer.core.model.PlaylistItem
import dev.anilbeesetti.nextplayer.core.model.PlaylistRecord
import dev.anilbeesetti.nextplayer.core.model.PlaylistType
import dev.anilbeesetti.nextplayer.core.model.Video
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import org.koin.core.annotation.Factory

@Factory
class ObservePlaylistUseCase(
    private val playlistRepository: PlaylistRepository,
    private val mediaRepository: MediaRepository,
) {

    operator fun invoke(playlistId: Long): Flow<Playlist?> = combine(
        playlistRepository.observePlaylist(playlistId = playlistId),
        mediaRepository.observeVideos(),
    ) { record, videos ->
        record?.resolve(videos)
    }.distinctUntilChanged()
}

internal fun PlaylistRecord.resolve(videos: List<Video>): Playlist {
    val videosByUri = videos.associateBy { video -> video.uriString }
    val resolvedItems = items.mapNotNull { item ->
        val video = videosByUri[item.uri]
        if (type == PlaylistType.LOCAL && video == null) return@mapNotNull null
        PlaylistItem(
            id = item.id,
            position = item.position,
            uri = item.uri,
            title = item.title,
            tvgLogo = item.tvgLogo,
            duration = item.duration,
            groupTitle = item.groupTitle,
            video = video,
            lastPlayedAt = item.lastPlayedAt,
        )
    }
    return Playlist(
        id = id,
        name = name,
        type = type,
        source = source,
        items = resolvedItems.mapIndexed { position, item ->
            item.copy(position = position)
        },
        lastRefreshedAt = lastRefreshedAt,
        artwork = artwork,
    )
}
