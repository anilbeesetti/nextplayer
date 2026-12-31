package dev.anilbeesetti.nextplayer.feature.player.service

import android.os.Bundle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ShuffleOrder
import androidx.media3.session.MediaController
import dev.anilbeesetti.nextplayer.feature.player.utils.playlistQueueKey
import kotlin.random.Random

@UnstableApi
internal fun Player.setQueueShuffleEnabled(enabled: Boolean) {
    when (this) {
        is ExoPlayer -> applyQueueShuffle(enabled)

        is MediaController -> {
            val command = CustomCommands.SET_QUEUE_SHUFFLE_ENABLED.sessionCommand
            if (availableSessionCommands.contains(command)) {
                sendCustomCommand(
                    command,
                    Bundle().apply {
                        putBoolean(
                            CustomCommands.QUEUE_SHUFFLE_ENABLED_KEY,
                            enabled,
                        )
                    },
                )
            } else {
                shuffleModeEnabled = enabled
            }
        }

        else -> shuffleModeEnabled = enabled
    }
}

@UnstableApi
internal fun ExoPlayer.applyQueueShuffle(enabled: Boolean) {
    if (enabled == shuffleModeEnabled) return
    val current = currentMediaItemIndex
    val count = mediaItemCount
    if (enabled && count > 1 && current in 0 until count) {
        setShuffleOrder(
            ShuffleOrder.DefaultShuffleOrder(
                shuffledQueueOrder(
                    count,
                    current,
                    currentTimeline.shuffledIndices(),
                ),
                Random.nextLong(),
            ),
        )
    }
    shuffleModeEnabled = enabled
}

internal fun shuffledQueueOrder(
    count: Int,
    current: Int,
    previousOrder: List<Int>,
    random: Random = Random.Default,
): IntArray {
    val upcoming = IntArray(count - 1) { if (it < current) it else it + 1 }
    upcoming.shuffle(random)
    if (upcoming.size > 1 && previousOrder.firstOrNull() == current &&
        upcoming.indices.all { upcoming[it] == previousOrder.getOrNull(it + 1) }
    ) {
        // Avoid repeating the previous permutation when another order is possible.
        val first = upcoming[0]
        val replacement = random.nextInt(
            1,
            upcoming.size,
        )
        upcoming[0] = upcoming[replacement]
        upcoming[replacement] = first
    }
    return intArrayOf(current) + upcoming
}

@UnstableApi
internal fun Timeline.shuffledIndices(): List<Int> = buildList(windowCount) {
    var index = getFirstWindowIndex(true)
    repeat(windowCount) {
        if (index == C.INDEX_UNSET) return@buildList
        add(index)
        index = getNextWindowIndex(
            index,
            Player.REPEAT_MODE_OFF,
            true,
        )
    }
}

internal data class QueueNeighbors(val previous: Any?, val next: Any?)

@UnstableApi
internal fun Player.editShuffledQueue(
    key: Any,
    neighbors: QueueNeighbors,
    restoredItem: MediaItem? = null,
    originalNeighbors: QueueNeighbors? = null,
) {
    val edit = Bundle().apply {
        putString(
            "key",
            key.encodeQueueKey(),
        )
        putString(
            "previous",
            neighbors.previous?.encodeQueueKey(),
        )
        putString(
            "next",
            neighbors.next?.encodeQueueKey(),
        )
        if (restoredItem != null && originalNeighbors != null) {
            putBundle(
                "restored_item",
                restoredItem.toBundleIncludeLocalConfiguration(),
            )
            putString(
                "original_previous",
                originalNeighbors.previous?.encodeQueueKey(),
            )
            putString(
                "original_next",
                originalNeighbors.next?.encodeQueueKey(),
            )
        }
    }
    when (this) {
        is ExoPlayer -> applyShuffledQueueEdit(edit)

        is MediaController -> sendCustomCommand(
            CustomCommands.EDIT_SHUFFLED_QUEUE.sessionCommand,
            edit,
        )
    }
}

@UnstableApi
internal fun Bundle.shuffledQueueRestoredItem(): MediaItem? {
    val item = getBundle("restored_item")?.let(MediaItem::fromBundle) ?: return null
    return if (item.localConfiguration == null) {
        item.buildUpon().setUri(item.mediaId).build()
    } else {
        item
    }
}

@UnstableApi
internal fun ExoPlayer.applyShuffledQueueEdit(
    edit: Bundle,
    restoredItem: MediaItem? = edit.shuffledQueueRestoredItem(),
): Boolean {
    if (!shuffleModeEnabled) return false
    val timeline = currentTimeline
    val window = Timeline.Window()
    val key = edit.getString("key") ?: return false
    val keys = List(timeline.windowCount) { index ->
        timeline.getWindow(
            index,
            window,
        ).mediaItem.playlistQueueKey.encodeQueueKey()
    }
    val order = timeline.shuffledIndices().toMutableList()
    val previous = keys.indexOf(edit.getString("previous"))
    val next = keys.indexOf(edit.getString("next"))
    val existingIndex = keys.indexOf(key)
    if (restoredItem == null) {
        if (!order.remove(existingIndex)) return false
        val destination = queueInsertionIndex(
            order,
            previous,
            next,
        ) ?: return false
        order.add(
            destination,
            existingIndex,
        )
    } else {
        if (existingIndex >= 0) return false
        val destination = queueInsertionIndex(
            order,
            previous,
            next,
        ) ?: return false
        val physicalIndex = queueInsertionIndex(
            keys.indices,
            keys.indexOf(edit.getString("original_previous")),
            keys.indexOf(edit.getString("original_next")),
        ) ?: return false
        if (restoredItem.playlistQueueKey.encodeQueueKey() != key) return false
        addMediaItem(
            physicalIndex,
            restoredItem,
        )
        for (index in order.indices) {
            if (order[index] >= physicalIndex) order[index]++
        }
        order.add(
            destination,
            physicalIndex,
        )
    }
    setShuffleOrder(
        ShuffleOrder.DefaultShuffleOrder(
            order.toIntArray(),
            System.nanoTime(),
        ),
    )
    return true
}

private fun queueInsertionIndex(order: Iterable<Int>, previous: Int, next: Int): Int? {
    val nextPosition = order.indexOf(next)
    if (nextPosition >= 0) return nextPosition
    val previousPosition = order.indexOf(previous)
    return previousPosition.takeIf { it >= 0 }?.plus(1)
}

private fun Any.encodeQueueKey(): String = if (this is Long) "playlist:$this" else "media:$this"
