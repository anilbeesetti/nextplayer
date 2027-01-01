package dev.anilbeesetti.nextplayer.feature.player.state

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.state.observeState
import dev.anilbeesetti.nextplayer.feature.player.service.QueueNeighbors
import dev.anilbeesetti.nextplayer.feature.player.service.editShuffledQueue
import dev.anilbeesetti.nextplayer.feature.player.service.shuffledIndices
import dev.anilbeesetti.nextplayer.feature.player.utils.playlistQueueKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@UnstableApi
@Composable
fun rememberPlaylistState(player: Player): PlaylistState {
    val playlistState = remember(player) { PlaylistState(player = player) }
    LaunchedEffect(key1 = player) {
        withContext(Dispatchers.Main.immediate) { playlistState.observe() }
    }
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
    val isMovePending: Boolean get() = preview?.committed == true

    var canEditQueue by mutableStateOf(false)
        private set

    private var shuffledOrder by mutableStateOf<List<Int>?>(null)
    val isShuffled: Boolean get() = shuffledOrder != null

    private var timeline: Timeline by mutableStateOf(Timeline.EMPTY)
        private set

    var currentMediaItemIndex by mutableIntStateOf(C.INDEX_UNSET)
        private set

    // A MediaController can temporarily display the same item more than once before the service
    // supplies stable queue IDs. Use occurrence keys for those windows.
    private val rowKeys by derivedStateOf {
        val occurrences = mutableMapOf<Any, Int>()
        val window = Timeline.Window()
        List(timeline.windowCount) { index ->
            val key = timeline.getWindow(
                index,
                window,
            ).mediaItem.playlistQueueKey
            val occurrence = occurrences.getOrDefault(
                key,
                0,
            )
            occurrences[key] = occurrence + 1
            "${if (key is Long) "playlist" else "media"}:$key:$occurrence"
        }
    }

    fun getRowKey(index: Int): String {
        val move = preview
        return if (move != null) {
            move.rowKeys[move.physicalIndexFor(index)]
        } else {
            rowKeys[shuffledOrder?.get(index) ?: index]
        }
    }

    val currentRowKey: String?
        get() = rowKeys.getOrNull(currentMediaItemIndex)

    val mediaItemCount: Int
        get() = (preview?.timeline ?: timeline).windowCount

    val currentQueueIndex: Int
        get() = shuffledOrder?.indexOf(currentMediaItemIndex) ?: currentMediaItemIndex

    // Swipe eligibility follows the committed order so reordering keeps the gesture attached.
    fun isUpcomingItem(index: Int): Boolean =
        (preview?.originalIndexFor(index) ?: index) > currentQueueIndex

    val currentMediaItemKey: Any?
        get() = if (currentMediaItemIndex in 0 until timeline.windowCount) {
            timeline.getWindow(
                currentMediaItemIndex,
                Timeline.Window(),
            ).mediaItem.playlistQueueKey
        } else {
            null
        }

    private var currentDuration by mutableLongStateOf(C.TIME_UNSET)

    var playlistMetadata: MediaMetadata by mutableStateOf(MediaMetadata.EMPTY)
        private set

    private val playerStateObserver = player?.observeState(
        Player.EVENT_PLAYBACK_STATE_CHANGED,
        Player.EVENT_MEDIA_METADATA_CHANGED,
        Player.EVENT_TIMELINE_CHANGED,
        Player.EVENT_POSITION_DISCONTINUITY,
        Player.EVENT_MEDIA_ITEM_TRANSITION,
        Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
        Player.EVENT_PLAYLIST_METADATA_CHANGED,
        Player.EVENT_AVAILABLE_COMMANDS_CHANGED,
    ) { player ->
        canGetTimeline = player.isCommandAvailable(Player.COMMAND_GET_TIMELINE)
        canGetMetadata = player.isCommandAvailable(Player.COMMAND_GET_METADATA)
        canEditQueue =
            canGetTimeline && player.isCommandAvailable(Player.COMMAND_CHANGE_MEDIA_ITEMS)

        playlistMetadata = if (canGetMetadata) player.playlistMetadata else MediaMetadata.EMPTY
        val updatedTimeline = if (canGetTimeline) player.currentTimeline else Timeline.EMPTY
        val shuffleEnabled = canGetTimeline && player.shuffleModeEnabled
        if (timeline !== updatedTimeline || isShuffled != shuffleEnabled) {
            val updatedOrder = if (shuffleEnabled) updatedTimeline.shuffledIndices() else null
            val sameOrder = preview?.matchesOriginalOrder(
                updatedTimeline,
                updatedOrder,
            )
            if (sameOrder == false) cancelMove()
            shuffledOrder = updatedOrder
            timeline = updatedTimeline
        }
        currentMediaItemIndex =
            if (canGetTimeline) player.currentMediaItemIndex else C.INDEX_UNSET
    }

    suspend fun observe() {
        val observer = playerStateObserver ?: return
        coroutineScope {
            launch {
                snapshotFlow { preview?.takeIf { it.committed } }.collectLatest { move ->
                    if (move != null) {
                        // A rejected or lost session command may never publish a new timeline.
                        delay(2_000)
                        if (preview === move) cancelMove()
                    }
                }
            }
            observer.observe()
        }
    }

    fun previewMove(fromIndex: Int, toIndex: Int): Boolean {
        if (isMovePending ||
            player?.isCommandAvailable(Player.COMMAND_CHANGE_MEDIA_ITEMS) != true
        ) {
            return false
        }
        if (fromIndex == toIndex || fromIndex !in 0 until mediaItemCount ||
            toIndex !in 0 until mediaItemCount
        ) {
            return false
        }

        val move = preview
        if (move != null && fromIndex != move.toIndex) return false
        preview = if (move == null) {
            QueueMove(
                timeline = timeline,
                shuffledOrder = shuffledOrder,
                rowKeys = rowKeys,
                fromIndex = fromIndex,
                toIndex = toIndex,
            )
        } else {
            move.copy(toIndex = toIndex)
        }
        return true
    }

    fun commitMove() {
        val move = preview ?: return
        if (move.committed) return
        val player = player ?: return
        if (move.fromIndex == move.toIndex ||
            !player.isCommandAvailable(Player.COMMAND_GET_TIMELINE) ||
            !player.isCommandAvailable(Player.COMMAND_CHANGE_MEDIA_ITEMS)
        ) {
            cancelMove()
            return
        }
        val current = player.currentTimeline
        val currentOrder = if (player.shuffleModeEnabled) current.shuffledIndices() else null
        if (!move.matchesOriginalOrder(
                current,
                currentOrder,
            )
        ) {
            cancelMove()
            return
        }
        // Keep drawing the dropped order until the player publishes the new timeline.
        preview = move.copy(committed = true)
        if (move.shuffledOrder != null) {
            player.editShuffledQueue(
                key = move.keyAt(move.toIndex),
                neighbors = QueueNeighbors(
                    previous = (move.toIndex - 1).takeIf { it >= 0 }?.let(move::keyAt),
                    next = (move.toIndex + 1).takeIf {
                        it < move.timeline.windowCount
                    }?.let(move::keyAt),
                ),
            )
        } else {
            player.moveMediaItem(
                move.fromIndex,
                move.toIndex,
            )
        }
    }

    fun cancelMove() {
        preview = null
    }

    fun removeItem(index: Int) {
        if (preview != null || index !in 0 until timeline.windowCount) return
        val player = player ?: return
        val current = player.currentTimeline
        if (current.windowCount <= 1) return
        val physicalIndex = current.indexOfQueueKey(getMediaItemAt(index).playlistQueueKey)
        if (physicalIndex >= 0) player.removeMediaItem(physicalIndex)
    }

    fun clearExceptCurrentItem() {
        val player = player ?: return
        if (isReordering || !canEditQueue) return
        val current = player.currentMediaItemIndex
        val count = player.mediaItemCount
        if (current !in 0 until count) return
        player.removeMediaItems(
            current + 1,
            count,
        )
        player.removeMediaItems(
            0,
            current,
        )
    }

    fun queueVideoUris(): List<String> = List(mediaItemCount) { index ->
        getMediaItemAt(index).localConfiguration?.uri?.toString()
    }.filterNotNull()

    fun swipeRemoveItem(key: Any): Boolean {
        val player = player ?: return false
        if (isReordering || !canEditQueue) return false
        val current = player.currentTimeline
        val index = current.indexOfQueueKey(key)
        if (index < 0 || current.windowCount <= 1) return false

        val order = if (player.shuffleModeEnabled) current.shuffledIndices() else null
        val queueIndex = order?.indexOf(index) ?: index
        val currentQueueIndex =
            order?.indexOf(player.currentMediaItemIndex) ?: player.currentMediaItemIndex
        if (queueIndex <= currentQueueIndex) return false

        val window = Timeline.Window()
        fun keyAt(physicalIndex: Int?): Any? =
            physicalIndex?.takeIf { it in 0 until current.windowCount }
                ?.let {
                    current.getWindow(
                        it,
                        window,
                    ).mediaItem.playlistQueueKey
                }

        val item = current.getWindow(
            index,
            window,
        ).mediaItem
        val originalNeighbors = QueueNeighbors(
            keyAt(index - 1),
            keyAt(index + 1),
        )
        val shuffledNeighbors = order?.let {
            QueueNeighbors(
                keyAt(it.getOrNull(queueIndex - 1)),
                keyAt(it.getOrNull(queueIndex + 1)),
            )
        }
        player.removeMediaItem(index)
        removedQueueItem = RemovedQueueItem(
            item,
            originalNeighbors,
            shuffledNeighbors,
            deadline = SystemClock.elapsedRealtime() + 4_000,
        )
        return true
    }

    fun undoQueueRemoval() {
        val item = removedQueueItem ?: return
        val player = player ?: return
        if (isReordering || !canEditQueue) return
        removedQueueItem = null

        if (item.shuffledNeighbors != null && player.shuffleModeEnabled) {
            player.editShuffledQueue(
                key = item.mediaItem.playlistQueueKey,
                neighbors = item.shuffledNeighbors,
                restoredItem = item.mediaItem,
                originalNeighbors = item.originalNeighbors,
            )
            return
        }

        val current = player.currentTimeline
        val nextIndex = current.indexOfQueueKey(item.originalNeighbors.next)
        val previousIndex = current.indexOfQueueKey(item.originalNeighbors.previous)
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
        val player = player ?: return
        val physicalIndex = player.currentTimeline.indexOfQueueKey(
            getMediaItemAt(index).playlistQueueKey,
        )
        if (physicalIndex >= 0 && player.currentMediaItemIndex != physicalIndex) {
            player.seekToDefaultPosition(physicalIndex)
        }
    }

    fun getMediaItemAt(index: Int): MediaItem {
        val move = preview
        val displayedTimeline = move?.timeline ?: timeline
        val originalIndex = move?.physicalIndexFor(index) ?: shuffledOrder?.get(index) ?: index
        return displayedTimeline.getWindow(
            originalIndex,
            Timeline.Window(),
        ).mediaItem
    }
}

