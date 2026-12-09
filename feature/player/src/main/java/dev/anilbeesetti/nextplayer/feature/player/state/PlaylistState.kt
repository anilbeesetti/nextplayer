package dev.anilbeesetti.nextplayer.feature.player.state

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.state.observeState
import dev.anilbeesetti.nextplayer.feature.player.utils.playlistQueueKey

@UnstableApi
@Composable
fun rememberPlaylistState(player: Player): PlaylistState {
    val playlistState = remember(player) { PlaylistState(player = player) }
    LaunchedEffect(key1 = player) { playlistState.observe() }
    return playlistState
}

@UnstableApi
class PlaylistState(private val player: Player?) {
    private var canGetTimeline: Boolean = false
    private var canGetMetadata: Boolean = false
    private var preview by mutableStateOf<QueueMove?>(null)

    internal var removedQueueItem by mutableStateOf<RemovedQueueItem?>(null)
        private set

    val isReordering: Boolean get() = preview != null

    var canEditQueue by mutableStateOf(false)
        private set

    private var timeline: Timeline by mutableStateOf(Timeline.EMPTY)
        private set

    var currentMediaItemIndex by mutableIntStateOf(C.INDEX_UNSET)
        private set

    val mediaItemCount: Int
        get() = (preview?.timeline ?: timeline).windowCount

    val currentMediaItemKey: Any?
        get() = if (currentMediaItemIndex in 0 until timeline.windowCount) {
            timeline.getWindow(
                currentMediaItemIndex,
                Timeline.Window(),
            ).mediaItem.playlistQueueKey
        } else {
            null
        }

    var playlistMetadata: MediaMetadata by mutableStateOf(MediaMetadata.EMPTY)
        private set

    private val playerStateObserver = player?.observeState(
        Player.EVENT_TIMELINE_CHANGED,
        Player.EVENT_POSITION_DISCONTINUITY,
        Player.EVENT_PLAYLIST_METADATA_CHANGED,
        Player.EVENT_AVAILABLE_COMMANDS_CHANGED,
    ) { player ->
        canGetTimeline = player.isCommandAvailable(Player.COMMAND_GET_TIMELINE)
        canGetMetadata = player.isCommandAvailable(Player.COMMAND_GET_METADATA)
        canEditQueue =
            canGetTimeline && player.isCommandAvailable(Player.COMMAND_CHANGE_MEDIA_ITEMS)

        playlistMetadata = if (canGetMetadata) player.playlistMetadata else MediaMetadata.EMPTY
        timeline = if (canGetTimeline) player.currentTimeline else Timeline.EMPTY
        currentMediaItemIndex =
            if (canGetTimeline) player.currentMediaItemIndex else C.INDEX_UNSET
    }

    suspend fun observe() {
        playerStateObserver?.observe()
    }

    fun previewMove(fromIndex: Int, toIndex: Int): Boolean {
        if (player?.isCommandAvailable(Player.COMMAND_CHANGE_MEDIA_ITEMS) != true) return false
        if (fromIndex == toIndex || fromIndex !in 0 until mediaItemCount ||
            toIndex !in 0 until mediaItemCount
        ) {
            return false
        }

        val move = preview
        if (move != null && fromIndex != move.toIndex) return false
        preview = if (move == null) {
            QueueMove(
                timeline,
                fromIndex,
                toIndex,
            )
        } else {
            move.copy(toIndex = toIndex)
        }
        return true
    }

    fun commitMove() {
        val move = preview ?: return
        preview = null
        val player = player ?: return
        if (move.fromIndex == move.toIndex ||
            !player.isCommandAvailable(Player.COMMAND_GET_TIMELINE) ||
            !player.isCommandAvailable(Player.COMMAND_CHANGE_MEDIA_ITEMS) ||
            !move.canApplyTo(player.currentTimeline)
        ) {
            return
        }
        player.moveMediaItem(
            move.fromIndex,
            move.toIndex,
        )
    }

    fun cancelMove() {
        preview = null
    }

    fun removeItem(index: Int) {
        if (preview != null || index !in 0 until timeline.windowCount) return
        if (timeline.windowCount <= 1) return // Don't remove the last item

        player?.removeMediaItem(index)
    }

