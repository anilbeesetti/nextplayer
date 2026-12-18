package dev.anilbeesetti.nextplayer.feature.player.cast

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.media3.common.Player
import androidx.media3.common.PlayerTransferState
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlayer
import com.google.common.net.InetAddresses
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackConnection
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackPresentation
import dev.anilbeesetti.nextplayer.feature.player.service.playbackTransferState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@UnstableApi
internal class PlaybackOutput(
    private val context: Context,
    private val localPlayer: ExoPlayer,
    autoplay: () -> Boolean,
    private val onPresentationChanged: (PlaybackPresentation) -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val switchablePlayer = CastOutputPlayer(localPlayer)
    val player: Player = switchablePlayer
    val hasPendingPlayback: Boolean get() = active != null && active?.player == null
    private var active: Transfer? = null
    private var lastDevice: CastEndpoint? = null
    private var resumeAfterFailure = false

    fun connect(device: CastEndpoint): Boolean {
        if (device == active?.device) return true
        endTransfer(resume = true)
        val item = localPlayer.currentMediaItem ?: return false
        val configuration = item.localConfiguration ?: return false
        val mime = configuration.mimeType?.takeIf { it.startsWith("video/") }
            ?: runCatching { context.contentResolver.getType(configuration.uri) }.getOrNull()
                ?.takeIf { it.startsWith("video/") }
            ?: "video/mp4"
        val address = InetAddresses.forString(device.host)
        val channel = CastV2Channel(
            context,
            address,
            device.port,
        )
        val server = LocalCastServer(
            context,
            DefaultDataSource.Factory(context),
        )
        val transfer = Transfer(
            device,
            channel,
            localPlayer.playWhenReady || resumeAfterFailure,
        )
        resumeAfterFailure = false
        active = transfer
        lastDevice = device
        val position = localPlayer.currentPosition
        localPlayer.pause()
        onPresentationChanged(
            PlaybackPresentation(
                PlaybackConnection.CONNECTING,
                device.name,
                mediaItem = item,
                position = position,
            ),
        )
        transfer.reader = scope.launch {
            try {
                val status = withContext(Dispatchers.IO) {
                    channel.open()
                    ensureActive()
                    val url = server.register(
                        configuration.uri,
                        mime,
                        channel.localHost,
                    )
                    ensureActive()
                    channel.load(
                        url,
                        mime,
                        item.mediaMetadata.title?.toString(),
                        position,
                        autoplay = false,
                    )
                }
                if (active !== transfer) return@launch
                val remote = DirectCastPlayer(
                    item,
                    localPlayer.duration,
                    position,
                    channel,
                    scope,
                ) {
                    if (active === transfer) {
                        fail(
                            transfer,
                            it,
                        )
                    }
                }
                remote.update(status)
                if (active !== transfer) {
                    remote.release()
                    return@launch
                }
                transfer.player = remote
                switchablePlayer.switchTo(remote)
                onPresentationChanged(
                    PlaybackPresentation(
                        PlaybackConnection.CAST,
                        device.name,
                    ),
                )
                if (transfer.wasPlaying) remote.play()
                transfer.heartbeat = scope.launch(Dispatchers.IO) {
                    try {
                        while (true) {
                            delay(5_000)
                            channel.ping()
                            channel.command("GET_STATUS")
                        }
                    } catch (error: Exception) {
                        if (error is CancellationException) throw error
                        withContext(Dispatchers.Main.immediate) {
                            if (active === transfer) {
                                fail(
                                    transfer,
                                    error,
                                )
                            }
                        }
                    }
                }
                while (active === transfer) {
                    val next = withContext(Dispatchers.IO) { channel.readStatus() }
                    if (active === transfer && next != null) remote.update(next)
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                if (active === transfer) {
                    fail(
                        transfer,
                        error,
                    )
                }
            } finally {
                withContext(NonCancellable + Dispatchers.IO) { server.stop() }
            }
        }
        return true
    }

    fun showCastArtwork(mediaId: String, uri: Uri) = Unit
    fun onNewQueue() {
        resumeAfterFailure = false
        endTransfer(resume = false)
    }
    fun onQueueReady(mediaId: String? = null, pendingState: PlayerTransferState? = null) =
        onPresentationChanged(PlaybackPresentation())

    fun onStop() {
        resumeAfterFailure = false
        val wasTransferring = active != null
        endTransfer(resume = false)
        if (wasTransferring) {
            localPlayer.clearMediaItems()
            localPlayer.stop()
        }
        onPresentationChanged(PlaybackPresentation(PlaybackConnection.STOPPED))
    }

    fun cancelConnection() {
        endTransfer(resume = true)
        if (resumeAfterFailure) localPlayer.play()
        resumeAfterFailure = false
        onPresentationChanged(PlaybackPresentation())
    }

    fun retry() {
        lastDevice?.let(::connect)
    }

    fun playOnPhone() = cancelConnection()

    fun snapshotForPhone(): PlayerTransferState {
        val remote = active?.player ?: return playbackTransferState(localPlayer)
        return playbackTransferState(localPlayer).buildUpon()
            .setCurrentPosition(remote.currentPosition)
            .setPlayWhenReady(remote.playWhenReady)
            .build()
    }

    fun restoreOnPhone(state: PlayerTransferState) {
        resumeAfterFailure = false
        endTransfer(resume = false)
        state.setToPlayer(localPlayer)
        localPlayer.prepare()
        onPresentationChanged(PlaybackPresentation())
    }

    fun release() {
        endTransfer(resume = false)
        scope.cancel()
        switchablePlayer.release()
    }

    private fun fail(transfer: Transfer, error: Exception) {
        Log.w(
            "NextPlayerCast",
            "Direct Cast session failed",
            error,
        )
        val remote = transfer.player
        val position = remote?.currentPosition ?: localPlayer.currentPosition
        resumeAfterFailure = remote?.playWhenReady ?: transfer.wasPlaying
        endTransfer(resume = false)
        onPresentationChanged(
            PlaybackPresentation(
                PlaybackConnection.LOST,
                transfer.device.name,
                mediaItem = localPlayer.currentMediaItem,
                position = position,
            ),
        )
    }

    private fun endTransfer(resume: Boolean) {
        val transfer = active ?: return
        active = null
        transfer.reader?.cancel()
        transfer.heartbeat?.cancel()
        val remote = transfer.player
        val shouldPlay = remote?.playWhenReady ?: transfer.wasPlaying
        if (remote != null) {
            localPlayer.seekTo(remote.currentPosition)
            switchablePlayer.switchTo(localPlayer)
            remote.release()
        }
        localPlayer.playWhenReady = resume && shouldPlay
        // Close even if the service scope is released immediately afterwards.
        scope.launch(Dispatchers.IO + NonCancellable) {
            try {
                runCatching { transfer.channel.stopReceiver() }
            } finally {
                runCatching { transfer.channel.close() }
            }
        }
    }

    private class Transfer(
        val device: CastEndpoint,
        val channel: CastV2Channel,
        val wasPlaying: Boolean,
        var reader: Job? = null,
        var heartbeat: Job? = null,
        var player: DirectCastPlayer? = null,
    )
}
