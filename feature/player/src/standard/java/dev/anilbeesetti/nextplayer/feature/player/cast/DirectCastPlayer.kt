package dev.anilbeesetti.nextplayer.feature.player.cast

import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.DeviceInfo
import androidx.media3.common.ForwardingSimpleBasePlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

@UnstableApi
internal class CastOutputPlayer(localPlayer: Player) : ForwardingSimpleBasePlayer(localPlayer) {
    fun switchTo(player: Player) = setPlayer(player)
}

@UnstableApi
internal class DirectCastPlayer(
    item: MediaItem,
    private val fallbackDuration: Long,
    startPosition: Long,
    private val channel: CastV2Channel,
    private val scope: CoroutineScope,
    private val onFailure: (Exception) -> Unit,
) : SimpleBasePlayer(Looper.getMainLooper()) {
    private val uid = Any()
    private val mediaItem = item
    private var playbackState = Player.STATE_BUFFERING
    private var playing = false
    private var position = startPosition
    private var updatedAt = SystemClock.elapsedRealtime()
    private var duration = fallbackDuration
    private var released = false
    private val commandDispatcher = Dispatchers.IO.limitedParallelism(1)

    fun update(status: JSONObject) {
        val playerState = status.optString("playerState")
        val currentTime = status.optDouble("currentTime")
        if (currentTime.isFinite()) position = (currentTime * 1000).toLong().coerceAtLeast(0)
        val mediaDuration = status.optJSONObject("media")?.optDouble("duration")
        if (mediaDuration != null && mediaDuration.isFinite() && mediaDuration >= 0) {
            duration = (mediaDuration * 1000).toLong()
        }
        updatedAt = SystemClock.elapsedRealtime()
        playing = playerState == "PLAYING" || (playerState == "BUFFERING" && playing)
        playbackState = when (playerState) {
            "BUFFERING", "LOADING" -> Player.STATE_BUFFERING

            "IDLE" -> if (status.optString("idleReason") ==
                "FINISHED"
            ) {
                Player.STATE_ENDED
            } else {
                Player.STATE_IDLE
            }

            else -> Player.STATE_READY
        }
        if (status.optString("idleReason") == "ERROR") {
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
        position = currentPosition
        updatedAt = SystemClock.elapsedRealtime()
        playing = playWhenReady
        return send(if (playWhenReady) "PLAY" else "PAUSE")
    }

    override fun handleSeek(
        mediaItemIndex: Int,
        positionMs: Long,
        seekCommand: Int,
    ): ListenableFuture<*> {
        position = positionMs.coerceAtLeast(0)
        updatedAt = SystemClock.elapsedRealtime()
        return send(
            "SEEK",
            position,
        )
    }

    override fun handleStop(): ListenableFuture<*> = send("STOP")

    override fun handleRelease(): ListenableFuture<*> {
        released = true
        return Futures.immediateVoidFuture()
    }

    private fun send(command: String, position: Long? = null): ListenableFuture<*> {
        scope.launch {
            try {
                if (!released) {
                    withContext(commandDispatcher) {
                        channel.command(
                            command,
                            position,
                        )
                    }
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
            Player.COMMAND_SEEK_TO_DEFAULT_POSITION,
            Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
            Player.COMMAND_GET_TIMELINE,
            Player.COMMAND_GET_METADATA,
            Player.COMMAND_STOP,
            Player.COMMAND_RELEASE,
        ).build()
    }
}
