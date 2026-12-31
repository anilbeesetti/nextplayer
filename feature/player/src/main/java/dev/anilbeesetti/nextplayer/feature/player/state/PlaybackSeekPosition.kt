package dev.anilbeesetti.nextplayer.feature.player.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.state.ProgressStateWithTickInterval
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@UnstableApi
@Composable
internal fun rememberPlaybackSeekPosition(player: Player?, mediaId: String?): PlaybackSeekPosition {
    val scope = rememberCoroutineScope { Dispatchers.Main.immediate }
    val state = remember(
        player,
        mediaId,
    ) {
        PlaybackSeekPosition(
            player,
            scope,
        )
    }
    LaunchedEffect(state) { state.observe() }
    return state
}

@UnstableApi
@Stable
internal class PlaybackSeekPosition(private val player: Player?, scope: CoroutineScope) {
    private val progress = ProgressStateWithTickInterval(
        player = player,
        tickIntervalMs = 16,
        scope = scope,
    )
    private var pendingSeek by mutableStateOf<PendingSeek?>(null)

    val durationMs: Long get() = progress.durationMs
    val positionMs: Long get() = pendingSeek?.targetMs ?: progress.currentPositionMs

    fun seekTo(positionMs: Long) {
        val player = player ?: return
        pendingSeek = PendingSeek(
            targetMs = positionMs,
            previousMs = progress.currentPositionMs,
        )
        player.seekTo(positionMs)
    }

    suspend fun observe(): Unit = coroutineScope {
        launch { progress.observe() }
        snapshotFlow { pendingSeek }.collectLatest { seek ->
            if (seek == null) return@collectLatest
            // Some sessions report the old position until the seek reaches the playback engine.
            withTimeoutOrNull(2_000L) {
                snapshotFlow { progress.currentPositionMs }.first {
                    seek.hasReachedTarget(it)
                }
            }
            if (pendingSeek === seek) pendingSeek = null
        }
    }

    private class PendingSeek(val targetMs: Long, val previousMs: Long) {
        // Allow a small reporting offset without accepting the old sample on a short seek.
        private val toleranceMs = (abs(targetMs - previousMs) / 2).coerceAtMost(250L)

        fun hasReachedTarget(positionMs: Long): Boolean = when {
            abs(positionMs - targetMs) <= toleranceMs -> true
            targetMs > previousMs -> positionMs > targetMs
            else -> positionMs < targetMs
        }
    }
}
