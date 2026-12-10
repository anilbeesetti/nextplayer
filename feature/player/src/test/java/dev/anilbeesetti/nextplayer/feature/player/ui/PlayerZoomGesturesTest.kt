package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.unit.Constraints
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import dev.anilbeesetti.nextplayer.core.model.DoubleTapGesture
import dev.anilbeesetti.nextplayer.core.model.VideoContentScale
import dev.anilbeesetti.nextplayer.feature.player.PlayerActivity
import dev.anilbeesetti.nextplayer.feature.player.extensions.copy
import dev.anilbeesetti.nextplayer.feature.player.extensions.videoZoom
import dev.anilbeesetti.nextplayer.feature.player.state.BrightnessState
import dev.anilbeesetti.nextplayer.feature.player.state.ControlsVisibilityState
import dev.anilbeesetti.nextplayer.feature.player.state.PictureInPictureState
import dev.anilbeesetti.nextplayer.feature.player.state.SeekGestureState
import dev.anilbeesetti.nextplayer.feature.player.state.SubtitlePositionState
import dev.anilbeesetti.nextplayer.feature.player.state.TapGestureState
import dev.anilbeesetti.nextplayer.feature.player.state.VideoZoomAndContentScaleState
import dev.anilbeesetti.nextplayer.feature.player.state.VideoZoomEvent
import dev.anilbeesetti.nextplayer.feature.player.state.VolumeAndBrightnessGestureState
import dev.anilbeesetti.nextplayer.feature.player.state.VolumeState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberVideoZoomAndContentScaleState
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlayerZoomGesturesTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun pinchHidesControlsAndStillZoomsAfterChangingContentScale() {
        val exoPlayer = composeRule.runOnIdle { ExoPlayer.Builder(composeRule.activity).build() }
        val player = object : ForwardingPlayer(exoPlayer) {
            override fun getDuration(): Long = 60_000
        }
        android.provider.Settings.System.putFloat(
            composeRule.activity.contentResolver,
            android.provider.Settings.System.SCREEN_BRIGHTNESS,
            128f,
        )
        val brightnessActivity = Robolectric.buildActivity(PlayerActivity::class.java).get()
        var contentScale by mutableStateOf(VideoContentScale.BEST_FIT)
        lateinit var zoomState: VideoZoomAndContentScaleState
        lateinit var controlsState: ControlsVisibilityState
        try {
            composeRule.setContent {
                val scope = rememberCoroutineScope()
                val zoom = rememberVideoZoomAndContentScaleState(
                    player = player,
                    initialContentScale = contentScale,
                    enableZoomGesture = true,
                    enablePanGesture = true,
                    onEvent = {
                        if (it is VideoZoomEvent.ContentScaleChanged) {
                            contentScale =
                                it.contentScale
                        }
                    },
                )
                val controls = remember {
                    ControlsVisibilityState(
                        player,
                        5.seconds,
                        scope,
                    )
                }
                SideEffect {
                    zoomState = zoom
                    controlsState = controls
                }
                PlayerGestures(
                    modifier = Modifier.testTag("gestures"),
                    controlsVisibilityState = controls,
                    tapGestureState = TapGestureState(
                        player,
                        10_000,
                        coroutineScope = scope,
                        doubleTapGesture = DoubleTapGesture.NONE,
                    ),
                    pictureInPictureState = PictureInPictureState(
                        player,
                        composeRule.activity,
                    ),
                    seekGestureState = SeekGestureState(player),
                    videoZoomAndContentScaleState = zoom,
                    volumeAndBrightnessGestureState = VolumeAndBrightnessGestureState(
                        VolumeState(
                            player,
                            composeRule.activity,
                            false,
                            scope,
                        ),
                        BrightnessState(brightnessActivity),
                        volumeGestureSensitivity = 1f,
                        brightnessGestureSensitivity = 1f,
                        coroutineScope = scope,
                    ),
                    subtitlePositionState = SubtitlePositionState(0f) {},
                    hasSubtitles = false,
                    canRepositionSubtitles = false,
                )
            }
            pinchOut()
            composeRule.runOnIdle {
                assertTrue(
                    "Initial pinch changes zoom",
                    zoomState.zoom > 1f,
                )
                assertFalse(controlsState.controlsVisible)
                controlsState.showControls()
                zoomState.switchToNextVideoContentScale()
            }
            composeRule.waitForIdle()
            pinchOut()
            composeRule.runOnIdle {
                assertTrue(
                    "Pinch after mode change updates visible zoom",
                    zoomState.zoom > 1f,
                )
                assertFalse(controlsState.controlsVisible)
            }
        } finally {
            composeRule.runOnIdle { exoPlayer.release() }
        }
    }

    @Test
    fun reconnectRestoresLatestZoomForTheCurrentVideo() {
        val exoPlayer = composeRule.runOnIdle { ExoPlayer.Builder(composeRule.activity).build() }
        val first = MediaItem.Builder().setMediaId("first").setUri("file:///first.mp4").build()
        val second = MediaItem.Builder().setMediaId("second").setUri("file:///second.mp4").build()
        val zoomOverrides = mutableMapOf<String, Float>()
        val player = object : ForwardingPlayer(exoPlayer) {
            override fun getDuration(): Long = 60_000

            // Simulate a controller whose timeline still holds the original metadata.
            override fun replaceMediaItem(index: Int, mediaItem: MediaItem) {
                assertEquals(
                    mediaItem.mediaMetadata.videoZoom,
                    zoomOverrides[mediaItem.mediaId],
                )
            }
        }
        var connected by mutableStateOf(true)
        lateinit var zoomState: VideoZoomAndContentScaleState
        try {
            composeRule.runOnIdle {
                exoPlayer.setMediaItems(
                    listOf(
                        first,
                        second.copy(videoZoom = 1.25f),
                    ),
                )
            }
            composeRule.setContent {
                if (connected) {
                    val zoom = rememberVideoZoomAndContentScaleState(
                        player = player,
                        initialContentScale = VideoContentScale.BEST_FIT,
                        enableZoomGesture = true,
                        enablePanGesture = true,
                        getZoomOverride = zoomOverrides::get,
                        onEvent = { event ->
                            if (event is VideoZoomEvent.ZoomChanged) {
                                zoomOverrides[event.mediaItem.mediaId] = event.zoom
                            }
                        },
                    )
                    SideEffect { zoomState = zoom }
                }
            }
            val previousState = composeRule.runOnIdle {
                zoomState.onZoomPanGesture(
                    constraints = Constraints(),
                    panChange = Offset.Zero,
                    zoomChange = 2f,
                )
                zoomState.onZoomPanGestureEnd()
                zoomState.onZoomPanGesture(
                    constraints = Constraints(),
                    panChange = Offset.Zero,
                    zoomChange = 1.5f,
                )
                zoomState.onZoomPanGestureEnd()
                connected = false
                zoomState
            }
            composeRule.runOnIdle { connected = true }
            composeRule.runOnIdle {
                assertNotSame(
                    previousState,
                    zoomState,
                )
                assertEquals(
                    3f,
                    zoomState.zoom,
                    0f,
                )
                exoPlayer.seekToNextMediaItem()
            }
            composeRule.runOnIdle {
                assertEquals(
                    1.25f,
                    zoomState.zoom,
                    0f,
                )
            }
        } finally {
            composeRule.runOnIdle { exoPlayer.release() }
        }
    }

    private fun pinchOut() {
        composeRule.onNodeWithTag("gestures").performTouchInput {
            pinch(
                Offset(
                    centerX - 40f,
                    centerY,
                ),
                Offset(
                    centerX + 40f,
                    centerY,
                ),
                Offset(
                    centerX - 100f,
                    centerY,
                ),
                Offset(
                    centerX + 100f,
                    centerY,
                ),
            )
        }
    }
}
