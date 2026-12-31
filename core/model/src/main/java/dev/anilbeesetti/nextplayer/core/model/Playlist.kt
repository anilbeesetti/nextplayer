package dev.anilbeesetti.nextplayer.core.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonIgnoreUnknownKeys

@Serializable
sealed interface PlaylistArtwork {
    @Serializable
    @JsonIgnoreUnknownKeys
    data class Icon(
        val icon: PlaylistIcon,
        val color: PlaylistIconColor = PlaylistIconColor.PRIMARY_CONTAINER,
        val shape: PlaylistIconShape = PlaylistIconShape.ROUNDED_RECTANGLE,
        val cornerRadius: Float = 20f,
        val smoothness: Float = 0.6f,
        val starSides: Int = 5,
        val starCurve: Float = 0.15f,
        val starRotation: Float = 0f,
    ) : PlaylistArtwork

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
    HEADPHONES,
    ALBUM,
    MICROPHONE,
    SPEAKER,
    PIANO,
    QUEUE,
}

@Serializable
enum class PlaylistIconColor {
    PRIMARY,
    PRIMARY_CONTAINER,
    SECONDARY,
    SECONDARY_CONTAINER,
    TERTIARY,
    TERTIARY_CONTAINER,
    ERROR,
    ERROR_CONTAINER,
    SURFACE,
    INVERSE_SURFACE,
}

@Serializable
enum class PlaylistIconShape {
    CIRCLE,
    ROUNDED_RECTANGLE,
    ROTATED_PILL,
    STAR,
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
    val collageVideoUris: List<String> = emptyList(),
    val createdAt: Long = 0,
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
    fun sortedItems(sort: Sort): List<PlaylistItem> = if (sort.by == Sort.By.DEFAULT) {
        items
    } else {
        items.sortedWith(sort.playlistItemComparator())
    }

    val lastPlayedItem: PlaylistItem?
        get() = items
            .maxByOrNull { it.lastPlayedAt ?: Long.MIN_VALUE }
            ?.takeIf { it.lastPlayedAt != null }
}
