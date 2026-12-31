package dev.anilbeesetti.nextplayer.feature.player

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Player
import dev.anilbeesetti.nextplayer.core.model.MiniPlayerProgressStyle
import dev.anilbeesetti.nextplayer.core.model.TypographyStyle
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.core.ui.theme.typographyFor
import dev.anilbeesetti.nextplayer.feature.player.state.PlaybackSnapshot
import org.junit.After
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
class MiniPlayerTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()
    private val player = MiniPlayerTestPlayer()
    private var opened = 0
    private var stopped = 0

    @After
    fun tearDown() = composeRule.runOnIdle { player.release() }

    @Test
    fun titleMorphUsesIntermediateVariableWeightsAndMatchesBothEndpoints() {
        val typography = typographyFor(TypographyStyle.EXPRESSIVE)
        val early = typography.playbackTitleAt(0.25f)
        val late = typography.playbackTitleAt(0.75f)

        assertEquals(
            typography.compactPlaybackTitle,
            typography.playbackTitleAt(0f),
        )
        assertEquals(
            typography.expandedPlaybackTitle,
            typography.playbackTitleAt(1f),
        )
        assertEquals(
            FontWeight(625),
            early.fontWeight,
        )
        assertEquals(
            FontWeight(675),
            late.fontWeight,
        )
        assertNotEquals(
            typography.compactPlaybackTitle.fontFamily,
            early.fontFamily,
        )
        assertNotEquals(
            early.fontFamily,
            late.fontFamily,
        )
    }

    @Test
    fun pausedPlaybackStaysVisibleAndCanPlayAndPause() {
        showPlayer()
        composeRule.onNodeWithTag("mini_player").assertIsDisplayed()
        val buttons = listOf(
            R.string.player_controls_previous,
            R.string.play,
            R.string.player_controls_next,
        ).map { id ->
            composeRule.onNodeWithContentDescription(text(id)).getUnclippedBoundsInRoot()
        }
        buttons.forEach {
            assertEquals(
                36.dp,
                it.right - it.left,
            )
            assertEquals(
                36.dp,
                it.bottom - it.top,
            )
        }
        assertEquals(
            8.dp,
            buttons[1].left - buttons[0].right,
        )
        assertEquals(
            8.dp,
            buttons[2].left - buttons[1].right,
        )
        val bar = composeRule.onNodeWithTag("mini_player").getUnclippedBoundsInRoot()
        assertEquals(
            12.dp,
            bar.right - buttons.last().right,
        )
        composeRule.onNodeWithContentDescription(text(R.string.play)).performClick()
        composeRule.runOnIdle { assertTrue(player.playWhenReady) }
        composeRule.onNodeWithContentDescription(text(R.string.pause_playback)).performClick()
        composeRule.runOnIdle { assertFalse(player.playWhenReady) }
    }

    @Test
    fun artworkIsSquareByDefault() {
        showPlayer()
        val artwork = composeRule.onNodeWithTag(
            "compact_artwork",
            useUnmergedTree = true,
        ).getUnclippedBoundsInRoot()
        assertEquals(
            1f,
            (artwork.right - artwork.left) / (artwork.bottom - artwork.top),
            .01f,
        )
    }

    @Test
    fun bufferingPlaybackCanBePaused() {
        composeRule.runOnIdle {
            player.update {
                setPlaybackState(Player.STATE_BUFFERING).setPlayWhenReady(
                    true,
                    1,
                )
            }
        }
        showPlayer()
        composeRule.onNodeWithContentDescription(text(R.string.pause_playback)).performClick()
        composeRule.runOnIdle { assertFalse(player.playWhenReady) }
    }

    @Test
    fun localTapExpandsAndAccessibilityActionDismissesPlayback() {
        showPlayer()
        composeRule.onNodeWithTag("mini_player").performSemanticsAction(SemanticsActions.OnClick) {
            it()
        }
        val actions = composeRule.onNodeWithTag("mini_player").fetchSemanticsNode()
            .config[SemanticsActions.CustomActions]
        composeRule.runOnIdle { assertTrue(actions.first().action()) }
        composeRule.runOnIdle {
            assertEquals(
                1,
                opened,
            )
            assertEquals(
                1,
                stopped,
            )
        }
    }

    @Test
    fun emptyAndCompletedQueuesAreHidden() {
        showPlayer()
        composeRule.runOnIdle { player.update { setPlaybackState(Player.STATE_ENDED) } }
        composeRule.onNodeWithTag("mini_player").assertDoesNotExist()
        composeRule.runOnIdle {
            player.update {
                setPlaylist(
                    emptyList(),
                ).setCurrentMediaItemIndex(C.INDEX_UNSET).setPlaybackState(Player.STATE_IDLE)
            }
        }
        composeRule.onNodeWithTag("mini_player").assertDoesNotExist()
    }

    @Test
    fun progressStaysBoundedAfterTimelineChanges() {
        composeRule.runOnIdle {
            player.update { setContentPositionMs(120_000) }
            assertEquals(
                1f,
                PlaybackSnapshot.from(player).progress,
            )
            player.update {
                setPlaylist(
                    listOf(
                        player.item(
                            0,
                            0,
                        ),
                    ),
                )
            }
            assertEquals(
                0f,
                PlaybackSnapshot.from(player).progress,
            )
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun progressStyleChangesTheIndicatorWhileTheMiniPlayerIsVisible() {
        val style = mutableStateOf(MiniPlayerProgressStyle.OFF)
        composeRule.setContent {
            NextPlayerTheme {
                MiniPlayer(
                    player = player,
                    onOpenPlayer = {},
                    onStop = {},
                    snapshot = PlaybackSnapshot.from(player).copy(
                        position = 30_000,
                        duration = 60_000,
                    ),
                    progressStyle = style.value,
                )
            }
        }
        val bar = composeRule.onNodeWithTag("mini_player")
        val off = bar.captureToImage().toPixelMap()
        for (option in MiniPlayerProgressStyle.entries - MiniPlayerProgressStyle.OFF) {
            composeRule.runOnIdle { style.value = option }
            val pixels = bar.captureToImage().toPixelMap()
            assertFalse(off.buffer.contentEquals(pixels.buffer))
        }
        composeRule.runOnIdle { style.value = MiniPlayerProgressStyle.OFF }
        assertTrue(off.buffer.contentEquals(bar.captureToImage().toPixelMap().buffer))
    }

    private fun showPlayer() {
        composeRule.setContent {
            NextPlayerTheme {
                MiniPlayer(
                    player = player,
                    onOpenPlayer = { opened++ },
                    onStop = { stopped++ },
                )
            }
        }
    }

    private fun text(id: Int) = composeRule.activity.getString(id)
}
