package dev.anilbeesetti.nextplayer.feature.player.state

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.media.session.MediaController as PlatformMediaController
import android.media.session.MediaSession as PlatformMediaSession
import android.os.Bundle
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.retain.RetainObserver
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.os.BundleCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dev.anilbeesetti.nextplayer.feature.player.extensions.setIsScrubbingModeEnabled
import dev.anilbeesetti.nextplayer.feature.player.service.CustomCommands
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackConnection
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackPresentation
import dev.anilbeesetti.nextplayer.feature.player.service.PlayerService
import kotlinx.coroutines.flow.StateFlow

@UnstableApi
@Composable
fun rememberMediaController(
    onBeforeRelease: () -> Unit = {},
    onExtrasChanged: (Bundle) -> Unit = {},
    ownsVideoSurface: Boolean = true,
    keepConnectedInBackground: Boolean = false,
    canConnect: () -> Boolean = { true },
): MediaController? {
    val context = LocalContext.current.applicationContext
    val activity = LocalActivity.current
    val currentOnBeforeRelease by rememberUpdatedState(onBeforeRelease)
    val currentOnExtrasChanged by rememberUpdatedState(onExtrasChanged)
    val currentCanConnect by rememberUpdatedState(canConnect)
    val connection = remember(
        context,
        activity,
        ownsVideoSurface,
        keepConnectedInBackground,
    ) {
        val castVolume = CastVolumeBinding(activity)
        MediaControllerConnection(
            context = context,
            keepConnectedInBackground = keepConnectedInBackground,
            canConnect = { currentCanConnect() },
            onConnected = castVolume::update,
            onExtrasChanged = { extras ->
                castVolume.update(extras)
                currentOnExtrasChanged(extras)
            },
            onBeforeRelease = { controller ->
                castVolume.update(Bundle.EMPTY)
                if (ownsVideoSurface) {
                    controller?.clearVideoSurface()
                    controller?.setIsScrubbingModeEnabled(enabled = false)
                }
                currentOnBeforeRelease()
            },
        )
    }
    LifecycleStartEffect(connection) {
        connection.start()
        onStopOrDispose { connection.stop() }
    }
    DisposableEffect(connection) {
        onDispose { connection.release() }
    }
    return connection.session?.controller
}

@UnstableApi
@Composable
internal fun retainPlaybackOverlaySession(
    available: StateFlow<Boolean>,
): PlaybackControllerSession? {
    val context = LocalContext.current.applicationContext
    val connection = retain(
        context,
        available,
    ) {
        MediaControllerConnection(
            context = context,
            keepConnectedInBackground = true,
            canConnect = { available.value },
        )
    }
    LifecycleStartEffect(connection) {
        connection.start()
        onStopOrDispose { connection.stop() }
    }

    val activity = LocalActivity.current
    val castVolume = remember(activity) { CastVolumeBinding(activity) }
    val session = connection.session
    SideEffect { castVolume.update(session?.extras ?: Bundle.EMPTY) }
    DisposableEffect(castVolume) {
        onDispose { castVolume.update(Bundle.EMPTY) }
    }
    return session
}

internal data class PlaybackControllerSession(val controller: MediaController, val extras: Bundle)

@UnstableApi
private class MediaControllerConnection(
    private val context: Context,
    private val keepConnectedInBackground: Boolean,
    private val canConnect: () -> Boolean,
    private val onConnected: (Bundle) -> Unit = {},
    private val onExtrasChanged: (Bundle) -> Unit = {},
    private val onBeforeRelease: (MediaController?) -> Unit = {},
) : RetainObserver {
    private var started = false
    private var future: ListenableFuture<MediaController>? = null
    var session by mutableStateOf<PlaybackControllerSession?>(null)
        private set

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = releaseIfStopped()
    }

    private val controllerListener = object : MediaController.Listener {
        override fun onDisconnected(controller: MediaController) {
            if (controller === session?.controller) release()
        }

        override fun onExtrasChanged(controller: MediaController, extras: Bundle) {
            if (controller === session?.controller) {
                session = PlaybackControllerSession(
                    controller,
                    extras,
                )
                this@MediaControllerConnection.onExtrasChanged(extras)
                releaseIfStopped()
            }
        }
    }

    fun start() {
        started = true
        if (future != null || !canConnect()) return
        val request = MediaController.Builder(
            context,
            SessionToken(
                context,
                ComponentName(
                    context,
                    PlayerService::class.java,
                ),
            ),
        ).setListener(controllerListener).buildAsync()
        future = request
        request.addListener(
            {
                if (future === request) {
                    try {
                        val controller = Futures.getDone(request)
                        val extras = controller.sessionExtras
                        controller.addListener(playerListener)
                        session = PlaybackControllerSession(
                            controller,
                            extras,
                        )
                        onConnected(extras)
                        releaseIfStopped()
                    } catch (_: Exception) {
                        if (future === request) release()
                    }
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    fun stop() {
        started = false
        releaseIfStopped()
    }

    private fun releaseIfStopped() {
        if (started) return
        if (keepConnectedInBackground) {
            val current = session
            if (current == null && canConnect()) return
            if (current != null && current.shouldStayConnected()) return
        }
        release()
    }

    fun release() {
        val previousFuture = future ?: return
        future = null
        val previous = session?.controller
        session = null
        previous?.removeListener(playerListener)
        try {
            onBeforeRelease(previous)
        } finally {
            MediaController.releaseFuture(previousFuture)
        }
    }

    override fun onRetained() = Unit
    override fun onEnteredComposition() = Unit
    override fun onExitedComposition() = Unit
    override fun onRetired() = release()
    override fun onUnused() = Unit
}

private fun PlaybackControllerSession.shouldStayConnected(): Boolean {
    val output = PlaybackPresentation.from(extras).connection
    val activeQueue = controller.mediaItemCount > 0 &&
        controller.playbackState != Player.STATE_ENDED
    return activeQueue || output in setOf(
        PlaybackConnection.CONNECTING,
        PlaybackConnection.CAST,
        PlaybackConnection.LOST,
    ) || extras.getBoolean(CustomCommands.SESSION_RELEASE_BLOCKED_KEY)
}

private class CastVolumeBinding(private val activity: Activity?) {
    private var controller: PlatformMediaController? = null

    fun update(extras: Bundle) {
        val activity = activity ?: return
        val token = BundleCompat.getParcelable(
            extras,
            CustomCommands.CAST_PLATFORM_TOKEN_KEY,
            PlatformMediaSession.Token::class.java,
        )
        if (token == controller?.sessionToken) return
        if (token != null) {
            controller = PlatformMediaController(
                activity,
                token,
            )
            activity.mediaController = controller
        } else {
            if (activity.mediaController === controller) activity.mediaController = null
            controller = null
        }
    }
}
