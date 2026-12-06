package dev.anilbeesetti.nextplayer.core.model

import kotlinx.serialization.Serializable

@Serializable
sealed interface PlaylistArtwork {
    @Serializable
    data class Icon(val icon: PlaylistIcon) : PlaylistArtwork

    @Serializable
    data class Image(val thumbnail: String) : PlaylistArtwork
}

@Serializable
enum class PlaylistIcon {
    MOVIE,
    FOLDER,
    CAMERA,
    MUSIC,
    STAR,
    HEART,
}

enum class PlaylistType {
    LOCAL,
    M3U_URL,
    M3U_FILE,
}

data class PlaylistSummary(
    val id: Long,
    val name: String,
    val type: PlaylistType,
    val itemCount: Int,
    val lastRefreshedAt: Long?,
    val artwork: PlaylistArtwork? = null,
)

data class PlaylistRecord(
    val id: Long,
    val name: String,
    val type: PlaylistType,
    val source: String?,
    val items: List<PlaylistItemRecord>,
    val lastRefreshedAt: Long?,
    val artwork: PlaylistArtwork? = null,
)

data class PlaylistItemRecord(
    val id: Long,
    val position: Int,
    val uri: String,
    val title: String? = null,
    val tvgLogo: String? = null,
    val duration: Int = M3UPlaylistItem.UNKNOWN_DURATION,
    val groupTitle: String? = null,
    val lastPlayedAt: Long? = null,
)

data class PlaylistItem(
    val id: Long,
    val position: Int,
    val uri: String,
    val title: String?,
    val tvgLogo: String?,
    val duration: Int,
    val groupTitle: String?,
    val video: Video?,
    val lastPlayedAt: Long? = null,
) {
    val displayTitle: String
        get() = title?.takeIf(predicate = String::isNotBlank)
            ?: video?.displayName
            ?: uri.substringBefore(
                delimiter = '?',
            ).substringAfterLast(delimiter = '/').substringBeforeLast(delimiter = '.')
                .ifBlank { uri }

    val supportingText: String
        get() = video?.parentPath?.takeIf(predicate = String::isNotBlank) ?: uri
}

data class Playlist(
    val id: Long,
    val name: String,
    val type: PlaylistType,
    val source: String?,
    val items: List<PlaylistItem>,
    val lastRefreshedAt: Long?,
    val artwork: PlaylistArtwork? = null,
) {
    val lastPlayedItem: PlaylistItem?
        get() = items
            .maxByOrNull { it.lastPlayedAt ?: Long.MIN_VALUE }
            ?.takeIf { it.lastPlayedAt != null }
}
