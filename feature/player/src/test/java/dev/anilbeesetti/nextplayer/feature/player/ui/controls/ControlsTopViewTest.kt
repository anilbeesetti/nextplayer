package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ControlsTopViewTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun enteringGroupFocusesLockAndRightMovesToBackgroundPlay() {
        val groupFocusRequester = FocusRequester()

        composeRule.setContent {
            NextPlayerTheme {
                ControlsTopView(
                    modifier = Modifier.focusRequester(groupFocusRequester),
                    title = "Video",
                    inlineActionCount = 0,
                )
            }
        }

        val lock = node(R.string.controls_lock)
        val backgroundPlay = node(R.string.background_play)

        composeRule.runOnIdle {
            groupFocusRequester.requestFocus()
        }

        lock.assertIsFocused()
        lock.performKeyInput {
            pressKey(Key.DirectionRight)
        }
        backgroundPlay.assertIsFocused()
    }

    @Test
    fun narrowWidthShowsLockBackgroundAndMoreWithoutPlaylist() {
        var moreClicked = false

        setTopView(
            width = 360.dp,
            onMoreClick = { moreClicked = true },
        )

        node(R.string.controls_lock).assertExists()
        node(R.string.background_play).assertExists()
        node(R.string.now_playing).assertDoesNotExist()
        node(R.string.more).assertExists()
        node(R.string.audio_track).assertDoesNotExist()
        node(R.string.subtitle_track).assertDoesNotExist()
        node(R.string.more).performClick()

        composeRule.runOnIdle {
            assertTrue(moreClicked)
        }
    }

    @Test
    fun wideWidthShowsPlaylistLockBackgroundAndMore() {
        setTopView(width = 900.dp)

        node(R.string.controls_lock).assertExists()
        node(R.string.background_play).assertExists()
        node(R.string.now_playing).assertExists()
        node(R.string.more).assertExists()
        node(R.string.audio_track).assertDoesNotExist()
        node(R.string.subtitle_track).assertDoesNotExist()
    }

    @Test
    fun topActionsInvokeTheirCallbacks() {
        var lockClicked = false
        var backgroundClicked = false
        var playlistClicked = false
        var moreClicked = false

        composeRule.setContent {
            NextPlayerTheme {
                ControlsTopView(
                    title = "Video",
                    inlineActionCount = 1,
                    onLockControlsClick = { lockClicked = true },
                    onPlayInBackgroundClick = { backgroundClicked = true },
                    onPlaylistClick = { playlistClicked = true },
                    onMoreClick = { moreClicked = true },
                )
            }
        }

        node(R.string.controls_lock).performClick()
        node(R.string.background_play).performClick()
        node(R.string.now_playing).performClick()
        node(R.string.more).performClick()

        composeRule.runOnIdle {
            assertTrue(lockClicked)
            assertTrue(backgroundClicked)
            assertTrue(playlistClicked)
            assertTrue(moreClicked)
        }
    }

    private fun setTopView(width: Dp, onMoreClick: () -> Unit = {}) {
        composeRule.setContent {
            NextPlayerTheme {
                BoxWithConstraints(
                    modifier = Modifier.requiredWidth(width),
                ) {
                    ControlsTopView(
                        title = "Video",
                        inlineActionCount = inlineTopActionCount(maxWidth),
                        onMoreClick = onMoreClick,
                    )
                }
            }
        }
    }

    private fun node(stringRes: Int) = composeRule.onNodeWithContentDescription(
        composeRule.activity.getString(stringRes),
    )
}
