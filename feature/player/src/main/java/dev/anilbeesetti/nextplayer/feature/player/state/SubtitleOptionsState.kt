package dev.anilbeesetti.nextplayer.feature.player.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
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
import dev.anilbeesetti.nextplayer.feature.player.service.getSubtitleTiming
import dev.anilbeesetti.nextplayer.feature.player.service.setSubtitleDelayMilliseconds
import dev.anilbeesetti.nextplayer.feature.player.service.setSubtitleSpeed
import dev.anilbeesetti.nextplayer.feature.player.service.updateItemMetadata
import io.github.anilbeesetti.nextlib.media3ext.renderer.subtitleDelayMilliseconds
import io.github.anilbeesetti.nextlib.media3ext.renderer.subtitleSpeed
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

internal const val DEFAULT_SUBTITLE_DELAY_MILLISECONDS = 0L
internal const val DEFAULT_SUBTITLE_SPEED = 1f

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

    var delayMilliseconds: Long by mutableLongStateOf(value = DEFAULT_SUBTITLE_DELAY_MILLISECONDS)
        private set

    var speedMultiplier: Float by mutableFloatStateOf(value = DEFAULT_SUBTITLE_SPEED)
        private set

    var isTimingReady: Boolean by mutableStateOf(player !is MediaController)
        private set

    private var pendingSpeed: SubtitleOptionsEvent.SpeedChanged? = null
    private var pendingDelay: SubtitleOptionsEvent.DelayChanged? = null

    fun stepDelay(amountMillis: Long) {
        if (!isTimingReady) return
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

            is ExoPlayer -> player.updateItemMetadata(pending.mediaItem.mediaId) {
                it.copy(subtitleDelayMilliseconds = pending.delay)
            }
        }
        onEvent(pending)
    }

    fun stepSpeed(steps: Int) {
        if (!isTimingReady) return
        val speedInThousandths = (speedMultiplier * 1_000).roundToInt()
        val item = player.currentMediaItem ?: return
        val speed = (speedInThousandths + steps) / 1_000f
        if (applySpeed(
                speed,
                save = false,
            )
        ) {
            pendingSpeed = SubtitleOptionsEvent.SpeedChanged(
                item,
                speedMultiplier,
            )
        }
    }

    fun setDelay(delayMillis: Long) {
        if (!isTimingReady) return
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
                if (save) {
                    player.updateItemMetadata(player.currentMediaItem?.mediaId) {
                        it.copy(subtitleDelayMilliseconds = delayMillis)
                    }
                }
            }

            else -> return false
        }
        delayMilliseconds = delayMillis
        return true
    }

    fun setSpeed(speed: Float) {
        if (!isTimingReady) return
        finishSpeedAdjustment()
        val item = player.currentMediaItem ?: return
        if (applySpeed(
                speed,
                save = true,
            )
        ) {
            onEvent(
                SubtitleOptionsEvent.SpeedChanged(
                    item,
                    speedMultiplier,
                ),
            )
        }
    }

    fun finishSpeedAdjustment() {
        val pending = pendingSpeed ?: return
        pendingSpeed = null
        when (player) {
            is MediaController -> player.setSubtitleSpeed(
                speed = pending.speed,
                mediaId = pending.mediaItem.mediaId,
            )

            is ExoPlayer -> player.updateItemMetadata(pending.mediaItem.mediaId) {
                it.copy(subtitleSpeed = pending.speed)
            }
        }
        onEvent(pending)
    }

    private fun applySpeed(speed: Float, save: Boolean): Boolean {
        val clamped = speed.coerceIn(
            0.1f,
            10f,
        )
        if (speedMultiplier == clamped) return false
        when (player) {
            is MediaController -> player.setSubtitleSpeed(
                clamped,
                save,
            )

            is ExoPlayer -> {
                player.subtitleSpeed = clamped
                if (save) {
                    player.updateItemMetadata(player.currentMediaItem?.mediaId) {
                        it.copy(subtitleSpeed = clamped)
                    }
                }
            }

            else -> return false
        }
        speedMultiplier = clamped
        return true
    }

    suspend fun observe(): Unit = coroutineScope {
        var refresh: Job? = null
        fun refreshTiming() {
            refresh?.cancel()
            val metadata = player.currentMediaItem?.mediaMetadata
            when (player) {
                is ExoPlayer -> {
                    delayMilliseconds = player.subtitleDelayMilliseconds
                    speedMultiplier = player.subtitleSpeed
                }

                is MediaController -> {
                    isTimingReady = false
                    refresh = launch {
                        val timing = player.getSubtitleTiming()
                        delayMilliseconds =
                            timing?.first ?: metadata?.subtitleDelayMilliseconds ?: 0L
                        speedMultiplier = timing?.second ?: metadata?.subtitleSpeed ?: 1f
                        isTimingReady = true
                    }
                }

                else -> {
                    delayMilliseconds = metadata?.subtitleDelayMilliseconds ?: 0L
                    speedMultiplier = metadata?.subtitleSpeed ?: 1f
                }
            }
        }

        refreshTiming()
        player.listen { events ->
            if (events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)) {
                finishDelayAdjustment()
                finishSpeedAdjustment()
                refreshTiming()
            }
        }
    }
}

sealed interface SubtitleOptionsEvent {
    data class DelayChanged(val mediaItem: MediaItem, val delay: Long) : SubtitleOptionsEvent
    data class SpeedChanged(val mediaItem: MediaItem, val speed: Float) : SubtitleOptionsEvent
}
