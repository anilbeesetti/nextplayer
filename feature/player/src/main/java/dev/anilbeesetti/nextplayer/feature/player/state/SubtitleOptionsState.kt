package dev.anilbeesetti.nextplayer.feature.player.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.listen
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import dev.anilbeesetti.nextplayer.feature.player.extensions.copy
import dev.anilbeesetti.nextplayer.feature.player.extensions.subtitleDelayMilliseconds
import dev.anilbeesetti.nextplayer.feature.player.extensions.subtitleSpeed
import dev.anilbeesetti.nextplayer.feature.player.service.setSubtitleDelayMilliseconds
import dev.anilbeesetti.nextplayer.feature.player.service.setSubtitleSpeed
import io.github.anilbeesetti.nextlib.media3ext.renderer.subtitleDelayMilliseconds
import io.github.anilbeesetti.nextlib.media3ext.renderer.subtitleSpeed
import kotlin.math.roundToInt

@UnstableApi
@Composable
fun rememberSubtitleOptionsState(
    player: Player,
    onEvent: (SubtitleOptionsEvent) -> Unit = {},
): SubtitleOptionsState {
    val currentOnEvent by rememberUpdatedState(onEvent)
    val subtitleOptionsState = remember(player) {
        SubtitleOptionsState(
            player = player,
            onEvent = { currentOnEvent(it) },
        )
    }
    LaunchedEffect(key1 = player) { subtitleOptionsState.observe() }
    return subtitleOptionsState
}

@Stable
class SubtitleOptionsState(
    private val player: Player,
    private val onEvent: (SubtitleOptionsEvent) -> Unit = {},
) {

    var delayMilliseconds: Long by mutableLongStateOf(value = 0L)
        private set

    var speedMultiplier: Float by mutableFloatStateOf(value = 1f)
        private set

    private var pendingDelay: SubtitleOptionsEvent.DelayChanged? = null

    fun stepDelay(amountMillis: Long) {
        val item = player.currentMediaItem ?: return
        val delay = delayMilliseconds + amountMillis
        val applied = applyDelay(
            delayMillis = delay,
            save = false,
        )
        if (applied) {
            pendingDelay = SubtitleOptionsEvent.DelayChanged(
                mediaItem = item,
                delay = delay,
            )
        }
    }

    fun finishDelayAdjustment() {
        val pending = pendingDelay ?: return
        pendingDelay = null
        when (player) {
            is MediaController -> player.setSubtitleDelayMilliseconds(
                delayMillis = pending.delay,
                save = true,
                mediaId = pending.mediaItem.mediaId,
            )

            is ExoPlayer -> {
                val index = (0 until player.mediaItemCount).firstOrNull {
                    player.getMediaItemAt(it).mediaId == pending.mediaItem.mediaId
                }
                if (index != null) {
                    val updatedItem = player.getMediaItemAt(index).copy(
                        subtitleDelayMilliseconds = pending.delay,
                    )
                    player.replaceMediaItem(
                        index,
                        updatedItem,
                    )
                }
            }
        }
        onEvent(pending)
    }

    fun stepSpeed(steps: Int) {
        val speedInThousandths = (speedMultiplier * 1_000).roundToInt()
        setSpeed((speedInThousandths + steps) / 1_000f)
    }

    fun setDelay(delayMillis: Long) {
        finishDelayAdjustment()
        if (delayMilliseconds == delayMillis) return
        val applied = applyDelay(
            delayMillis = delayMillis,
            save = true,
        )
        if (!applied) return
        val item = player.currentMediaItem ?: return
        onEvent(
            SubtitleOptionsEvent.DelayChanged(
                mediaItem = item,
                delay = delayMillis,
            ),
        )
    }

    private fun applyDelay(delayMillis: Long, save: Boolean): Boolean {
        when (player) {
            is MediaController -> player.setSubtitleDelayMilliseconds(
                delayMillis = delayMillis,
                save = save,
            )

            is ExoPlayer -> {
                player.subtitleDelayMilliseconds = delayMillis
                val item = player.currentMediaItem
                if (save && item != null) {
                    player.replaceMediaItem(
                        player.currentMediaItemIndex,
                        item.copy(subtitleDelayMilliseconds = delayMillis),
                    )
                }
            }

            else -> return false
        }
        delayMilliseconds = delayMillis
        return true
    }

    fun setSpeed(speed: Float) {
        val clampedSpeed = speed.coerceIn(
            minimumValue = 0.1f,
            maximumValue = 10f,
        )
        if (speedMultiplier == clampedSpeed) return
        when (player) {
            is MediaController -> player.setSubtitleSpeed(speed = clampedSpeed)
            is ExoPlayer -> player.subtitleSpeed = clampedSpeed
            else -> return
        }
        speedMultiplier = clampedSpeed
        updateSpeedMetadataAndSendEvent(clampedSpeed)
    }

    suspend fun observe() {
        updateFromPlayer()
        player.listen { events ->
            if (events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)) {
                finishDelayAdjustment()
                updateFromPlayer()
            }
        }
    }

    private fun updateFromPlayer() {
        when (player) {
            is MediaController -> {
                // The service restores timing from the current item's metadata on transitions.
                val metadata = player.currentMediaItem?.mediaMetadata
                delayMilliseconds = metadata?.subtitleDelayMilliseconds ?: 0L
                speedMultiplier = metadata?.subtitleSpeed ?: 1f
            }

            is ExoPlayer -> {
                delayMilliseconds = player.subtitleDelayMilliseconds
                speedMultiplier = player.subtitleSpeed
            }
        }
    }

    private fun updateSpeedMetadataAndSendEvent(speed: Float) {
        val currentMediaItem = player.currentMediaItem ?: return
        if (player is ExoPlayer) {
            player.replaceMediaItem(
                player.currentMediaItemIndex,
                currentMediaItem.copy(subtitleSpeed = speed),
            )
        }
        onEvent(
            SubtitleOptionsEvent.SpeedChanged(
                mediaItem = currentMediaItem,
                speed = speed,
            ),
        )
    }
}

sealed interface SubtitleOptionsEvent {
    data class DelayChanged(val mediaItem: MediaItem, val delay: Long) : SubtitleOptionsEvent
    data class SpeedChanged(val mediaItem: MediaItem, val speed: Float) : SubtitleOptionsEvent
}
