package dev.anilbeesetti.nextplayer.feature.player.state

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.Player
import androidx.media3.common.listen
import dev.anilbeesetti.nextplayer.feature.player.extensions.toggleSystemBars
import kotlin.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun rememberControlsVisibilityState(player: Player, hideAfter: Duration): ControlsVisibilityState =
    key(player) {
        val activity = LocalActivity.current
        val coroutineScope = rememberCoroutineScope()
        val controlsVisibilityState = remember {
            ControlsVisibilityState(
                player = player,
                hideAfter = hideAfter,
                scope = coroutineScope,
            )
        }
        LaunchedEffect(key1 = player) { controlsVisibilityState.observe() }
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
            controlsVisibilityState.restartAutoHideIfPlaying()
        }
        LaunchedEffect(
            controlsVisibilityState.controlsVisible,
            controlsVisibilityState.controlsLocked,
        ) {
            if (controlsVisibilityState.controlsLocked) {
                activity?.toggleSystemBars(showBars = false)
                return@LaunchedEffect
            }
            if (controlsVisibilityState.controlsVisible) {
                activity?.toggleSystemBars(showBars = true)
            } else {
                activity?.toggleSystemBars(showBars = false)
            }
        }
        controlsVisibilityState
    }

@Stable
class ControlsVisibilityState(
    private val player: Player,
    private val hideAfter: Duration,
    private val scope: CoroutineScope,
) {
    private var autoHideControlsJob: Job? = null

    var controlsVisible: Boolean by mutableStateOf(value = true)
        private set

    var controlsLocked: Boolean by mutableStateOf(value = false)
        private set

    fun showControls(duration: Duration = hideAfter) {
        controlsVisible = true
        autoHideControls(duration = duration)
    }

    fun hideControls() {
        autoHideControlsJob?.cancel()
        controlsVisible = false
    }

    fun toggleControlsVisibility() {
        if (controlsVisible) {
            hideControls()
        } else {
            showControls()
        }
    }

    fun lockControls() {
        controlsLocked = true
    }

    fun unlockControls() {
        controlsLocked = false
        showControls()
    }

    internal fun restartAutoHideIfPlaying() {
        if (controlsVisible && player.isPlaying) autoHideControls()
    }

    suspend fun observe() {
        // An already-playing session will not emit another is-playing event on attachment.
        restartAutoHideIfPlaying()
        player.listen { events ->
            if (events.contains(Player.EVENT_IS_PLAYING_CHANGED)) {
                restartAutoHideIfPlaying()
            }
        }
    }

    private fun autoHideControls(duration: Duration = hideAfter) {
        autoHideControlsJob?.cancel()
        if (duration <= Duration.ZERO) return
        autoHideControlsJob = scope.launch {
            delay(duration = duration)
            if (player.isPlaying) {
                controlsVisible = false
            }
        }
    }
}
