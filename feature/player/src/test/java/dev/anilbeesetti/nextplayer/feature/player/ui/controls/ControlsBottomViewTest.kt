package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Label
import androidx.media3.common.Metadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.TrackGroup
import androidx.media3.common.Tracks
import androidx.media3.extractor.metadata.Chapter
import androidx.media3.ui.compose.state.rememberProgressStateWithTickInterval
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dev.anilbeesetti.nextplayer.core.model.BottomControlAction
import dev.anilbeesetti.nextplayer.core.model.BottomControlSlot
import dev.anilbeesetti.nextplayer.core.model.BottomControlsArea
import dev.anilbeesetti.nextplayer.core.model.BottomControlsLayout
import dev.anilbeesetti.nextplayer.core.model.PlaybackControlsPosition
import dev.anilbeesetti.nextplayer.core.model.PlayerControlsLayout
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.model.SeekbarLayout
import dev.anilbeesetti.nextplayer.core.model.VideoContentScale
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.bottomControlPainter
import dev.anilbeesetti.nextplayer.core.ui.components.labelRes
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.LocalControlsVisibilityState
import dev.anilbeesetti.nextplayer.feature.player.LocalUseMaterialYouControls
import dev.anilbeesetti.nextplayer.feature.player.PlayerControls
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlaybackSpeedButton
import dev.anilbeesetti.nextplayer.feature.player.state.ControlsVisibilityState
import dev.anilbeesetti.nextplayer.feature.player.state.SeekGestureState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberChaptersState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberControlsVisibilityState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberVideoZoomAndContentScaleState
import dev.anilbeesetti.nextplayer.feature.player.ui.OverlayView
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ControlsBottomViewTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun repeatedKeyboardSeeksAccumulateBelowOneSecondWhilePaused() {
        val player = composeRule.runOnIdle { TestPlayer() }
        try {
            showControls(player = player)
            val seekbar = composeRule.onNode(
                SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo),
            )
            seekbar.requestFocus().assertIsFocused()

            repeat(times = 3) { index ->
                seekbar.performKeyInput { pressKey(Key.DirectionRight) }
                composeRule.runOnIdle {
                    assertEquals(
                        (index + 1) * 600L,
                        player.currentPosition,
                    )
                    assertFalse(player.playWhenReady)
                }
            }
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    fun pausedSeeksSelectChaptersAtExactSubsecondBoundaries() {
        val player = composeRule.runOnIdle { TestPlayer() }
        try {
            showControls(player = player)
            composeRule.runOnIdle { player.seekTo(1_500) }
            composeRule.onNodeWithText(text = "Second").assertExists()

            composeRule.runOnIdle { player.seekTo(1_750) }
            composeRule.onNodeWithText(text = "Third").assertExists()

            composeRule.runOnIdle { player.seekTo(1_749) }
            composeRule.onNodeWithText(text = "Second").assertExists()
            composeRule.runOnIdle { assertFalse(player.playWhenReady) }
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    fun timeLabelChangesOnWholeSecondsAndSwitchesToRemainingTime() {
        val player = composeRule.runOnIdle { TestPlayer() }
        try {
            showControls(player = player)
            composeRule.runOnIdle { player.seekTo(1_999) }
            composeRule.onNodeWithText(text = "00:01 / 01:00").performTouchInput { click() }
            composeRule.onNodeWithText(text = "-00:59 / 01:00").assertExists()

            composeRule.runOnIdle { player.seekTo(2_000) }
            composeRule.onNodeWithText(text = "-00:58 / 01:00").performTouchInput { click() }
            composeRule.onNodeWithText(text = "00:02 / 01:00").assertExists()
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun tappingTimePillRestartsControlsAutoHideTimeout() {
        val player = composeRule.runOnIdle { TestPlayer() }
        val playingPlayer = composeRule.runOnIdle { TestPlayer(playWhenReady = true) }
        val scope = TestScope()
        val controls = ControlsVisibilityState(
            player = playingPlayer,
            hideAfter = 4.seconds,
            scope = scope.backgroundScope,
        )
        try {
            showControls(
                player = player,
                controlsVisible = { controls.controlsVisible },
                controlsVisibilityState = controls,
            )
            composeRule.runOnIdle {
                assertTrue(playingPlayer.isPlaying)
                controls.showControls()
                scope.advanceTimeBy(3.seconds.inWholeMilliseconds)
            }
            val time = composeRule.onNodeWithText(
                text = " / 01:00",
                substring = true,
            )
            time.performTouchInput { click() }

            composeRule.runOnIdle {
                scope.advanceTimeBy(2.seconds.inWholeMilliseconds)
                scope.runCurrent()
            }
            time.assertIsDisplayed()

            composeRule.runOnIdle {
                scope.advanceTimeBy(2.seconds.inWholeMilliseconds)
                scope.runCurrent()
            }
            time.assertDoesNotExist()
        } finally {
            composeRule.runOnIdle {
                playingPlayer.release()
                player.release()
            }
        }
    }

    @Test
    @Config(qualifiers = "w600dp-h800dp-port")
    fun upFromSeekbarEntersTimeThenRightVisitsChaptersAndSpeed() {
        val player = composeRule.runOnIdle { TestPlayer() }
        try {
            showControls(player = player)
            val seekbar = composeRule.onNode(
                SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo),
            )
            seekbar.requestFocus().performKeyInput { pressKey(Key.DirectionUp) }
            composeRule.onNodeWithText(text = "00:00 / 01:00")
                .assertIsFocused()
                .performKeyInput { pressKey(Key.DirectionCenter) }
            composeRule.onNodeWithText(text = "-01:00 / 01:00")
                .assertIsFocused()
                .performKeyInput { pressKey(Key.DirectionRight) }
            composeRule.onNodeWithText(text = "Opening")
                .assertIsFocused()
                .performKeyInput { pressKey(Key.DirectionRight) }
            composeRule.onNodeWithText(text = "1X")
                .assertIsFocused()
                .performKeyInput { pressKey(Key.DirectionDown) }
            seekbar.assertIsFocused().performKeyInput { pressKey(Key.DirectionUp) }
            composeRule.onNodeWithText(text = "-01:00 / 01:00").assertIsFocused()
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w360dp-h800dp-port")
    fun longPressResetsTheSelectedSpeedWithHapticsAndDoesNotOpenTheOverlay() {
        val player = composeRule.runOnIdle { TestPlayer(playbackSpeed = 1.5f) }
        val haptics = mutableListOf<HapticFeedbackType>()
        val feedback = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                haptics.add(hapticFeedbackType)
            }
        }
        var clicks = 0
        try {
            composeRule.setContent {
                NextPlayerTheme {
                    CompositionLocalProvider(LocalHapticFeedback provides feedback) {
                        PlaybackSpeedButton(
                            player = player,
                            onClick = { clicks++ },
                        )
                    }
                }
            }
            val speed = composeRule.onNodeWithContentDescription(
                composeRule.activity.getString(R.string.select_playback_speed),
            ).assertIsSelected()
            composeRule.onNodeWithText(text = "1.50X").assertIsDisplayed()
            speed.performTouchInput { down(center) }
            composeRule.mainClock.advanceTimeBy(650)
            speed.performTouchInput { up() }
            speed.assertIsNotSelected()
            composeRule.onNodeWithText(text = "1X").assertIsDisplayed()
            composeRule.runOnIdle {
                assertEquals(
                    listOf(HapticFeedbackType.LongPress),
                    haptics,
                )
                assertEquals(
                    0,
                    clicks,
                )
            }
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    @Config(qualifiers = "w416dp-h800dp-port")
    fun bottomTransportKeepsEveryActionOnWideScreens() {
        assertBottomTransport(
            placement = BottomActionPlacement.ALL,
            useMaterialYou = true,
        )
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-port")
    fun bottomTransportMovesInnerActionsOnNarrowScreens() {
        assertBottomTransport(placement = BottomActionPlacement.OUTER_ONLY)
    }

    @Test
    @Config(qualifiers = "w300dp-h800dp-port")
    fun bottomTransportMovesAllUtilityActionsOnVeryNarrowScreens() {
        assertBottomTransport(
            placement = BottomActionPlacement.TRANSPORT_ONLY,
            useMaterialYou = true,
        )
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-port")
    fun bottomTransportMovesBackgroundFallbackWhenPictureInPictureIsUnavailable() {
        assertBottomTransport(
            placement = BottomActionPlacement.OUTER_ONLY,
            isPipSupported = false,
        )
    }

    private fun assertBottomTransport(
        placement: BottomActionPlacement,
        useMaterialYou: Boolean = false,
        isPipSupported: Boolean = true,
    ) {
        val player = composeRule.runOnIdle { TestPlayer() }
        val seekGestureState = SeekGestureState(player = player)
        var openedOverlay: OverlayView? = null
        var layout by mutableStateOf(BottomControlsLayout.Default)
        var timePreferences by mutableStateOf(
            PlayerPreferences(controlsLayout = PlayerControlsLayout.BOTTOM),
        )
        try {
            composeRule.setContent {
                NextPlayerTheme {
                    CompositionLocalProvider(LocalUseMaterialYouControls provides useMaterialYou) {
                        val progress = rememberProgressStateWithTickInterval(player = player)
                        val controlsVisibility = rememberControlsVisibilityState(
                            player = player,
                            hideAfter = Duration.INFINITE,
                            initiallyVisible = true,
                        )
                        val zoomState = rememberVideoZoomAndContentScaleState(
                            player = player,
                            initialContentScale = VideoContentScale.BEST_FIT,
                            enableZoomGesture = true,
                            enablePanGesture = true,
                        )
                        PlayerControls(
                            player = player,
                            title = "Video",
                            playerPreferences = timePreferences,
                            videoDecoderMode = null,
                            inlineActionCount = if (placement ==
                                BottomActionPlacement.ALL
                            ) {
                                3
                            } else {
                                0
                            },
                            controlsVisibilityState = controlsVisibility,
                            seekGestureState = seekGestureState,
                            videoZoomAndContentScaleState = zoomState,
                            progressState = progress,
                            chaptersState = rememberChaptersState(
                                player = player,
                                progressState = progress,
                            ),
                            isPipSupported = isPipSupported,
                            showPlayPause = true,
                            onShowOverlay = { openedOverlay = it },
                            onBackClick = {},
                            onToggleTimeDisplay = { atEnd ->
                                timePreferences = if (atEnd) {
                                    timePreferences.copy(
                                        showRemainingTime = false,
                                        showRemainingTimeAtEnd =
                                            !timePreferences.showRemainingTimeAtEnd,
                                    )
                                } else {
                                    timePreferences.copy(
                                        showRemainingTime = !timePreferences.showRemainingTime,
                                        showRemainingTimeAtEnd = false,
                                    )
                                }
                            },
                            bottomControlActions = PlayerBottomControlActions(
                                layout = layout,
                                isPipSupported = isPipSupported,
                                hasChapters = true,
                                isTv = false,
                                seekbarLayout = timePreferences.effectiveSeekbarLayout,
                            ),
                            controlButton = playerControlButtons(
                                player = player,
                                videoDecoderMode = null,
                                controlsVisibilityState = controlsVisibility,
                                videoZoomAndContentScaleState = zoomState,
                                onPictureInPictureClick = {},
                                onPlayInBackgroundClick = {},
                                onShowOverlay = { openedOverlay = it },
                            ),
                        )
                    }
                }
            }
            val seekbar = composeRule.onNode(
                SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo),
            ).fetchSemanticsNode().boundsInRoot
            val transportButton = composeRule.onNodeWithContentDescription(
                composeRule.activity.getString(R.string.play_pause),
            ).assertIsDisplayed()
                .assertWidthIsEqualTo(56.dp)
                .assertHeightIsEqualTo(56.dp)
            val transport = transportButton.fetchSemanticsNode().boundsInRoot

            assertTrue(transport.top >= seekbar.bottom)
            val position = composeRule.onNodeWithText("00:00")
            val positionBounds = position.fetchSemanticsNode().boundsInRoot
            val duration = composeRule.onNodeWithText("01:00")
            val durationBounds = duration.fetchSemanticsNode().boundsInRoot
            assertTrue(
                "Expected position $positionBounds before seekbar $seekbar",
                positionBounds.right <= seekbar.left,
            )
            assertTrue(
                "Expected duration $durationBounds after seekbar $seekbar",
                durationBounds.left >= seekbar.right,
            )
            assertEquals(
                positionBounds.center.y,
                durationBounds.center.y,
                1f,
            )
            val chapters = composeRule.onNodeWithContentDescription(
                composeRule.activity.getString(R.string.chapters),
            ).assertIsDisplayed()
            assertTrue(chapters.fetchSemanticsNode().boundsInRoot.bottom < seekbar.top)
            composeRule.onNodeWithText("Opening").assertDoesNotExist()
            val secondaryStart = if (isPipSupported) {
                R.string.background_play
            } else {
                R.string.select_playback_speed
            }
            val outerEnd = if (isPipSupported) R.string.player_pip else R.string.background_play
            if (placement == BottomActionPlacement.ALL) {
                val queue = composeRule.onNodeWithContentDescription(
                    composeRule.activity.getString(R.string.now_playing),
                ).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
                assertTrue(queue.bottom < seekbar.top)
            }
            val actions = listOf(
                Triple(
                    R.string.controls_lock,
                    placement.keepOuterActions,
                    true,
                ),
                Triple(
                    secondaryStart,
                    placement.keepInnerActions,
                    true,
                ),
                Triple(
                    R.string.video_zoom,
                    placement.keepInnerActions,
                    false,
                ),
                Triple(
                    outerEnd,
                    placement.keepOuterActions,
                    false,
                ),
            )
            for ((label, belowSeekbar, onStart) in actions) {
                val bounds = composeRule.onNodeWithContentDescription(
                    composeRule.activity.getString(label),
                ).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
                if (belowSeekbar) {
                    assertEquals(
                        transport.center.y,
                        bounds.center.y,
                        1f,
                    )
                    assertTrue(
                        if (onStart) {
                            bounds.right <= transport.left
                        } else {
                            bounds.left >=
                                transport.right
                        },
                    )
                } else {
                    assertTrue(bounds.bottom < seekbar.top)
                }
            }
            composeRule.onAllNodesWithContentDescription(
                composeRule.activity.getString(R.string.background_play),
            ).assertCountEquals(1)
            composeRule.onAllNodesWithContentDescription(
                composeRule.activity.getString(R.string.player_pip),
            ).assertCountEquals(if (isPipSupported) 1 else 0)

            val remaining = composeRule.onNodeWithText("-01:00")
            position.performTouchInput { click() }
            assertTrue(remaining.fetchSemanticsNode().boundsInRoot.right <= seekbar.left)

            duration.performTouchInput { click() }
            position.assertIsDisplayed()
            assertTrue(remaining.fetchSemanticsNode().boundsInRoot.left >= seekbar.right)

            position.performTouchInput { click() }
            duration.assertIsDisplayed()
            assertTrue(remaining.fetchSemanticsNode().boundsInRoot.right <= seekbar.left)

            duration.performTouchInput { click() }
            remaining.performTouchInput { click() }
            duration.assertIsDisplayed()
            position.assertIsDisplayed()
            chapters.performTouchInput { click() }
            composeRule.runOnIdle {
                assertEquals(
                    OverlayView.CHAPTERS,
                    openedOverlay,
                )
            }
            composeRule.runOnIdle {
                seekGestureState.onSeek(30_000)
                assertTrue(seekGestureState.isSeeking)
            }
            listOf(
                R.string.player_controls_previous,
                R.string.play_pause,
                R.string.player_controls_next,
            ).forEach { label ->
                composeRule.onNodeWithContentDescription(
                    composeRule.activity.getString(label),
                ).assertIsDisplayed()
            }
            composeRule.runOnIdle { seekGestureState.onSeekEnd() }
            if (placement == BottomActionPlacement.ALL && isPipSupported) {
                val queue = composeRule.onNodeWithContentDescription(
                    composeRule.activity.getString(R.string.now_playing),
                )
                val subtitle = composeRule.onNodeWithContentDescription(
                    composeRule.activity.getString(R.string.subtitle_track),
                )
                val pip = composeRule.onNodeWithContentDescription(
                    composeRule.activity.getString(R.string.player_pip),
                )
                val zoom = composeRule.onNodeWithContentDescription(
                    composeRule.activity.getString(R.string.video_zoom),
                )
                val queueRight = queue.fetchSemanticsNode().boundsInRoot.right
                val pipRight = pip.fetchSemanticsNode().boundsInRoot.right
                composeRule.runOnIdle {
                    layout = layout
                        .assign(
                            BottomControlSlot(
                                BottomControlsArea.TITLE,
                                3,
                            ),
                            null,
                        )
                        .assign(
                            BottomControlSlot(
                                BottomControlsArea.AFTER_PLAYBACK,
                                1,
                            ),
                            null,
                        )
                }
                queue.assertDoesNotExist()
                pip.assertDoesNotExist()
                assertEquals(
                    queueRight,
                    subtitle.fetchSemanticsNode().boundsInRoot.right,
                    1f,
                )
                assertEquals(
                    pipRight,
                    zoom.fetchSemanticsNode().boundsInRoot.right,
                    1f,
                )

                val originalCenter = transport.center
                val zoomBounds = zoom.fetchSemanticsNode().boundsInRoot
                for (position in listOf(
                    PlaybackControlsPosition.CENTER,
                    PlaybackControlsPosition.START,
                    PlaybackControlsPosition.END,
                )) {
                    composeRule.runOnIdle {
                        layout =
                            layout.copy(playbackControlsPosition = position)
                    }
                    val movedCenter = transportButton.fetchSemanticsNode().boundsInRoot.center
                    when (position) {
                        PlaybackControlsPosition.CENTER -> {
                            val screenCenter = composeRule.onRoot()
                                .fetchSemanticsNode().boundsInRoot.center
                            assertEquals(
                                screenCenter.x,
                                movedCenter.x,
                                1f,
                            )
                            assertEquals(
                                screenCenter.y,
                                movedCenter.y,
                                1f,
                            )
                        }

                        PlaybackControlsPosition.START -> {
                            assertEquals(
                                originalCenter.y,
                                movedCenter.y,
                                1f,
                            )
                            assertTrue(movedCenter.x < originalCenter.x)
                        }

                        PlaybackControlsPosition.END -> {
                            assertEquals(
                                originalCenter.y,
                                movedCenter.y,
                                1f,
                            )
                            assertTrue(movedCenter.x > originalCenter.x)
                        }

                        PlaybackControlsPosition.BOTTOM -> error("Expected a different position")
                    }
                    if (position != PlaybackControlsPosition.CENTER) {
                        val previous = composeRule.onNodeWithContentDescription(
                            composeRule.activity.getString(R.string.player_controls_previous),
                        ).fetchSemanticsNode().boundsInRoot
                        val next = composeRule.onNodeWithContentDescription(
                            composeRule.activity.getString(R.string.player_controls_next),
                        ).fetchSemanticsNode().boundsInRoot
                        val lock = composeRule.onNodeWithContentDescription(
                            composeRule.activity.getString(R.string.controls_lock),
                        ).fetchSemanticsNode().boundsInRoot
                        val movedZoom = zoom.fetchSemanticsNode().boundsInRoot
                        assertEquals(
                            zoomBounds.center.y,
                            movedZoom.center.y,
                            1f,
                        )
                        if (position == PlaybackControlsPosition.START) {
                            assertTrue(next.right <= lock.left)
                            assertTrue(lock.right <= movedZoom.left)
                        } else {
                            assertTrue(lock.right <= movedZoom.left)
                            assertTrue(movedZoom.right <= previous.left)
                        }
                    } else {
                        val movedZoom = zoom.fetchSemanticsNode().boundsInRoot
                        val utilityCenterShift = with(composeRule.density) {
                            ((BottomPlayPauseSize - BottomUtilityButtonWidth) / 2).toPx()
                        }
                        assertEquals(
                            zoomBounds.center.y + utilityCenterShift,
                            movedZoom.center.y,
                            1f,
                        )
                        assertTrue(movedZoom.left < zoomBounds.left)
                    }
                }
                composeRule.runOnIdle {
                    timePreferences = timePreferences.copy(seekbarLayout = SeekbarLayout.TIME_ABOVE)
                    layout = layout.assign(
                        BottomControlSlot(
                            BottomControlsArea.ABOVE_SEEKBAR,
                            0,
                        ),
                        BottomControlAction.SPEED,
                    ).assign(
                        BottomControlSlot(
                            BottomControlsArea.ABOVE_SEEKBAR,
                            1,
                        ),
                        BottomControlAction.DECODER,
                    )
                }
                listOf(
                    R.string.select_playback_speed,
                    R.string.select_decoders,
                ).forEach { label ->
                    composeRule.onNodeWithContentDescription(composeRule.activity.getString(label))
                        .assertWidthIsEqualTo(36.dp)
                        .assertHeightIsEqualTo(36.dp)
                }
            }
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-port")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun longVideoMovesSpeedAndRotateBelowSeekbarOnNarrowPlayer() {
        assertControlRows(compact = true)
    }

    @Test
    @Config(qualifiers = "w600dp-h800dp-port")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun widePlayerKeepsSpeedAndRotateAboveSeekbar() {
        assertControlRows(compact = false)
    }

    @Test
    @Config(qualifiers = "w800dp-h800dp-land")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun narrowPlayerInWideWindowMovesSpeedAndRotateBelowSeekbar() {
        assertControlRows(
            compact = true,
            modifier = Modifier.width(360.dp),
        )
    }

    private fun assertControlRows(compact: Boolean, modifier: Modifier = Modifier) {
        val longTitle = "[SponsorBlock]: Cinematic - Rooftop cigars and a very long chapter title"
        val player = composeRule.runOnIdle {
            TestPlayer(
                firstChapterTitle = longTitle,
                durationMs = 10_800_000,
            )
        }
        try {
            showControls(
                player = player,
                modifier = modifier,
            )
            composeRule.onNodeWithText(text = "00:00 / 3:00:00").performTouchInput { click() }
            composeRule.onNodeWithText(text = "-3:00:00 / 3:00:00").assertIsDisplayed()
            val chapter = composeRule.onNodeWithText(text = longTitle).assertIsDisplayed()
            val seekbarBounds = composeRule.onNode(
                SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo),
            ).fetchSemanticsNode().boundsInRoot
            if (compact) {
                composeRule.onNodeWithContentDescription(
                    composeRule.activity.getString(R.string.screen_rotation),
                ).performScrollTo()
                val shuffle = composeRule.onNodeWithContentDescription(
                    composeRule.activity.getString(R.string.shuffle_off),
                ).fetchSemanticsNode().boundsInRoot
                val speed = composeRule.onNodeWithContentDescription(
                    composeRule.activity.getString(R.string.select_playback_speed),
                ).assertWidthIsEqualTo(40.dp).assertHeightIsEqualTo(40.dp)
                    .fetchSemanticsNode().boundsInRoot
                val rotation = composeRule.onNodeWithContentDescription(
                    composeRule.activity.getString(R.string.screen_rotation),
                ).assertWidthIsEqualTo(40.dp).assertHeightIsEqualTo(40.dp)
                    .fetchSemanticsNode().boundsInRoot
                assertTrue(speed.left >= shuffle.right)
                assertTrue(rotation.left >= speed.right)
            }
            listOf(
                R.string.select_playback_speed,
                R.string.screen_rotation,
            ).forEach { resource ->
                val description = composeRule.activity.getString(resource)
                composeRule.onAllNodesWithContentDescription(description).assertCountEquals(1)
                val bounds = composeRule.onNodeWithContentDescription(description)
                    .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
                assertTrue(
                    "Control must be ${if (compact) "below" else "above"} the seekbar",
                    if (compact) {
                        bounds.top >= seekbarBounds.bottom
                    } else {
                        bounds.bottom <=
                            seekbarBounds.top
                    },
                )
            }
            if (compact) {
                val minimumChapterWidth = with(composeRule.density) { 100.dp.toPx() }
                assertTrue(chapter.fetchSemanticsNode().boundsInRoot.width >= minimumChapterWidth)
            }
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-port")
    fun centeredControlsCanPlaceTimePillsOnTheSides() {
        val player = composeRule.runOnIdle { TestPlayer() }
        try {
            showControls(
                player = player,
                seekbarLayout = SeekbarLayout.TIME_ON_SIDES,
                resumePrompt = { { Text("Resume prompt") } },
            )
            val seekbar = composeRule.onNode(
                SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo),
            ).fetchSemanticsNode().boundsInRoot
            val position = composeRule.onNodeWithText("00:00").assertIsDisplayed()
            val duration = composeRule.onNodeWithText("01:00").assertIsDisplayed()
            assertTrue(position.fetchSemanticsNode().boundsInRoot.right <= seekbar.left)
            assertTrue(duration.fetchSemanticsNode().boundsInRoot.left >= seekbar.right)
            val prompt = composeRule.onNodeWithText(
                "Resume prompt",
            ).fetchSemanticsNode().boundsInRoot
            assertTrue(prompt.bottom <= seekbar.top)
            composeRule.onNodeWithText("Opening").assertIsDisplayed()

            position.performTouchInput { click() }
            composeRule.onNodeWithText("-01:00").assertIsDisplayed()
            duration.assertIsDisplayed()
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    fun bottomControlsCanPlaceCombinedTimeAboveSeekbar() {
        val player = composeRule.runOnIdle { TestPlayer() }
        try {
            showControls(
                player = player,
                seekbarLayout = SeekbarLayout.TIME_ABOVE,
                bottomTransport = { Text("Playback controls") },
            )
            val seekbar = composeRule.onNode(
                SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo),
            ).fetchSemanticsNode().boundsInRoot
            val time = composeRule.onNodeWithText("00:00 / 01:00").fetchSemanticsNode().boundsInRoot
            val chapter = composeRule.onNodeWithText("Opening").fetchSemanticsNode().boundsInRoot
            val transport = composeRule.onNodeWithText(
                "Playback controls",
            ).fetchSemanticsNode().boundsInRoot
            assertTrue(time.bottom <= seekbar.top)
            assertTrue(chapter.left >= time.right && chapter.bottom <= seekbar.top)
            assertTrue(transport.top >= seekbar.bottom)
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    fun resumePromptMovesWithControlsAndCanDismissWhileTheyAreHidden() {
        val player = composeRule.runOnIdle { TestPlayer() }
        val controlsVisible = mutableStateOf(true)
        val promptVisible = mutableStateOf(true)
        try {
            showControls(
                player = player,
                controlsVisible = { controlsVisible.value },
                resumePrompt = {
                    if (promptVisible.value) {
                        { Text("Resume prompt") }
                    } else {
                        null
                    }
                },
            )
            val prompt = composeRule.onNodeWithText("Resume prompt")
            val time = composeRule.onNodeWithText("00:00 / 01:00")
            val shownBounds = prompt.fetchSemanticsNode().boundsInRoot
            assertTrue(shownBounds.bottom <= time.fetchSemanticsNode().boundsInRoot.top)

            composeRule.runOnIdle { controlsVisible.value = false }
            time.assertDoesNotExist()
            val hiddenBounds = prompt.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertTrue(hiddenBounds.top > shownBounds.top)

            composeRule.runOnIdle { controlsVisible.value = true }
            assertEquals(
                shownBounds,
                prompt.fetchSemanticsNode().boundsInRoot,
            )
            time.assertIsDisplayed()

            composeRule.runOnIdle {
                controlsVisible.value = false
                promptVisible.value = false
            }
            prompt.assertDoesNotExist()
            time.assertDoesNotExist()
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    private fun showControls(
        player: Player,
        modifier: Modifier = Modifier,
        controlsVisible: () -> Boolean = { true },
        resumePrompt: () -> (@Composable () -> Unit)? = { null },
        useMaterialYou: Boolean = false,
        controlsVisibilityState: ControlsVisibilityState? = null,
        seekbarLayout: SeekbarLayout = SeekbarLayout.TIME_ABOVE,
        bottomTransport: (@Composable () -> Unit)? = null,
    ) {
        composeRule.setContent {
            NextPlayerTheme {
                val progress = rememberProgressStateWithTickInterval(player = player)
                var showRemainingTime by remember { mutableStateOf(value = false) }
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.BottomStart,
                ) {
                    CompositionLocalProvider(
                        LocalUseMaterialYouControls provides useMaterialYou,
                        LocalControlsVisibilityState provides controlsVisibilityState,
                    ) {
                        ControlsBottomView(
                            modifier = modifier,
                            player = player,
                            progressState = progress,
                            chaptersState = rememberChaptersState(
                                player = player,
                                progressState = progress,
                            ),
                            controlsAlignment = Alignment.Start,
                            utilityButton = { action ->
                                PlayerActionButton(
                                    icon = bottomControlPainter(action),
                                    label = action.labelRes,
                                    onClick = {},
                                )
                            },
                            isPipSupported = true,
                            showRemainingTime = showRemainingTime,
                            onToggleTimeDisplay = { showRemainingTime = !showRemainingTime },
                            onChaptersClick = {},
                            onPlaybackSpeedClick = {},
                            onSeek = player::seekTo,
                            onSeekEnd = {},
                            controlsVisible = controlsVisible(),
                            resumePrompt = resumePrompt(),
                            seekbarLayout = seekbarLayout,
                            bottomTransport = bottomTransport,
                        )
                    }
                }
            }
        }
    }

    private class TestPlayer(
        firstChapterTitle: String = "Opening",
        durationMs: Long = 60_000,
        playbackSpeed: Float = 1f,
        playWhenReady: Boolean = false,
    ) : SimpleBasePlayer(Looper.getMainLooper()) {
        private val chapters = listOf(
            0L to firstChapterTitle,
            1_500L to "Second",
            1_750L to "Third",
        ).map { (start, title) ->
            Chapter.Builder().setStartTimeMs(start).setTitle(
                Label(
                    null,
                    title,
                ),
            ).build()
        }
        private val tracks = Tracks(
            listOf(
                Tracks.Group(
                    TrackGroup(
                        Format.Builder().setSampleMimeType(
                            MimeTypes.VIDEO_H264,
                        ).setMetadata(Metadata(chapters)).build(),
                    ),
                    false,
                    intArrayOf(C.FORMAT_HANDLED),
                    booleanArrayOf(true),
                ),
            ),
        )
        private var state = State.Builder()
            .setAvailableCommands(
                Player.Commands.Builder()
                    .addAll(
                        Player.COMMAND_GET_TIMELINE,
                        Player.COMMAND_GET_TRACKS,
                        Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
                        Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                        Player.COMMAND_SET_SPEED_AND_PITCH,
                    )
                    .build(),
            )
            .setPlaylist(
                listOf(
                    MediaItemData.Builder(
                        "chapters",
                    ).setDurationUs(durationMs * 1_000).setTracks(tracks).build(),
                ),
            )
            .setContentPositionMs(0)
            .setPlaybackParameters(PlaybackParameters(playbackSpeed))
            .setPlaybackState(Player.STATE_READY)
            .setPlayWhenReady(
                playWhenReady,
                Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST,
            )
            .build()

        override fun getState(): State = state

        override fun handleSetPlaybackParameters(
            playbackParameters: PlaybackParameters,
        ): ListenableFuture<*> {
            state = state.buildUpon().setPlaybackParameters(playbackParameters).build()
            return Futures.immediateVoidFuture()
        }

        override fun handleSeek(
            mediaItemIndex: Int,
            positionMs: Long,
            seekCommand: Int,
        ): ListenableFuture<*> {
            state = state.buildUpon()
                .setContentPositionMs(positionMs)
                .setPositionDiscontinuity(
                    Player.DISCONTINUITY_REASON_SEEK,
                    positionMs,
                )
                .build()
            return Futures.immediateVoidFuture()
        }
    }
}