internal class RemovedQueueItem(
    val mediaItem: MediaItem,
    val originalNeighbors: QueueNeighbors,
    val shuffledNeighbors: QueueNeighbors?,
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
private data class QueueMove(
    val timeline: Timeline,
    val shuffledOrder: List<Int>?,
    val rowKeys: List<String>,
    val fromIndex: Int,
    val toIndex: Int,
    val committed: Boolean = false,
) {
    fun physicalIndexFor(index: Int): Int = physicalIndex(originalIndexFor(index))

    fun keyAt(index: Int): Any = timeline.getWindow(
        physicalIndexFor(index),
        Timeline.Window(),
    ).mediaItem.playlistQueueKey

    private fun physicalIndex(index: Int): Int = shuffledOrder?.get(index) ?: index

    fun originalIndexFor(index: Int): Int = when {
        index == toIndex -> fromIndex
        fromIndex < toIndex && index in fromIndex until toIndex -> index + 1
        fromIndex > toIndex && index in (toIndex + 1)..fromIndex -> index - 1
        else -> index
    }

    fun matchesOriginalOrder(current: Timeline, order: List<Int>?): Boolean {
        if (shuffledOrder != order) return false
        if (timeline === current) return true
        if (timeline.windowCount != current.windowCount) return false

        // Timeline refreshes may change metadata without changing the order.
        val before = Timeline.Window()
        val after = Timeline.Window()
        return (0 until current.windowCount).all { index ->
            timeline.getWindow(
                index,
                before,
            ).mediaItem.playlistQueueKey == current.getWindow(
                index,
                after,
            ).mediaItem.playlistQueueKey
        }
    }
}

internal data class QueueRemovalUndo(
    val item: MediaItem,
    val index: Int,
    val previousKey: String?,
    val nextKey: String?,
    val remainingKeys: Set<String>,
    val deadline: Long,
)
