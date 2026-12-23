package dev.anilbeesetti.nextplayer.feature.player.cast

import android.content.Context
import android.util.Log
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlayer
import com.google.common.net.InetAddresses
import dev.anilbeesetti.cast.CastMedia
import dev.anilbeesetti.cast.CastSession
import dev.anilbeesetti.nextplayer.feature.player.extensions.seekToExactPosition
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackConnection
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackPresentation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@UnstableApi
internal class PlaybackOutput(
    private val context: Context,
    private val localPlayer: ExoPlayer,
    private val onPlayerChanged: (Player) -> Unit,
    private val onPresentationChanged: (PlaybackPresentation) -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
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
        val channel = CastSession(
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
                    val localAddress = channel.open()
                    val host = checkNotNull(localAddress.hostAddress).substringBefore('%').let {
                        if (':' in it) "[$it]" else it
                    }
                    ensureActive()
                    val url = server.register(
                        configuration.uri,
                        mime,
                        host,
                    )
                    ensureActive()
                    channel.load(
                        CastMedia(
                            url,
                            mime,
                            item.mediaMetadata.title?.toString(),
                        ),
                        positionMs = position,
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
                onPlayerChanged(remote)
                onPresentationChanged(
                    PlaybackPresentation(
                        PlaybackConnection.CAST,
                        device.name,
                    ),
                )
                if (transfer.wasPlaying) remote.play()
                while (active === transfer) {
                    val next = withContext(Dispatchers.IO) { channel.readStatus() }
                    if (active === transfer) remote.update(next)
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

    fun stop() {
        resumeAfterFailure = false
        endTransfer(resume = false)
        onPresentationChanged(PlaybackPresentation())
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

    fun release() {
        endTransfer(resume = false)
        scope.cancel()
    }

    private fun fail(transfer: Transfer, error: Exception) {
        Log.w(
            "NextPlayerCast",
            "Direct Cast session failed",
            error,
        )
        val remote = transfer.player
        resumeAfterFailure = remote?.playWhenReady ?: transfer.wasPlaying
        endTransfer(resume = false)
        onPresentationChanged(
            PlaybackPresentation(
                PlaybackConnection.LOST,
                transfer.device.name,
            ),
        )
    }

    private fun endTransfer(resume: Boolean) {
        val transfer = active ?: return
        active = null
        transfer.reader?.cancel()
        val remote = transfer.player
        val shouldPlay = remote?.playWhenReady ?: transfer.wasPlaying
        if (remote != null) {
            localPlayer.seekToExactPosition(remote.currentPosition)
            onPlayerChanged(localPlayer)
            remote.release()
        }
        localPlayer.playWhenReady = resume && shouldPlay
        // Close even if the service scope is released immediately afterwards.
        scope.launch(Dispatchers.IO + NonCancellable) {
            runCatching { transfer.channel.disconnect() }
        }
    }

    private class Transfer(
        val device: CastEndpoint,
        val channel: CastSession,
        val wasPlaying: Boolean,
        var reader: Job? = null,
        var player: DirectCastPlayer? = null,
    )
}
