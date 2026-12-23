package dev.anilbeesetti.nextplayer.feature.player.cast

import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.DeviceInfo
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dev.anilbeesetti.cast.CastIdleReason
import dev.anilbeesetti.cast.CastMediaStatus
import dev.anilbeesetti.cast.CastPlaybackState
import dev.anilbeesetti.cast.CastSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@UnstableApi
internal class DirectCastPlayer(
    private val mediaItem: MediaItem,
    fallbackDuration: Long,
    startPosition: Long,
    private val channel: CastSession,
    private val scope: CoroutineScope,
    startPlaying: Boolean,
    private val onFailure: (Exception) -> Unit,
) : SimpleBasePlayer(Looper.getMainLooper()) {
    private val uid = Any()
    private var playbackState = Player.STATE_BUFFERING
    private var playing = startPlaying
    private var position = startPosition
    private var updatedAt = SystemClock.elapsedRealtime()
    private var duration = fallbackDuration
    private var replayPosition: Long? = null
    private var released = false
    private val commandDispatcher = Dispatchers.IO.limitedParallelism(1)

    fun update(status: CastMediaStatus) {
        status.positionMs?.let { position = it }
        status.durationMs?.let { duration = it }
        if (status.idleReason == CastIdleReason.FINISHED) {
            if (playbackState != Player.STATE_ENDED) replayPosition = null
            if (duration >= 0) position = replayPosition ?: duration
        }
        updatedAt = SystemClock.elapsedRealtime()
        playing =
            status.state == CastPlaybackState.PLAYING ||
            (
                status.state in setOf(
                    CastPlaybackState.BUFFERING,
                    CastPlaybackState.LOADING,
                ) &&
                    playing
                )
        playbackState = when (status.state) {
            CastPlaybackState.BUFFERING, CastPlaybackState.LOADING -> Player.STATE_BUFFERING

            CastPlaybackState.IDLE -> if (status.idleReason ==
                CastIdleReason.FINISHED
            ) {
                Player.STATE_ENDED
            } else {
                Player.STATE_IDLE
            }

            else -> Player.STATE_READY
        }
        if (status.idleReason == CastIdleReason.ERROR) {
            onFailure(java.io.IOException("The receiver rejected the video"))
            return
        }
        invalidateState()
    }

    override fun getState(): State {
        val base = position
        val time = updatedAt
        val advancing = playing && playbackState == Player.STATE_READY
        val bound = duration.takeIf { it >= 0 } ?: Long.MAX_VALUE
        return State.Builder()
            .setAvailableCommands(COMMANDS)
            .setDeviceInfo(DEVICE)
            .setPlaylist(
                listOf(
                    MediaItemData.Builder(uid).setMediaItem(mediaItem).setIsSeekable(true)
                        .setDurationUs(
                            if (duration >=
                                0
                            ) {
                                duration * 1000
                            } else {
                                C.TIME_UNSET
                            },
                        ).build(),
                ),
            )
            .setCurrentMediaItemIndex(0)
            .setContentPositionMs {
                (
                    base +
                        if (advancing) SystemClock.elapsedRealtime() - time else 0
                    ).coerceAtMost(bound)
            }
            .setPlaybackState(playbackState)
            .setPlayWhenReady(
                playing,
                Player.PLAY_WHEN_READY_CHANGE_REASON_REMOTE,
            )
            .build()
    }

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
        if (playWhenReady && playbackState == Player.STATE_ENDED) {
            val requestedPosition = replayPosition ?: 0L
            playing = true
            return send { replay(requestedPosition) }
        }
        position = currentPosition
        updatedAt = SystemClock.elapsedRealtime()
        playing = playWhenReady
        return send { if (playWhenReady) play() else pause() }
    }

    override fun handleSeek(
        mediaItemIndex: Int,
        positionMs: Long,
        seekCommand: Int,
    ): ListenableFuture<*> {
        position = positionMs.coerceAtLeast(0)
        updatedAt = SystemClock.elapsedRealtime()
        val requestedPosition = position
        if (playbackState == Player.STATE_ENDED) {
            replayPosition = requestedPosition
            invalidateState()
            return Futures.immediateVoidFuture()
        }
        return send { seekTo(requestedPosition) }
    }

    override fun handleStop(): ListenableFuture<*> = send { stop() }

    override fun handleRelease(): ListenableFuture<*> {
        released = true
        return Futures.immediateVoidFuture()
    }

    private fun send(command: CastSession.() -> Unit): ListenableFuture<*> {
        scope.launch {
            try {
                if (!released) {
                    withContext(commandDispatcher) { command(channel) }
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                if (!released) onFailure(error)
            }
        }
        return Futures.immediateVoidFuture()
    }

    companion object {
        private val DEVICE = DeviceInfo.Builder(DeviceInfo.PLAYBACK_TYPE_REMOTE).build()
        private val COMMANDS = Player.Commands.Builder().addAll(
            Player.COMMAND_PLAY_PAUSE,
            Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
            Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
            Player.COMMAND_GET_TIMELINE,
            Player.COMMAND_GET_METADATA,
            Player.COMMAND_STOP,
            Player.COMMAND_RELEASE,
        ).build()
    }
}
