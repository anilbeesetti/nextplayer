package dev.anilbeesetti.nextplayer.feature.player.state

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.graphics.SurfaceTexture
import android.os.Bundle
import android.view.Surface
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.retain.LocalRetainedValuesStoreProvider
import androidx.compose.runtime.retain.ManagedRetainedValuesStore
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.Size
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.SilenceMediaSource
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import dev.anilbeesetti.nextplayer.core.model.DoubleTapGesture
import dev.anilbeesetti.nextplayer.feature.player.extensions.copy
import dev.anilbeesetti.nextplayer.feature.player.extensions.setIsScrubbingModeEnabled
import dev.anilbeesetti.nextplayer.feature.player.service.CustomCommands
import dev.anilbeesetti.nextplayer.feature.player.service.PlayerService
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MediaControllerTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun retainedOverlayReusesTheControllerWhenRecomposedAndReleasesOnRetirement() {
        val player = composeRule.runOnIdle {
            ExoPlayer.Builder(composeRule.activity).build().apply {
                setMediaItem(MediaItem.fromUri("file:///retained-controller.mp4"))
            }
        }
        val session = composeRule.runOnIdle { scrubbingSession(player) }
        val service = composeRule.runOnIdle { bindSessionService(session) }
        val store = ManagedRetainedValuesStore()
        val owner = mutableStateOf(TestLifecycleOwner())
        val visible = mutableStateOf(true)
        val available = MutableStateFlow(true)
        var controller: MediaController? = null
        try {
            composeRule.setContent {
                if (visible.value) {
                    LocalRetainedValuesStoreProvider(store) {
                        CompositionLocalProvider(LocalLifecycleOwner provides owner.value) {
                            val current = retainPlaybackOverlaySession(available)
                            SideEffect { controller = current?.controller }
                        }
                    }
                } else {
                    SideEffect { controller = null }
                }
            }
            composeRule.runOnIdle { owner.value.registry.currentState = Lifecycle.State.STARTED }
            composeRule.waitForIdle()
            composeRule.waitUntil(timeoutMillis = 5_000) { controller != null }
            val first = composeRule.runOnIdle { requireNotNull(controller) }

            composeRule.runOnIdle {
                store.enableRetainingExitedValues()
                owner.value.registry.currentState = Lifecycle.State.DESTROYED
                visible.value = false
            }
            composeRule.runOnIdle {
                assertNull(controller)
                assertTrue(first.isConnected)
                owner.value = TestLifecycleOwner().apply {
                    registry.currentState = Lifecycle.State.STARTED
                }
                visible.value = true
            }
            composeRule.runOnIdle {
                assertSame(
                    first,
                    controller,
                )
                store.disableRetainingExitedValues()
                visible.value = false
            }
            composeRule.runOnIdle {
                assertFalse(first.isConnected)
            }
        } finally {
            composeRule.runOnIdle {
                store.dispose()
                service.destroy()
                session.release()
                player.release()
            }
        }
    }

    @Test
    fun controllerReconnectsOnStartAndReleasesOnStopOrCompositionDisposal() {
        val player = composeRule.runOnIdle { ExoPlayer.Builder(composeRule.activity).build() }
        val session = composeRule.runOnIdle { scrubbingSession(player = player) }
        val service = composeRule.runOnIdle { bindSessionService(session = session) }
        val owner = TestLifecycleOwner()
        val visible = mutableStateOf(value = true)
        var controller: MediaController? = null
        try {
            composeRule.setContent {
                CompositionLocalProvider(value = LocalLifecycleOwner provides owner) {
                    if (visible.value) {
                        val connected =
                            rememberMediaController(onBeforeRelease = { controller?.pause() })
                        SideEffect { controller = connected }
                    } else {
                        SideEffect { controller = null }
                    }
                }
            }
            composeRule.runOnIdle {
                assertNull(controller)
                owner.registry.currentState = Lifecycle.State.STARTED
            }
            composeRule.waitForIdle()
            composeRule.waitUntil { controller != null }
            val first = composeRule.runOnIdle {
                requireNotNull(value = controller).also { it.play() }
            }
            composeRule.runOnIdle { first.setIsScrubbingModeEnabled(enabled = true) }
            composeRule.runOnIdle {
                assertTrue(player.playWhenReady)
                assertTrue(player.isScrubbingModeEnabled)
                owner.registry.currentState = Lifecycle.State.CREATED
            }
            composeRule.runOnIdle {
                assertNull(controller)
                assertFalse(first.isConnected)
                assertFalse(player.playWhenReady)
                assertFalse(player.isScrubbingModeEnabled)
                owner.registry.currentState = Lifecycle.State.STARTED
            }
            composeRule.waitForIdle()
            composeRule.waitUntil { controller != null }
            val second = composeRule.runOnIdle { requireNotNull(value = controller) }
            composeRule.runOnIdle { second.setIsScrubbingModeEnabled(enabled = true) }
            composeRule.runOnIdle {
                assertNotSame(
                    first,
                    second,
                )
                assertTrue(second.isConnected)
                assertTrue(player.isScrubbingModeEnabled)
                visible.value = false
            }
            composeRule.runOnIdle {
                assertNull(controller)
                assertFalse(second.isConnected)
                assertFalse(player.isScrubbingModeEnabled)
            }
        } finally {
            composeRule.runOnIdle {
                owner.registry.currentState = Lifecycle.State.DESTROYED
                service.destroy()
                session.release()
                player.release()
            }
        }
    }

    @Test
    fun castSessionExtrasBindAndClearTheActivityVolumeController() {
        val player = composeRule.runOnIdle { ExoPlayer.Builder(composeRule.activity).build() }
        val session = composeRule.runOnIdle { scrubbingSession(player) }
        val service = composeRule.runOnIdle { bindSessionService(session) }
        val owner = TestLifecycleOwner()
        var controller: MediaController? = null
        try {
            composeRule.setContent {
                CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                    val connected = rememberMediaController()
                    SideEffect { controller = connected }
                }
            }
            composeRule.runOnIdle { owner.registry.currentState = Lifecycle.State.STARTED }
            composeRule.waitForIdle()
            composeRule.waitUntil { controller != null }
            composeRule.runOnIdle {
                assertNull(composeRule.activity.mediaController)
                session.sessionExtras = Bundle().apply {
                    putParcelable(
                        CustomCommands.CAST_PLATFORM_TOKEN_KEY,
                        session.platformToken,
                    )
                }
            }
            composeRule.waitForIdle()
            composeRule.runOnIdle {
                assertEquals(
                    session.platformToken,
                    composeRule.activity.mediaController?.sessionToken,
                )
            }
            composeRule.runOnIdle { session.sessionExtras = Bundle.EMPTY }
            composeRule.waitForIdle()
            composeRule.runOnIdle { assertNull(composeRule.activity.mediaController) }
        } finally {
            composeRule.runOnIdle {
                owner.registry.currentState = Lifecycle.State.DESTROYED
                service.destroy()
                session.release()
                player.release()
            }
        }
    }

    @Test
    fun foregroundRestartSkipsBindingWhenPlaybackBecameUnavailable() {
        val player = composeRule.runOnIdle { ExoPlayer.Builder(composeRule.activity).build() }
        val session = composeRule.runOnIdle { scrubbingSession(player) }
        val service = composeRule.runOnIdle { bindSessionService(session) }
        val owner = TestLifecycleOwner()
        var available = true
        var connectionAttempts = 0
        var controller: MediaController? = null
        try {
            composeRule.setContent {
                CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                    val connected = rememberMediaController(canConnect = {
                        connectionAttempts++
                        available
                    })
                    SideEffect { controller = connected }
                }
            }
            composeRule.runOnIdle { owner.registry.currentState = Lifecycle.State.STARTED }
            composeRule.waitForIdle()
            composeRule.waitUntil { controller != null }
            composeRule.runOnIdle {
                owner.registry.currentState = Lifecycle.State.CREATED
                available = false
                owner.registry.currentState = Lifecycle.State.STARTED
            }
            composeRule.runOnIdle {
                assertEquals(
                    2,
                    connectionAttempts,
                )
                assertNull(controller)
            }
        } finally {
            composeRule.runOnIdle {
                owner.registry.currentState = Lifecycle.State.DESTROYED
                service.destroy()
                session.release()
                player.release()
            }
        }
    }

    @Test
    fun controllerClearsVideoSurfaceOnStopOrCompositionDisposalWithoutPausingPlayback() {
        val player = composeRule.runOnIdle { ExoPlayer.Builder(composeRule.activity).build() }
        val session = composeRule.runOnIdle {
            MediaSession.Builder(
                composeRule.activity,
                player,
            ).build()
        }
        val service = composeRule.runOnIdle { bindSessionService(session) }
        val owner = TestLifecycleOwner()
        val visible = mutableStateOf(true)
        val surfaceTexture = SurfaceTexture(0)
        val surface = Surface(surfaceTexture)
        var controller: MediaController? = null
        try {
            composeRule.setContent {
                CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                    if (visible.value) {
                        val connected = rememberMediaController()
                        SideEffect { controller = connected }
                    } else {
                        SideEffect { controller = null }
                    }
                }
            }
            composeRule.runOnIdle { owner.registry.currentState = Lifecycle.State.STARTED }
            composeRule.waitForIdle()
            composeRule.waitUntil { controller != null }
            composeRule.runOnIdle {
                requireNotNull(controller).apply {
                    setVideoSurface(surface)
                    play()
                }
            }
            composeRule.runOnIdle {
                assertEquals(
                    Size.UNKNOWN,
                    player.surfaceSize,
                )
                assertTrue(player.playWhenReady)
                owner.registry.currentState = Lifecycle.State.CREATED
            }
            composeRule.runOnIdle {
                assertEquals(
                    Size.ZERO,
                    player.surfaceSize,
                )
                assertTrue(player.playWhenReady)
                owner.registry.currentState = Lifecycle.State.STARTED
            }
            composeRule.waitForIdle()
            composeRule.waitUntil { controller != null }
            composeRule.runOnIdle { requireNotNull(controller).setVideoSurface(surface) }
            composeRule.runOnIdle {
                assertEquals(
                    Size.UNKNOWN,
                    player.surfaceSize,
                )
                visible.value = false
            }
            composeRule.runOnIdle {
                assertEquals(
                    Size.ZERO,
                    player.surfaceSize,
                )
                assertTrue(player.playWhenReady)
            }
        } finally {
            composeRule.runOnIdle {
                owner.registry.currentState = Lifecycle.State.DESTROYED
                service.destroy()
                session.release()
                player.release()
                surface.release()
                surfaceTexture.release()
            }
        }
    }

    @Test
    fun stoppingDuringAHoldRestoresSpeedBeforeDisconnectingTheController() {
        val player = composeRule.runOnIdle {
            ExoPlayer.Builder(composeRule.activity).build().apply { setPlaybackSpeed(1.25f) }
        }
        val session = composeRule.runOnIdle { scrubbingSession(player = player) }
        val service = composeRule.runOnIdle { bindSessionService(session) }
        val owner = TestLifecycleOwner()
        var gestures: TapGestureState? = null
        try {
            composeRule.setContent {
                Box(Modifier.fillMaxSize()) {
                    CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                        val controller = rememberMediaController()
                        val state = controller?.let {
                            rememberTapGestureState(
                                player = it,
                                doubleTapGesture = DoubleTapGesture.NONE,
                                seekIncrementMillis = 10_000L,
                                useLongPressGesture = true,
                                longPressSpeed = 2f,
                            )
                        }
                        SideEffect { gestures = state }
                    }
                }
            }
            composeRule.runOnIdle { owner.registry.currentState = Lifecycle.State.STARTED }
            composeRule.waitForIdle()
            composeRule.waitUntil { gestures != null }
            composeRule.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
            composeRule.runOnIdle { requireNotNull(gestures).handleLongPress() }
            composeRule.runOnIdle {
                assertEquals(
                    2f,
                    player.playbackParameters.speed,
                )
                owner.registry.currentState = Lifecycle.State.CREATED
            }
            composeRule.runOnIdle {
                assertEquals(
                    1.25f,
                    player.playbackParameters.speed,
                )
            }
        } finally {
            composeRule.runOnIdle {
                owner.registry.currentState = Lifecycle.State.DESTROYED
                service.destroy()
                session.release()
                player.release()
            }
        }
    }

    private fun scrubbingSession(player: ExoPlayer): MediaSession = MediaSession.Builder(
        composeRule.activity,
        player,
    )
        .setCallback(object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
            ): MediaSession.ConnectionResult =
                MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(
                        MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                            .add(CustomCommands.SET_IS_SCRUBBING_MODE_ENABLED.sessionCommand)
                            .build(),
                    )
                    .build()

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle,
            ): ListenableFuture<SessionResult> {
                player.setIsScrubbingModeEnabled(
                    args.getBoolean(CustomCommands.IS_SCRUBBING_MODE_ENABLED_KEY),
                )
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
        })
        .build()

    @Test
    fun connectionCompletingAfterStopIsReleasedWithoutBeingPublished() {
        val player = composeRule.runOnIdle { ExoPlayer.Builder(composeRule.activity).build() }
        val session = composeRule.runOnIdle {
            MediaSession.Builder(
                composeRule.activity,
                player,
            ).build()
        }
        val application = shadowOf(composeRule.activity.application)
        val service = composeRule.runOnIdle { bindSessionService(session = session) }
        val owner = TestLifecycleOwner()
        var controllerWasPublished = false
        try {
            composeRule.setContent {
                CompositionLocalProvider(value = LocalLifecycleOwner provides owner) {
                    val controller = rememberMediaController()
                    SideEffect { if (controller != null) controllerWasPublished = true }
                }
            }
            val connection = composeRule.runOnIdle {
                owner.registry.currentState = Lifecycle.State.STARTED
                val connection = application.boundServiceConnections.single()
                owner.registry.currentState = Lifecycle.State.CREATED
                connection
            }
            composeRule.runOnIdle {
                assertFalse(controllerWasPublished)
                assertFalse(application.boundServiceConnections.contains(element = connection))
                assertTrue(application.unboundServiceConnections.contains(element = connection))
            }
        } finally {
            composeRule.runOnIdle {
                owner.registry.currentState = Lifecycle.State.DESTROYED
                service.destroy()
                session.release()
                player.release()
            }
        }
    }

    @Test
    fun repeatedSubtitleStepsUseLatestValueAndRestoreTimingOnItemChange() {
        val commands = mutableListOf<CustomCommands>()
        val savedDelays = mutableListOf<Long>()
        val savedDelayItemIds = mutableListOf<String?>()
        val initialTiming = SettableFuture.create<SessionResult>()
        var initialTimingResult: SessionResult? = null
        var playlistEdits = 0
        val player = composeRule.runOnIdle {
            ExoPlayer.Builder(composeRule.activity).build().apply {
                val source = SilenceMediaSource.Factory()
                    .setDurationUs(280_000_000)
                    .createMediaSource()
                val second = SilenceMediaSource(280_000_000)
                second.updateMediaItem(
                    second.mediaItem.buildUpon().setMediaId("second").build().copy(
                        subtitleDelayMilliseconds = -500,
                        subtitleSpeed = 0.5f,
                    ),
                )
                setMediaSources(
                    listOf(
                        source,
                        second,
                    ),
                )
                prepare()
            }
        }
        val session = composeRule.runOnIdle {
            MediaSession.Builder(
                composeRule.activity,
                player,
            ).setCallback(object : MediaSession.Callback {
                override fun onConnect(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                ): MediaSession.ConnectionResult =
                    MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                        .setAvailableSessionCommands(
                            MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                                .addSessionCommands(CustomCommands.asSessionCommands())
                                .build(),
                        )
                        .build()

                override fun onCustomCommand(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    customCommand: SessionCommand,
                    args: Bundle,
                ): ListenableFuture<SessionResult> {
                    val command = requireNotNull(CustomCommands.fromSessionCommand(customCommand))
                    if (command == CustomCommands.GET_SUBTITLE_DELAY) {
                        val index = args.getInt(CustomCommands.MEDIA_ITEM_INDEX_KEY)
                        val extras = Bundle().apply {
                            putLong(
                                CustomCommands.SUBTITLE_DELAY_KEY,
                                if (index == 0) 700L else -500L,
                            )
                            putFloat(
                                CustomCommands.SUBTITLE_SPEED_KEY,
                                if (index == 0) 1f else 0.5f,
                            )
                        }
                        val result = SessionResult(
                            SessionResult.RESULT_SUCCESS,
                            extras,
                        )
                        if (initialTimingResult == null) {
                            initialTimingResult = result
                            return initialTiming
                        }
                        return Futures.immediateFuture(result)
                    }
                    commands.add(command)
                    if (command == CustomCommands.SET_SUBTITLE_DELAY &&
                        args.getBoolean(CustomCommands.SAVE_SUBTITLE_DELAY_KEY)
                    ) {
                        savedDelays.add(args.getLong(CustomCommands.SUBTITLE_DELAY_KEY))
                        val itemId = args.getString(CustomCommands.SUBTITLE_TIMING_ITEM_ID_KEY)
                        savedDelayItemIds.add(itemId)
                    }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }

                @Deprecated("Counts playlist commands sent by the controller")
                override fun onPlayerCommandRequest(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    playerCommand: Int,
                ): Int {
                    if (playerCommand == Player.COMMAND_CHANGE_MEDIA_ITEMS) playlistEdits++
                    return SessionResult.RESULT_SUCCESS
                }
            }).build()
        }
        val future = composeRule.runOnIdle {
            MediaController.Builder(
                composeRule.activity,
                session.token,
            ).buildAsync()
        }
        try {
            composeRule.waitUntil { future.isDone }
            val controller = future.get()
            lateinit var options: SubtitleOptionsState
            composeRule.setContent {
                val state = rememberSubtitleOptionsState(controller)
                SideEffect { options = state }
            }
            composeRule.waitUntil { controller.duration == 280_000L }
            composeRule.waitUntil { initialTimingResult != null }
            composeRule.runOnIdle {
                assertFalse(options.isTimingReady)
                options.stepDelay(100)
                options.stepSpeed(1)
                assertTrue(commands.isEmpty())
                initialTiming.set(requireNotNull(initialTimingResult))
            }
            composeRule.waitUntil { options.isTimingReady && options.delayMilliseconds == 700L }
            val originalItemId = composeRule.runOnIdle { controller.currentMediaItem?.mediaId }
            composeRule.runOnIdle {
                repeat(3) {
                    options.stepDelay(100)
                    assertEquals(
                        280_000L,
                        controller.duration,
                    )
                }
                options.finishDelayAdjustment()
                assertEquals(
                    280_000L,
                    controller.duration,
                )
                assertTrue(controller.isCurrentMediaItemSeekable)
                controller.seekTo(120_000L)
                assertEquals(
                    120_000L,
                    controller.currentPosition,
                )
                assertEquals(
                    1_000L,
                    options.delayMilliseconds,
                )
                repeat(3) { options.stepSpeed(1) }
                assertEquals(
                    1.003f,
                    options.speedMultiplier,
                )
                options.setSpeed(0f)
                options.stepSpeed(-1)
                assertEquals(
                    0.1f,
                    options.speedMultiplier,
                )
                options.stepDelay(100)
                controller.seekToNextMediaItem()
            }
            composeRule.waitForIdle()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.runOnIdle {
                    options.isTimingReady && options.delayMilliseconds == -500L
                }
            }
            composeRule.runOnIdle {
                assertEquals(
                    0,
                    playlistEdits,
                )
                assertEquals(
                    -500L,
                    options.delayMilliseconds,
                )
                assertEquals(
                    0.5f,
                    options.speedMultiplier,
                )
                assertEquals(
                    List(4) { CustomCommands.SET_SUBTITLE_DELAY } +
                        List(5) { CustomCommands.SET_SUBTITLE_SPEED } +
                        List(2) { CustomCommands.SET_SUBTITLE_DELAY },
                    commands,
                )
                assertEquals(
                    listOf(
                        1_000L,
                        1_100L,
                    ),
                    savedDelays,
                )
                assertEquals(
                    listOf(
                        originalItemId,
                        originalItemId,
                    ),
                    savedDelayItemIds,
                )
            }
        } finally {
            composeRule.runOnIdle {
                MediaController.releaseFuture(future)
                session.release()
                player.release()
            }
        }
    }

    private fun bindSessionService(
        session: MediaSession,
    ): ServiceController<TestMediaSessionService> {
        val service = Robolectric.buildService(TestMediaSessionService::class.java).create()
        service.get().session = session
        val application = composeRule.activity.applicationContext as Application
        shadowOf(application).setComponentNameAndServiceForBindService(
            ComponentName(
                application,
                PlayerService::class.java,
            ),
            service.get().onBind(Intent(MediaSessionService.SERVICE_INTERFACE)),
        )
        return service
    }

    class TestMediaSessionService : MediaSessionService() {
        lateinit var session: MediaSession

        override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession =
            session
    }

    private class TestLifecycleOwner : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(owner = this).apply {
            currentState =
                Lifecycle.State.CREATED
        }
        override val lifecycle: Lifecycle = registry
    }
}
