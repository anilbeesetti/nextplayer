package dev.anilbeesetti.nextplayer.feature.player.cast

import android.content.Context
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import com.google.common.net.InetAddresses
import dev.anilbeesetti.cast.CastMedia
import dev.anilbeesetti.cast.CastPlaybackState
import dev.anilbeesetti.cast.CastReceiverFinishedException
import dev.anilbeesetti.cast.CastSession
import dev.anilbeesetti.nextplayer.feature.player.extensions.seekToExactPosition
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackConnection
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackPresentation
import dev.anilbeesetti.nextplayer.feature.player.service.RequestHeadersDataSourceFactory
import dev.anilbeesetti.nextplayer.feature.player.service.containerMimeType
import dev.anilbeesetti.nextplayer.feature.player.utils.apiHeaders
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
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
    private val dataSourceFactory: DataSource.Factory,
    private val localPlayer: ExoPlayer,
    private val onPlayerChanged: (Player) -> Unit,
    private val onPresentationChanged: (PlaybackPresentation) -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var active: Transfer? = null
    private var lastDevice: CastEndpoint? = null
    private var resumeAfterFailure = false

    private var lost = false
    private val localListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            val transfer = active
            if (transfer != null && transfer.player == null &&
                (player.playWhenReady || !transfer.matches(player))
            ) {
                endTransfer(
                    resume = false,
                    keepLocalIntent = true,
                )
                onPresentationChanged(PlaybackPresentation())
            } else if (lost && player.playWhenReady) {
                lost = false
                resumeAfterFailure = false
                onPresentationChanged(PlaybackPresentation())
            }
        }
    }

    init {
        localPlayer.addListener(localListener)
    }

    fun connect(device: CastEndpoint): Boolean {
        if (device == active?.device) return true
        val item = localPlayer.currentMediaItem ?: return false
        val configuration = item.localConfiguration ?: return false
        if (!item.canCastDirectly()) return false
        val mime = item.containerMimeType(context)
            ?.takeUnless { it == "application/octet-stream" } ?: "video/mp4"
        if (!item.canCastDirectly(mime)) return false
        val wasPlaying = active?.let { it.player?.playWhenReady ?: it.wasPlaying }
            ?: (localPlayer.playWhenReady || resumeAfterFailure)
        endTransfer(resume = false)
        val address = InetAddresses.forString(device.host)
        val channel = CastSession(
            address,
            device.port,
        )
        val server = LocalCastServer(
            context = context,
            uri = configuration.uri,
            mimeType = mime,
            dataSourceFactory = RequestHeadersDataSourceFactory(
                dataSourceFactory,
                item.apiHeaders,
            ),
        )
        val transfer = Transfer(
            device,
            channel,
            item.mediaId,
            localPlayer.currentMediaItemIndex,
            wasPlaying,
        )
        resumeAfterFailure = false
        lost = false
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
                receiverId = device.serviceName,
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
                    val url = server.startServing(host)
                    ensureActive()
                    channel.load(
                        CastMedia(
                            url,
                            mime,
                            item.mediaMetadata.title?.toString(),
                        ),
                        positionMs = position,
                        autoplay = transfer.wasPlaying,
                    )
                }
                if (active !== transfer) return@launch
                if (!transfer.matches(localPlayer) || localPlayer.playWhenReady) {
                    endTransfer(
                        resume = false,
                        keepLocalIntent = true,
                    )
                    onPresentationChanged(PlaybackPresentation())
                    return@launch
                }
                localPlayer.pause()
                val remote = DirectCastPlayer(
                    item,
                    localPlayer.duration,
                    position,
                    channel,
                    scope,
                    startPlaying = transfer.wasPlaying,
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
                server.setPlaybackActive(transfer.wasPlaying)
                transfer.player = remote
                onPlayerChanged(remote)
                onPresentationChanged(
                    PlaybackPresentation(
                        PlaybackConnection.CAST,
                        device.name,
                        receiverId = device.serviceName,
                    ),
                )
                while (active === transfer) {
                    val next = withContext(Dispatchers.IO) { channel.readStatus() }
                    if (active === transfer) {
                        server.setPlaybackActive(
                            next.state in setOf(
                                CastPlaybackState.PLAYING,
                                CastPlaybackState.BUFFERING,
                                CastPlaybackState.LOADING,
                            ),
                        )
                        remote.update(next)
                    }
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                if (active === transfer) {
                    if (error is CastReceiverFinishedException) {
                        stop()
                    } else {
                        fail(
                            transfer,
                            error,
                        )
                    }
                }
            } finally {
                withContext(NonCancellable + Dispatchers.IO) {
                    transfer.closed.await()
                    server.stop()
                }
            }
        }
        return true
    }

    fun stop() {
        lost = false
        resumeAfterFailure = false
        endTransfer(resume = false)
        onPresentationChanged(PlaybackPresentation())
    }

    fun playOnPhone() {
        lost = false
        endTransfer(resume = true)
        if (resumeAfterFailure) localPlayer.play()
        resumeAfterFailure = false
        onPresentationChanged(PlaybackPresentation())
    }

    fun retry() {
        lastDevice?.let(::connect)
    }

    fun release() {
        localPlayer.removeListener(localListener)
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
        lost = true
        onPresentationChanged(
            PlaybackPresentation(
                PlaybackConnection.LOST,
                transfer.device.name,
                receiverId = transfer.device.serviceName,
            ),
        )
    }

    private fun endTransfer(resume: Boolean, keepLocalIntent: Boolean = false) {
        val transfer = active ?: return
        active = null
        transfer.reader?.cancel()
        val remote = transfer.player
        val shouldPlay = remote?.playWhenReady ?: transfer.wasPlaying
        if (remote != null) {
            if (transfer.matches(
                    localPlayer,
                )
            ) {
                localPlayer.seekToExactPosition(remote.currentPosition)
            }
            onPlayerChanged(localPlayer)
            remote.release()
        }
        if (!keepLocalIntent) localPlayer.playWhenReady = resume && shouldPlay
        // Close even if the service scope is released immediately afterwards.
        scope.launch(Dispatchers.IO + NonCancellable) {
            try {
                runCatching { transfer.channel.disconnect() }
            } finally {
                transfer.closed.complete(Unit)
            }
        }
    }

    private class Transfer(
        val device: CastEndpoint,
        val channel: CastSession,
        val mediaId: String,
        val mediaIndex: Int,
        val wasPlaying: Boolean,
        var reader: Job? = null,
        var player: DirectCastPlayer? = null,
    ) {
        val closed = CompletableDeferred<Unit>()

        fun matches(player: Player): Boolean = player.currentMediaItemIndex == mediaIndex &&
            player.currentMediaItem?.mediaId == mediaId
    }
}

@UnstableApi
internal fun MediaItem.canCastDirectly(mimeType: String? = localConfiguration?.mimeType): Boolean {
    val config = localConfiguration ?: return false
    if (config.drmConfiguration != null || config.uri.scheme in setOf(
            "rtsp",
            "rtmp",
            "udp",
        )
    ) {
        return false
    }
    if (mimeType?.substringBefore(';')?.trim()?.lowercase() in manifestMimeTypes) return false
    return Util.inferContentTypeForUriAndMimeType(
        config.uri,
        mimeType,
    ) == C.CONTENT_TYPE_OTHER
}

private val manifestMimeTypes = setOf(
    "application/vnd.apple.mpegurl",
    "application/x-mpegurl",
    "audio/mpegurl",
    "audio/x-mpegurl",
    "application/dash+xml",
)