    fun swipeRemoveItem(key: Any): Boolean {
        val player = player ?: return false
        if (isReordering || !canEditQueue) return false
        val current = player.currentTimeline
        val index = current.indexOfQueueKey(key)
        if (index <= player.currentMediaItemIndex || index <= 0 ||
            current.windowCount <= 1
        ) {
            return false
        }

        val window = Timeline.Window()
        val item = current.getWindow(
            index,
            window,
        ).mediaItem
        val previousKey = current.getWindow(
            index - 1,
            window,
        ).mediaItem.playlistQueueKey
        val nextKey = if (index + 1 < current.windowCount) {
            current.getWindow(
                index + 1,
                window,
            ).mediaItem.playlistQueueKey
        } else {
            null
        }
        player.removeMediaItem(index)
        removedQueueItem = RemovedQueueItem(
            item,
            previousKey,
            nextKey,
            deadline = SystemClock.elapsedRealtime() + QueueRemovalUndoDurationMillis,
        )
        return true
    }

    fun undoQueueRemoval() {
        val item = removedQueueItem ?: return
        val player = player ?: return
        if (isReordering || !canEditQueue) return
        removedQueueItem = null

        val current = player.currentTimeline
        val nextIndex = current.indexOfQueueKey(item.nextKey)
        val previousIndex = current.indexOfQueueKey(item.previousKey)
        if (current.indexOfQueueKey(item.mediaItem.playlistQueueKey) >= 0) return
        if (nextIndex >= 0) {
            player.addMediaItem(
                nextIndex,
                item.mediaItem,
            )
        } else if (previousIndex >= 0) {
            player.addMediaItem(
                previousIndex + 1,
                item.mediaItem,
            )
        }
    }

    internal fun expireQueueRemoval(item: RemovedQueueItem) {
        if (removedQueueItem === item) removedQueueItem = null
    }

    fun seekToItem(index: Int) {
        if (preview != null || index !in 0 until timeline.windowCount) return
        if (player?.currentMediaItemIndex == index) return
        player?.seekToDefaultPosition(index)
    }

    fun getMediaItemAt(index: Int): MediaItem {
        val move = preview
        val displayedTimeline = move?.timeline ?: timeline
        val originalIndex = move?.originalIndexFor(index) ?: index
        return displayedTimeline.getWindow(
            originalIndex,
            Timeline.Window(),
        ).mediaItem
    }
}

internal const val QueueRemovalUndoDurationMillis = 4_000L

internal class RemovedQueueItem(
    val mediaItem: MediaItem,
    val previousKey: Any,
    val nextKey: Any?,
    val deadline: Long,
)

@UnstableApi
private fun Timeline.indexOfQueueKey(key: Any?): Int {
    if (key == null) return -1
    val window = Timeline.Window()
    return (0 until windowCount).firstOrNull {
        getWindow(
            it,
            window,
        ).mediaItem.playlistQueueKey ==
            key
    }
        ?: -1
}

@UnstableApi
private data class QueueMove(val timeline: Timeline, val fromIndex: Int, val toIndex: Int) {
    fun originalIndexFor(index: Int): Int = when {
        index == toIndex -> fromIndex
        fromIndex < toIndex && index in fromIndex until toIndex -> index + 1
        fromIndex > toIndex && index in (toIndex + 1)..fromIndex -> index - 1
        else -> index
    }

    fun canApplyTo(current: Timeline): Boolean {
        if (timeline === current) return true
        if (timeline.windowCount != current.windowCount) return false

        // A refreshed timeline can still have the same queue order. Check only the affected rows.
        val before = Timeline.Window()
        val after = Timeline.Window()
        return (
            minOf(
                fromIndex,
                toIndex,
            )..maxOf(
                fromIndex,
                toIndex,
            )
            ).all { index ->
            timeline.getWindow(
                index,
                before,
            ).mediaItem.playlistQueueKey ==
                current.getWindow(
                    index,
                    after,
                ).mediaItem.playlistQueueKey
        }
    }
}
