package dev.anilbeesetti.nextplayer.feature.player.service

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.PlayerTransferState
import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.feature.player.extensions.withoutResumePosition

internal enum class PlaybackConnection { LOCAL, CONNECTING, CAST, LOST }

internal data class PlaybackPresentation(
    val connection: PlaybackConnection = PlaybackConnection.LOCAL,
    val deviceName: String? = null,
    val mediaItem: MediaItem? = null,
    val position: Long = 0,
    val receiverId: String? = null,
) {
    fun writeTo(bundle: Bundle) {
        bundle.putString(
            RECEIVER_ID,
            receiverId,
        )
        bundle.putBundle(
            MEDIA_ITEM,
            mediaItem?.toBundleIncludeLocalConfiguration(),
        )
        bundle.putLong(
            POSITION,
            position,
        )
        bundle.putString(
            CONNECTION,
            connection.name,
        )
        bundle.putString(
            DEVICE_NAME,
            deviceName,
        )
    }

    companion object {
        private const val MEDIA_ITEM = "playback_retained_media_item"
        private const val RECEIVER_ID = "playback_receiver_id"
        private const val POSITION = "playback_retained_position"
        private const val CONNECTION = "playback_connection"
        private const val DEVICE_NAME = "playback_device_name"
        fun from(bundle: Bundle) = PlaybackPresentation(
            connection = PlaybackConnection.entries.find { it.name == bundle.getString(CONNECTION) }
                ?: PlaybackConnection.LOCAL,
            deviceName = bundle.getString(DEVICE_NAME),
            mediaItem = bundle.getBundle(MEDIA_ITEM)?.let(MediaItem::fromBundle),
            position = bundle.getLong(POSITION),
            receiverId = bundle.getString(RECEIVER_ID),
        )
    }
}

const val ACTION_EXPAND_PLAYBACK = "dev.anilbeesetti.nextplayer.EXPAND_PLAYBACK"
internal const val EXTRA_WATCH_VIDEO = "watch_video"

fun Context.expandedPlaybackIntent(): Intent = Intent(ACTION_EXPAND_PLAYBACK)
    .setClassName(
        packageName,
        "dev.anilbeesetti.nextplayer.MainActivity",
    )
    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

/** Carries live position without reapplying the current item's consumed resume hint. */
@UnstableApi
internal fun playbackTransferState(player: Player): PlayerTransferState =
    PlayerTransferState.fromPlayer(player).let { state ->
        state.buildUpon().setMediaItems(
            state.mediaItems.mapIndexed { index, item ->
                if (index == state.currentMediaItemIndex) item.withoutResumePosition() else item
            },
        ).build()
    }
