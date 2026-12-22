package dev.anilbeesetti.nextplayer.feature.player.service

import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi

@UnstableApi
internal class ProgressivePlaybackStart {
    private val window = Timeline.Window()
    private var resolvedWindowUid: Any? = null

    fun resolve(player: Player) {
        if (player.currentMediaItem?.rangeProbeUri() == null) {
            resolvedWindowUid = null
            return
        }
        val current = player.currentResolvedWindow(window) ?: return
        if (current.uid == resolvedWindowUid) return
        resolvedWindowUid = current.uid

        // Media3 accepts a start offset against the placeholder timeline before it knows the
        // progressive stream is unseekable.
        if (!current.isSeekable && player.currentPosition > 0L) {
            player.seekToDefaultPosition()
        }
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
    currentResolvedWindow(Timeline.Window())?.isSeekable

@UnstableApi
private fun Player.currentResolvedWindow(window: Timeline.Window): Timeline.Window? {
    val timeline = currentTimeline
    val index = currentMediaItemIndex
    if (index !in 0 until timeline.windowCount) return null
    return timeline.getWindow(
        index,
        window,
    ).takeUnless { it.isPlaceholder }
}
