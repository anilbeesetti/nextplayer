package dev.anilbeesetti.nextplayer.feature.player

import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackConnection
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackPresentation
import dev.anilbeesetti.nextplayer.feature.player.state.PlaybackSnapshot
import org.junit.After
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
@Config(
    sdk = [36],
    qualifiers = "w411dp-h915dp-port",
)
class ExpandedPlaybackBackTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()
    private val expanded = mutableStateOf(false)
    private val showScreenBackHandler = mutableStateOf(false)
    private var screenBackCount = 0
    private lateinit var player: MiniPlayerTestPlayer
    private lateinit var queueSheet: PlaybackQueueSheet

    @After
    fun tearDown() = composeRule.runOnIdle { player.release() }

    @Test
    fun predictiveBackMovesTheSheetAndRestoresItOnCancellation() {
        showPlayer()
        // A destination reached while the mini player is visible registers its own handler.
        composeRule.runOnIdle { showScreenBackHandler.value = true }
        composeRule.runOnIdle { expanded.value = true }
        val fullyOpenTop = sheetTop()

        swipeBack()
        assertTrue(sheetTop() > fullyOpenTop)
        assertTrue(expanded.value)
        composeRule.runOnIdle {
            composeRule.activity.onBackPressedDispatcher.dispatchOnBackCancelled()
        }
        assertEquals(
            fullyOpenTop,
            sheetTop(),
        )
        assertTrue(expanded.value)

        swipeBack()
        pressBack()
        composeRule.onNodeWithTag("mini_player").assertIsDisplayed()
        assertFalse(expanded.value)
        assertEquals(
            0,
            screenBackCount,
        )
        pressBack()
        assertEquals(
            1,
            screenBackCount,
        )
    }

    @Test
    fun backClosesNextUpBeforeCollapsingNowPlaying() {
        expanded.value = true
        showPlayer()
        val fullyOpenTop = sheetTop()
        composeRule.runOnIdle { queueSheet.snapTo(QueueStage.HALF) }

        swipeBack()
        assertEquals(
            fullyOpenTop,
            sheetTop(),
        )
        pressBack()
        assertEquals(
            QueueStage.PLAYER,
            queueSheet.stage,
        )
        assertTrue(expanded.value)

        pressBack()
        composeRule.onNodeWithTag("mini_player").assertIsDisplayed()
        assertFalse(expanded.value)
    }

    @Test
    @Config(qualifiers = "w915dp-h411dp-land")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun landscapeCollapseClipsTheBackButtonAtTheSheetEdge() {
        expanded.value = true
        showPlayer()
        val restingBounds = composeRule.onNodeWithTag("landscape_collapse")
            .getUnclippedBoundsInRoot()

        swipeBack()
        composeRule.onNodeWithTag("transition_artwork").assertIsDisplayed()
        val transitionButton = composeRule.onNodeWithTag("transition_landscape_collapse")
        assertEquals(
            restingBounds,
            transitionButton.getUnclippedBoundsInRoot(),
        )
        assertTrue(restingBounds.bottom < sheetTop())
        val pixels = composeRule.onRoot().captureToImage().toPixelMap()
        with(composeRule.density) {
            val x = ((restingBounds.left + restingBounds.right) / 2).roundToPx()
            val y = ((restingBounds.top + restingBounds.bottom) / 2).roundToPx()
            assertEquals(
                pixels[restingBounds.right.roundToPx() + 2, y],
                pixels[x, y],
            )
        }
        composeRule.runOnIdle {
            composeRule.activity.onBackPressedDispatcher.dispatchOnBackCancelled()
        }
        transitionButton.assertDoesNotExist()
    }

    @Test
    fun queueSwipeDuringExpansionOvershootClearsTheTransitionArtwork() {
        showPlayer()
        val clock = composeRule.mainClock
        clock.autoAdvance = false
        try {
            composeRule.runOnUiThread { expanded.value = true }
            var caughtOvershoot = false
            for (frame in 0 until 60) {
                clock.advanceTimeByFrame()
                val sheet = composeRule.onAllNodesWithTag("playback_sheet").fetchSemanticsNodes()
                if (sheet.isNotEmpty() && sheetTop() < 0.dp) {
                    caughtOvershoot = true
                    break
                }
            }
            assertTrue(
                "The opening spring must overshoot before the swipe",
                caughtOvershoot,
            )
            composeRule.onNodeWithTag("expanded_player").performTouchInput { swipeUp() }
        } finally {
            clock.autoAdvance = true
        }
        composeRule.onNodeWithTag("playback_queue").assertIsDisplayed()
        composeRule.onNodeWithTag("transition_artwork").assertDoesNotExist()
    }

    private fun showPlayer() {
        player = composeRule.runOnIdle { MiniPlayerTestPlayer() }
        composeRule.setContent {
            NextPlayerTheme {
                if (showScreenBackHandler.value) BackHandler { screenBackCount++ }
                queueSheet = rememberPlaybackQueueSheet()
                PlaybackOverlayContent(
                    player = player,
                    snapshot = PlaybackSnapshot.from(player),
                    presentation = PlaybackPresentation(connection = PlaybackConnection.LOCAL),
                    expanded = expanded.value,
                    onExpandedChanged = { expanded.value = it },
                    compactBottom = 0.dp,
                    compactStart = 0.dp,
                    hidden = false,
                    focusRequester = remember { FocusRequester() },
                    onCompactHeightChanged = {},
                    onDismissPlayback = {},
                    onCommand = {},
                    onStop = {},
                    onWatchVideo = {},
                    queueSheet = queueSheet,
                )
            }
        }
    }

    private fun sheetTop() = composeRule.onNodeWithTag("playback_sheet")
        .getUnclippedBoundsInRoot().top

    private fun pressBack() {
        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
    }

    private fun swipeBack() {
        composeRule.runOnIdle {
            val dispatcher = composeRule.activity.onBackPressedDispatcher
            dispatcher.dispatchOnBackStarted(backEvent(0f))
            dispatcher.dispatchOnBackProgressed(backEvent(.5f))
        }
    }

    private fun backEvent(progress: Float) = BackEventCompat(
        touchX = 0f,
        touchY = 250f,
        progress = progress,
        swipeEdge = BackEventCompat.EDGE_LEFT,
    )
}
