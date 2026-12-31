package dev.anilbeesetti.nextplayer.feature.player.utils

import android.os.Bundle
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import dev.anilbeesetti.nextplayer.core.model.PlaylistRecord
import java.util.UUID

object PlaylistPlaybackContract {
    const val EXTRA_SHUFFLED = "dev.anilbeesetti.nextplayer.extra.PLAYLIST_SHUFFLED"
    const val EXTRA_PLAYLIST_ID =
        "dev.anilbeesetti.nextplayer.extra.PLAYLIST_ID"
    const val EXTRA_SELECTED_ITEM_IDS =
        "dev.anilbeesetti.nextplayer.extra.SELECTED_PLAYLIST_ITEM_IDS"
    const val EXTRA_PLAYLIST_ITEM_ID =
        "dev.anilbeesetti.nextplayer.extra.PLAYLIST_ITEM_ID"
}

internal val MediaItem.playlistQueueKey: Any
    get() = requestMetadata.extras
        ?.getLong(PlaylistPlaybackContract.EXTRA_PLAYLIST_ITEM_ID)
        ?.takeIf { it > 0 }
        ?: requestMetadata.extras?.getString(QUEUE_ENTRY_ID_KEY)
        ?: mediaId

private const val QUEUE_ENTRY_ID_KEY = "dev.anilbeesetti.nextplayer.extra.QUEUE_ENTRY_ID"

internal fun MediaItem.withQueueEntryId(): MediaItem {
    if (requestMetadata.extras?.containsKey(QUEUE_ENTRY_ID_KEY) == true ||
        playlistQueueKey is Long
    ) {
        return this
    }
    val extras = Bundle(requestMetadata.extras ?: Bundle.EMPTY).apply {
        putString(
            QUEUE_ENTRY_ID_KEY,
            UUID.randomUUID().toString(),
        )
    }
    return buildUpon().setRequestMetadata(requestMetadata.buildUpon().setExtras(extras).build())
        .build()
}

private const val EXPLICIT_PLAYLIST_KEY = "dev.anilbeesetti.nextplayer.extra.EXPLICIT_PLAYLIST"

internal val MediaItem.isExplicitPlaylistItem: Boolean
    get() = requestMetadata.extras?.getBoolean(EXPLICIT_PLAYLIST_KEY) == true

internal fun MediaItem.asExplicitPlaylistItem(): MediaItem = buildUpon()
    .setRequestMetadata(
        requestMetadata.buildUpon().setExtras(
            (requestMetadata.extras?.let(block = ::Bundle) ?: Bundle()).apply {
                putBoolean(
                    EXPLICIT_PLAYLIST_KEY,
                    true,
                )
            },
        ).build(),
    ).build()

internal data class PlaylistMediaQueue(val mediaItems: List<MediaItem>, val startIndex: Int)

internal fun PlaylistRecord.toMediaQueue(
    selectedUri: String,
    itemId: Long? = null,
    selectedItemIds: LongArray? = null,
): PlaylistMediaQueue? {
    val entries = if (selectedItemIds == null) {
        items
    } else {
        val byId = items.associateBy { it.id }
        selectedItemIds.asSequence().distinct().mapNotNull(byId::get).toList()
    }
    val exact = if (itemId == null) {
        -1
    } else {
        entries.indexOfFirst { it.id == itemId && it.uri == selectedUri }
    }
    val startIndex = if (exact >= 0) exact else entries.indexOfFirst { it.uri == selectedUri }
    if (startIndex < 0) return null

    return PlaylistMediaQueue(
        mediaItems = entries.map { item ->
            MediaItem.Builder()
                .setUri(item.uri)
                .setMediaId(item.uri)
                .setRequestMetadata(
                    MediaItem.RequestMetadata.Builder()
                        .setExtras(
                            Bundle().apply {
                                putLong(
                                    PlaylistPlaybackContract.EXTRA_PLAYLIST_ITEM_ID,
                                    item.id,
                                )
                            },
                        )
                        .build(),
                )
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(item.title)
                        .setArtworkUri(
                            item.tvgLogo
                                ?.takeIf(predicate = String::isNotBlank)
                                ?.toUri(),
                        )
                        .build(),
                )
                .build()
                .asExplicitPlaylistItem()
        },
        startIndex = startIndex,
    )
}
