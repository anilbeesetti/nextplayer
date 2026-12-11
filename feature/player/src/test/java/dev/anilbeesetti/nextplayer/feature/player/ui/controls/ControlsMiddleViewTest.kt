package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.LocalUseMaterialYouControls
import dev.anilbeesetti.nextplayer.feature.player.state.rememberMediaPresentationState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ControlsMiddleViewTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun enteringGroupFocusesPlayPauseIncludingReturnFromAnotherControl() {
        val groupFocusRequester = FocusRequester()
        val player = composeRule.runOnIdle { TestPlayer() }
        try {
            showControls(
                player = player,
                groupFocusRequester = groupFocusRequester,
            )
            val playPause = composeRule.onNodeWithContentDescription(
                composeRule.activity.getString(R.string.play_pause),
            )
            val next = composeRule.onNodeWithContentDescription(
                composeRule.activity.getString(R.string.player_controls_next),
            )

            composeRule.runOnIdle { groupFocusRequester.requestFocus() }
            playPause.assertIsFocused()

            playPause.performKeyInput { pressKey(Key.DirectionRight) }
            next.assertIsFocused()
            val otherControl = composeRule.onNodeWithTag(testTag = "other-control")
            otherControl.requestFocus().assertIsFocused()

            otherControl.performKeyInput { pressKey(Key.DirectionUp) }
            playPause.assertIsFocused()
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    fun bufferingHidesPlayPauseAndKeepsSkipButtonsInPlace() {
        val player = composeRule.runOnIdle { TestPlayer() }
        val groupFocusRequester = FocusRequester()
        try {
            showControls(
                player = player,
                groupFocusRequester = groupFocusRequester,
                useMaterialYou = true,
                showPlayPause = {
                    !rememberMediaPresentationState(player).showBufferingIndicator
                },
            )
            val playPause = composeRule.onNodeWithContentDescription(
                composeRule.activity.getString(R.string.play_pause),
            )
            val next = composeRule.onNodeWithContentDescription(
                composeRule.activity.getString(R.string.player_controls_next),
            )
            val nextBounds = next.getUnclippedBoundsInRoot()
            playPause.assertExists()

            composeRule.runOnIdle { player.setBuffering(true) }
            playPause.assertDoesNotExist()
            assertEquals(
                nextBounds,
                next.getUnclippedBoundsInRoot(),
            )
            next.requestFocus().assertIsFocused()

            composeRule.runOnIdle { player.setBuffering(false) }
            playPause.assertExists()
            assertEquals(
                nextBounds,
                next.getUnclippedBoundsInRoot(),
            )
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    fun activationKeysInvokeOnlyTheFocusedButton() = assertActivationKeys(useMaterialYou = false)

    @Test
    fun materialYouActivationKeysInvokeOnlyTheFocusedButton() =
        assertActivationKeys(useMaterialYou = true)

    private fun assertActivationKeys(useMaterialYou: Boolean) {
        val groupFocusRequester = FocusRequester()
        val player = composeRule.runOnIdle { TestPlayer() }
        try {
            showControls(
                player = player,
                groupFocusRequester = groupFocusRequester,
                useMaterialYou = useMaterialYou,
            )
            val playPause = composeRule.onNodeWithContentDescription(
                composeRule.activity.getString(R.string.play_pause),
            )
            val next = composeRule.onNodeWithContentDescription(
                composeRule.activity.getString(R.string.player_controls_next),
            )
            val previous = composeRule.onNodeWithContentDescription(
                composeRule.activity.getString(R.string.player_controls_previous),
            )
            composeRule.runOnIdle { groupFocusRequester.requestFocus() }

            for (key in listOf(
                Key.DirectionCenter,
                Key.Enter,
                Key.NumPadEnter,
            )) {
                playPause.performKeyInput { pressKey(key = key) }
                composeRule.runOnIdle { assertTrue(player.playWhenReady) }
                playPause.performKeyInput { pressKey(key = key) }
                composeRule.runOnIdle { assertFalse(player.playWhenReady) }
            }

            playPause.performKeyInput { pressKey(Key.DirectionRight) }
            next.assertIsFocused().performKeyInput { pressKey(Key.DirectionCenter) }
            composeRule.runOnIdle {
                assertEquals(
                    2,
                    player.currentMediaItemIndex,
                )
                assertFalse(player.playWhenReady)
            }

            playPause.requestFocus().performKeyInput { pressKey(Key.DirectionLeft) }
            previous.assertIsFocused().performKeyInput { pressKey(Key.DirectionCenter) }
            composeRule.runOnIdle {
                assertEquals(
                    1,
                    player.currentMediaItemIndex,
                )
                assertFalse(player.playWhenReady)
            }
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    fun materialYouButtonsSkipAndReflectPlaybackState() {
        val player = composeRule.runOnIdle { TestPlayer() }
        try {
            composeRule.setContent {
                NextPlayerTheme {
                    CompositionLocalProvider(LocalUseMaterialYouControls provides true) {
                        ControlsMiddleView(player = player)
                    }
                }
            }
            val playPause = composeRule.onNodeWithContentDescription(
                composeRule.activity.getString(R.string.play_pause),
            )
            val next = composeRule.onNodeWithContentDescription(
                composeRule.activity.getString(R.string.player_controls_next),
            )
            val previous = composeRule.onNodeWithContentDescription(
                composeRule.activity.getString(R.string.player_controls_previous),
            )

            playPause.assertIsOff().performTouchInput { click() }
            playPause.assertIsOn()
            next.performTouchInput { click() }
            composeRule.runOnIdle {
                assertEquals(
                    2,
                    player.currentMediaItemIndex,
                )
            }
            previous.performTouchInput { click() }
            composeRule.runOnIdle {
                assertEquals(
                    1,
                    player.currentMediaItemIndex,
                )
            }
            playPause.performTouchInput { click() }
            playPause.assertIsOff()
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun editorTransportCanShowEnabledColorsWhilePlaybackActionsStayDisabled() {
        var showEnabledColors by mutableStateOf(false)
        var useMaterialYou by mutableStateOf(false)
        composeRule.setContent {
            NextPlayerTheme {
                CompositionLocalProvider(LocalUseMaterialYouControls provides useMaterialYou) {
                    Surface(color = Color.Black) {
                        ControlsMiddleView(
                            player = null,
                            showEnabledColors = showEnabledColors,
                        )
                    }
                }
            }
        }
        val buttons = listOf(
            R.string.player_controls_previous,
            R.string.play_pause,
            R.string.player_controls_next,
        )
            .map { composeRule.onNodeWithContentDescription(composeRule.activity.getString(it)) }

        fun buttonColors() = buttons.map { button ->
            val pixels = button.assertIsNotEnabled().captureToImage().toPixelMap()
            List(pixels.width * pixels.height) { index ->
                pixels[index % pixels.width, index / pixels.width]
            }
        }

        for (materialYou in listOf(
            false,
            true,
        )) {
            composeRule.runOnIdle {
                useMaterialYou = materialYou
                showEnabledColors = false
            }
            val disabledColors = buttonColors()
            composeRule.runOnIdle { showEnabledColors = true }
            disabledColors.zip(buttonColors()).forEach { (disabled, shown) ->
                assertNotEquals(
                    disabled,
                    shown,
                )
            }
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun materialYouPlayPauseStaysCircularWhenPlayingAndPaused() {
        val player = composeRule.runOnIdle { TestPlayer() }
        try {
            showControls(
                player = player,
                groupFocusRequester = FocusRequester(),
                useMaterialYou = true,
            )
            val playPause = composeRule.onNodeWithContentDescription(
                composeRule.activity.getString(R.string.play_pause),
            )
            playPause.assertWidthIsEqualTo(64.dp).assertHeightIsEqualTo(64.dp)
            val play = playPause.captureToImage().toPixelMap()
            assertNotEquals(
                play[play.width / 2, play.height / 10],
                play[
                    play.width / 10,
                    play.height / 10,
                ],
            )

            playPause.performTouchInput { click() }
            playPause.assertWidthIsEqualTo(64.dp).assertHeightIsEqualTo(64.dp)
            val pause = playPause.captureToImage().toPixelMap()
            assertNotEquals(
                pause[pause.width / 2, pause.height / 10],
                pause[
                    pause.width / 10,
                    pause.height / 10,
                ],
            )
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    fun materialYouTransportKeepsItsBoundsDuringAndAfterPress() {
        val player = composeRule.runOnIdle { TestPlayer() }
        try {
            showControls(
                player = player,
                groupFocusRequester = FocusRequester(),
                useMaterialYou = true,
            )
            val previous = composeRule.onNodeWithContentDescription(
                composeRule.activity.getString(R.string.player_controls_previous),
            )
            val playPause = composeRule.onNodeWithContentDescription(
                composeRule.activity.getString(R.string.play_pause),
            )
            val next = composeRule.onNodeWithContentDescription(
                composeRule.activity.getString(R.string.player_controls_next),
            )
            previous.assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp)
            playPause.assertWidthIsEqualTo(64.dp).assertHeightIsEqualTo(64.dp)
            next.assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp)
            val buttons = listOf(
                previous,
                playPause,
                next,
            )
            val restingBounds = buttons.map { it.fetchSemanticsNode().boundsInRoot }
            composeRule.mainClock.autoAdvance = false

            for (button in buttons) {
                button.performTouchInput { down(center) }
                composeRule.mainClock.advanceTimeBy(160)
                assertEquals(
                    restingBounds,
                    buttons.map { it.fetchSemanticsNode().boundsInRoot },
                )

                button.performTouchInput { up() }
                composeRule.mainClock.advanceTimeBy(160)
                assertEquals(
                    restingBounds,
                    buttons.map { it.fetchSemanticsNode().boundsInRoot },
                )
            }
            playPause.assertIsOn()
        } finally {
            composeRule.mainClock.autoAdvance = true
            composeRule.runOnIdle { player.release() }
        }
    }

    private fun showControls(
        player: Player,
        groupFocusRequester: FocusRequester,
        useMaterialYou: Boolean = false,
        showPlayPause: @Composable () -> Boolean = { true },
    ) {
        composeRule.setContent {
            NextPlayerTheme {
                Column {
                    CompositionLocalProvider(LocalUseMaterialYouControls provides useMaterialYou) {
                        ControlsMiddleView(
                            modifier = Modifier.focusRequester(
                                focusRequester = groupFocusRequester,
                            ),
                            player = player,
                            showPlayPause = showPlayPause(),
                        )
                    }
                    Button(
                        modifier = Modifier.testTag(tag = "other-control"),
                        onClick = {},
                    ) { Text(text = "Other control") }
                }
            }
        }
    }

    private class TestPlayer : SimpleBasePlayer(Looper.getMainLooper()) {
        private var state = State.Builder()
            .setAvailableCommands(
                Player.Commands.Builder()
                    .addAll(
                        Player.COMMAND_GET_TIMELINE,
                        Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
                        Player.COMMAND_PLAY_PAUSE,
                        Player.COMMAND_SEEK_TO_NEXT,
                        Player.COMMAND_SEEK_TO_PREVIOUS,
                    )
                    .build(),
            )
            .setPlaylist(
                List(size = 3) { MediaItemData.Builder(it).setDurationUs(60_000_000).build() },
            )
            .setCurrentMediaItemIndex(1)
            .setContentPositionMs(0)
            .setPlaybackState(Player.STATE_READY)
            .build()

        override fun getState(): State = state

        fun setBuffering(buffering: Boolean) {
            state = state.buildUpon()
                .setPlaybackState(if (buffering) Player.STATE_BUFFERING else Player.STATE_READY)
                .build()
            invalidateState()
        }

        override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
            state = state.buildUpon().setPlayWhenReady(
                playWhenReady,
                Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST,
            ).build()
            return Futures.immediateVoidFuture()
        }

        override fun handleSeek(
            mediaItemIndex: Int,
            positionMs: Long,
            seekCommand: Int,
        ): ListenableFuture<*> {
            state = state.buildUpon().setCurrentMediaItemIndex(
                mediaItemIndex,
            ).setContentPositionMs(0).build()
            return Futures.immediateVoidFuture()
        }
    }
}
