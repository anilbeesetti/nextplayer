package dev.anilbeesetti.nextplayer.feature.player.state

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.media3.common.Player
import androidx.media3.common.listen
import dev.anilbeesetti.nextplayer.feature.player.extensions.toggleSystemBars
import kotlin.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun rememberControlsVisibilityState(
    player: Player,
    hideAfter: Duration,
    initiallyVisible: Boolean,
    showSystemBarsWithControls: Boolean = true,
    manageSystemBars: Boolean = true,
): ControlsVisibilityState {
    val coroutineScope = rememberCoroutineScope()
    val controlsVisibilityState = remember {
        ControlsVisibilityState(
            player = player,
            hideAfter = hideAfter,
            scope = coroutineScope,
            initiallyVisible = initiallyVisible,
        )
    }
    LaunchedEffect(key1 = player) { controlsVisibilityState.observe() }
    if (manageSystemBars) {
        PlayerSystemBarsEffect(
            showBars = showSystemBarsWithControls && controlsVisibilityState.controlsVisible &&
                !controlsVisibilityState.controlsLocked,
        )
    }
    return controlsVisibilityState
}

@Composable
internal fun PlayerSystemBarsEffect(showBars: Boolean, restoreOnDispose: Boolean = false) {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        ?: LocalActivity.current?.window
        ?: return
    if (restoreOnDispose) {
        DisposableEffect(window) {
            onDispose { window.toggleSystemBars(showBars = true) }
        }
    }
    LaunchedEffect(
        window,
        showBars,
    ) {
        window.toggleSystemBars(showBars = showBars)
    }
}

@Stable
class ControlsVisibilityState(
    private val player: Player,
    private val hideAfter: Duration,
    private val scope: CoroutineScope,
    initiallyVisible: Boolean = true,
) {
    private var autoHideControlsJob: Job? = null
    private var autoHidePaused = false

    var controlsVisible: Boolean by mutableStateOf(value = initiallyVisible)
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

    suspend fun observe() {
        player.listen { events ->
            if (events.contains(Player.EVENT_IS_PLAYING_CHANGED)) {
                if (player.isPlaying) {
                    autoHideControls()
                }
            }
        }
    }

    internal fun setAutoHidePaused(paused: Boolean) {
        autoHidePaused = paused
        if (controlsVisible) autoHideControls()
    }

    private fun autoHideControls(duration: Duration = hideAfter) {
        autoHideControlsJob?.cancel()
        if (autoHidePaused || duration <= Duration.ZERO) return
        autoHideControlsJob = scope.launch {
            delay(duration = duration)
            if (player.isPlaying) {
                controlsVisible = false
            }
        }
    }
}
