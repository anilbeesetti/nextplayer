package dev.anilbeesetti.nextplayer.feature.player.service

import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi

@UnstableApi
internal class ProgressivePlaybackStart {
    private val window = Timeline.Window()
    private var resolvedWindowUid: Any? = null
    private var previousPlaybackState = Player.STATE_IDLE

    fun resolve(player: Player, automaticTransition: Boolean = false) {
        if (player.currentMediaItem?.rangeProbeUri() == null) {
            resolvedWindowUid = null
            return
        }
        val current = player.currentWindow(window) ?: return
        if (automaticTransition) {
            resolvedWindowUid = current.uid
            return
        }
        if (current.isPlaceholder) return
        if (current.uid == resolvedWindowUid) return
        resolvedWindowUid = current.uid

        // Media3 accepts a start offset against the placeholder timeline before it knows the
        // progressive stream is unseekable.
        if (!current.isSeekable && player.currentPosition > 0L) {
            player.seekToDefaultPosition()
        }
    }

    fun onPlaybackStateChanged(player: Player, playbackState: Int) {
        val preparing = previousPlaybackState == Player.STATE_IDLE &&
            playbackState == Player.STATE_BUFFERING
        previousPlaybackState = playbackState
        if (preparing) player.resetUnseekableProgressivePosition()
    }
}

@UnstableApi
internal fun Player.resetUnseekableProgressivePosition() {
    if (currentPosition > 0L && currentMediaItem?.rangeProbeUri() != null &&
        resolvedWindowIsSeekable() == false
    ) {
        seekToDefaultPosition()
    }
}

@UnstableApi
internal fun Player.resolvedWindowIsSeekable(): Boolean? =
    currentWindow(Timeline.Window())?.takeUnless { it.isPlaceholder }?.isSeekable

@UnstableApi
private fun Player.currentWindow(window: Timeline.Window): Timeline.Window? {
    val timeline = currentTimeline
    val index = currentMediaItemIndex
    if (index !in 0 until timeline.windowCount) return null
    return timeline.getWindow(
        index,
        window,
    )
}
