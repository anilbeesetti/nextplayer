package dev.anilbeesetti.nextplayer.feature.player

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.media3.common.ForwardingPlayer
import dev.anilbeesetti.nextplayer.core.model.SeekbarStyle
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.state.rememberPlaybackSnapshot
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlaybackSeekControlTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()
    private val player = MiniPlayerTestPlayer()

    @After
    fun tearDown() = composeRule.runOnIdle { player.release() }

    @Test
    fun releasedSeekKeepsItsPositionUntilPlaybackCatchesUp() {
        var requestedPosition = 0L
        val delayedPlayer = object : ForwardingPlayer(player) {
            override fun seekTo(positionMs: Long) {
                requestedPosition = positionMs
            }
        }
        composeRule.setContent {
            NextPlayerTheme {
                PlaybackSeekControl(
                    player = delayedPlayer,
                    snapshot = rememberPlaybackSnapshot(delayedPlayer),
                    style = SeekbarStyle.FLAT,
                )
            }
        }
        val position = composeRule.onNodeWithTag("playback_position")
        position.assertTextEquals("00:10")

        val track = composeRule.onNodeWithTag(
            "playback_seek_track",
            useUnmergedTree = true,
        )
        track.performTouchInput {
            down(center)
            up()
        }
        composeRule.runOnIdle {
            assertEquals(
                30_000L,
                requestedPosition,
            )
        }
        position.assertTextEquals("00:30")

        composeRule.runOnIdle { player.seekTo(32_000) }
        position.assertTextEquals("00:32")
        composeRule.runOnIdle { player.seekTo(34_000) }
        position.assertTextEquals("00:34")
    }

    @Test
    fun flatTrackKeepsRoundedEndsWhileScrubbing() {
        composeRule.setContent {
            NextPlayerTheme {
                PlaybackSeekControl(
                    player = player,
                    snapshot = rememberPlaybackSnapshot(player),
                    style = SeekbarStyle.FLAT,
                )
            }
        }

        val track = composeRule.onNodeWithTag(
            "playback_seek_track",
            useUnmergedTree = true,
        )
        val resting = track.captureToImage().toPixelMap()
        track.performTouchInput { down(center) }
        val pressed = track.captureToImage().toPixelMap()
        track.performTouchInput { up() }

        // At 7 dp from the top, the thickened track fills the middle but its ends curve away.
        val y = pressed.height * 7 / 24
        val middle = pressed.width / 2
        assertFalse(resting[middle, y] == pressed[middle, y])
        assertEquals(
            resting[0, y],
            pressed[0, y],
        )
        assertEquals(
            resting[pressed.width - 1, y],
            pressed[pressed.width - 1, y],
        )
    }

    @Test
    fun stylesChangeTheTrackAndUseTheSameSeekAction() {
        val style = mutableStateOf(SeekbarStyle.WAVY)
        composeRule.setContent {
            NextPlayerTheme {
                PlaybackSeekControl(
                    player = player,
                    snapshot = rememberPlaybackSnapshot(player),
                    style = style.value,
                )
            }
        }

        val track = composeRule.onNodeWithTag(
            "playback_seek_track",
            useUnmergedTree = true,
        )
        val wavy = track.captureToImage().toPixelMap().buffer
        composeRule.runOnIdle { style.value = SeekbarStyle.FLAT }
        val flat = track.captureToImage().toPixelMap().buffer
        composeRule.runOnIdle { style.value = SeekbarStyle.CLASSIC }
        val classic = track.captureToImage().toPixelMap().buffer
        composeRule.runOnIdle { style.value = SeekbarStyle.THICK }
        val thick = track.captureToImage().toPixelMap().buffer
        assertFalse(thick.contentEquals(wavy))
        assertFalse(thick.contentEquals(flat))
        assertFalse(thick.contentEquals(classic))
        assertFalse(wavy.contentEquals(flat))
        assertFalse(flat.contentEquals(classic))
        assertFalse(wavy.contentEquals(classic))

        val seek = composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(R.string.player_controls_progress),
        )
        val time = composeRule.onNodeWithTag("playback_position")
        SeekbarStyle.entries.forEachIndexed { index, option ->
            val fraction = (index + 1) * 0.25f
            composeRule.runOnIdle { style.value = option }
            assertEquals(
                8.dp,
                time.getUnclippedBoundsInRoot().top - track.getUnclippedBoundsInRoot().bottom,
            )
            seek.performSemanticsAction(SemanticsActions.SetProgress) { it(fraction) }
            composeRule.runOnIdle {
                assertEquals(
                    (60_000 * fraction).toLong(),
                    player.currentPosition,
                )
            }
        }
    }
}
