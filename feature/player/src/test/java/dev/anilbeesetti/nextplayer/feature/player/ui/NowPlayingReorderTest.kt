package dev.anilbeesetti.nextplayer.feature.player.ui

import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ShuffleOrder
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.service.shuffledIndices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [36],
    qualifiers = "w411dp-h915dp-port",
)
class NowPlayingReorderTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun previewsQueueOrderDuringDragAndCommitsOnceOnRelease() {
        val player = createQueue(touchscreen = true)
        val moves = mutableListOf<Pair<Int, Int>>()
        val playerWithMoves = object : ForwardingPlayer(player) {
            override fun moveMediaItem(currentIndex: Int, newIndex: Int) {
                moves.add(currentIndex to newIndex)
                super.moveMediaItem(
                    currentIndex,
                    newIndex,
                )
            }
        }

        try {
            showQueue(playerWithMoves)

            val first = center("First")
            val second = center("Second")
            val third = center("Third")
            val root = composeRule.onRoot()
            root.performTouchInput { down(first) }
            composeRule.mainClock.advanceTimeBy(700)
            root.performTouchInput { moveTo(second) }
            root.performTouchInput { moveTo(third) }

            assertEquals(
                first.y,
                center("Second").y,
                1f,
            )
            assertEquals(
                second.y,
                center("Third").y,
                1f,
            )
            composeRule.runOnIdle {
                assertEquals(
                    "Player calls during drag",
                    emptyList<Pair<Int, Int>>(),
                    moves,
                )
            }
            root.performTouchInput { up() }
            composeRule.runOnIdle {
                assertEquals(
                    listOf(0 to 2),
                    moves,
                )
                assertEquals(
                    listOf(
                        "Second",
                        "Third",
                        "First",
                    ),
                    (0 until player.mediaItemCount).map { player.getMediaItemAt(it).mediaId },
                )
            }
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    fun touchQueueSwipesOnlyUpcomingItemsAndCanUndo() {
        val player = createQueue(touchscreen = true)
        try {
            showQueue(player)
            val remove = composeRule.activity.getString(R.string.remove)
            composeRule.onAllNodesWithContentDescription(remove).assertCountEquals(0)
            val nextRow = composeRule.onNodeWithText("Second").fetchSemanticsNode()
            assertEquals(
                listOf(remove),
                nextRow.config.getOrNull(SemanticsActions.CustomActions)?.map { it.label },
            )

            swipeRow(
                "First",
                0.85f,
                0.1f,
            )
            swipeRow(
                "Second",
                0.3f,
                0.85f,
            )
            swipeRow(
                "Second",
                0.7f,
                0.55f,
            )
            composeRule.runOnIdle {
                assertEquals(
                    3,
                    player.mediaItemCount,
                )
            }

            composeRule.mainClock.autoAdvance = false
            swipeRow(
                "Second",
                0.85f,
                0.1f,
            )
            composeRule.mainClock.advanceTimeBy(700)
            composeRule.waitUntil { composeRule.runOnIdle { player.mediaItemCount == 2 } }
            val inSnackbar = hasAnyAncestor(hasTestTag("queue_removal_undo"))
            val removed = composeRule.activity.getString(R.string.queue_video_removed)
            val undo = composeRule.activity.getString(R.string.undo)
            composeRule.onNode(hasText("Second") and inSnackbar).assertExists()
            composeRule.onNode(hasText(removed) and inSnackbar).assertExists()
            composeRule.onNode(hasText(undo) and inSnackbar).performClick()
            composeRule.runOnIdle {
                assertEquals(
                    3,
                    player.mediaItemCount,
                )
                assertEquals(
                    "Second",
                    player.getMediaItemAt(1).mediaId,
                )
            }
        } finally {
            composeRule.mainClock.autoAdvance = true
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    fun swipeTracksTheFingerAndReturnsAfterCancellation() {
        val player = createQueue(touchscreen = true)
        try {
            showQueue(player)
            val row = composeRule.onNodeWithText("Second")
            val initialBounds = row.fetchSemanticsNode().boundsInRoot
            val root = composeRule.onRoot()
            composeRule.mainClock.autoAdvance = false
            val step = initialBounds.width * 0.1f
            val start = Offset(
                initialBounds.right - step,
                initialBounds.center.y,
            )
            root.performTouchInput {
                down(start)
                moveTo(start.copy(x = start.x - 1.5f * step))
            }
            composeRule.mainClock.advanceTimeByFrame()
            val resistedRight = row.fetchSemanticsNode().boundsInRoot.right
            root.performTouchInput { moveTo(start.copy(x = start.x - 2f * step)) }
            composeRule.mainClock.advanceTimeByFrame()
            assertEquals(
                "The initial swipe should travel 30% of the finger movement",
                resistedRight - 0.15f * step,
                row.fetchSemanticsNode().boundsInRoot.right,
                1f,
            )
            root.performTouchInput { moveTo(start.copy(x = start.x - 3.5f * step)) }
            composeRule.mainClock.advanceTimeBy(700)
            val swipedBounds = row.fetchSemanticsNode().boundsInRoot
            assertEquals(
                "The row should draw through its inset to the queue edge",
                root.fetchSemanticsNode().boundsInRoot.left,
                swipedBounds.left,
                1f,
            )
            val firstRight = swipedBounds.right
            root.performTouchInput { moveTo(start.copy(x = start.x - 4.5f * step)) }
            composeRule.mainClock.advanceTimeByFrame()
            assertEquals(
                "The row should follow the next drag event within one frame",
                firstRight - step,
                row.fetchSemanticsNode().boundsInRoot.right,
                1f,
            )
            root.performTouchInput { cancel() }
            composeRule.mainClock.advanceTimeBy(800)
            assertEquals(
                initialBounds.right,
                row.fetchSemanticsNode().boundsInRoot.right,
                1f,
            )
        } finally {
            composeRule.mainClock.autoAdvance = true
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    fun shuffleMovesRowsBetweenPositionsInBothDirections() {
        val player = createQueue(touchscreen = true)
        try {
            composeRule.runOnIdle {
                player.setShuffleOrder(
                    ShuffleOrder.DefaultShuffleOrder(
                        intArrayOf(
                            1,
                            0,
                            2,
                        ),
                        0L,
                    ),
                )
            }
            showQueue(player)
            val firstY = center("First").y
            val secondY = center("Second").y
            val betweenRows = (firstY + 1f)..(secondY - 1f)
            composeRule.mainClock.autoAdvance = false

            composeRule.onNodeWithContentDescription(label(R.string.shuffle_off)).performClick()
            val shuffleFrames = List(12) {
                composeRule.mainClock.advanceTimeByFrame()
                center("Second").y
            }
            assertTrue(
                "Shuffle should move through $betweenRows. Frames: $shuffleFrames",
                shuffleFrames.any { it in betweenRows },
            )
            assertTrue(shuffleFrames.zipWithNext().all { (before, after) -> after <= before })
            composeRule.mainClock.advanceTimeBy(700)
            assertEquals(
                firstY,
                center("Second").y,
                1f,
            )

            composeRule.onNodeWithContentDescription(label(R.string.shuffle_on)).performClick()
            val unshuffleFrames = List(12) {
                composeRule.mainClock.advanceTimeByFrame()
                center("Second").y
            }
            assertTrue(
                "Disabling shuffle should move through $betweenRows. Frames: $unshuffleFrames",
                unshuffleFrames.any { it in betweenRows },
            )
            assertTrue(unshuffleFrames.zipWithNext().all { (before, after) -> after >= before })
            composeRule.mainClock.advanceTimeBy(700)
            assertEquals(
                secondY,
                center("Second").y,
                1f,
            )
        } finally {
            composeRule.mainClock.autoAdvance = true
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    fun shuffleAndUnshuffleAlignThePlayingRowAtTheTopWhenPossible() {
        val titles = List(25) { "Video ${it + 1}" }
        val playingIndex = 5
        val player = createQueue(
            touchscreen = true,
            titles = titles,
        )
        try {
            composeRule.runOnIdle {
                player.seekToDefaultPosition(playingIndex)
                val shuffled = IntArray(titles.size) { (it + 1) % titles.size }
                player.setShuffleOrder(
                    ShuffleOrder.DefaultShuffleOrder(
                        shuffled,
                        0L,
                    ),
                )
            }
            showQueue(player)
            val queue = composeRule.onNode(hasScrollToIndexAction())
            val playing = composeRule.onNodeWithText(titles[playingIndex])
            fun assertPlayingAtTop() {
                playing.assertIsDisplayed()
                assertEquals(
                    queue.fetchSemanticsNode().boundsInRoot.top,
                    playing.fetchSemanticsNode().boundsInRoot.top,
                    1f,
                )
            }

            queue.performScrollToIndex(12)
            playing.assertIsNotDisplayed()

            composeRule.onNodeWithContentDescription(label(R.string.shuffle_off)).performClick()
            assertPlayingAtTop()
            composeRule.onNodeWithText(titles[playingIndex - 1]).assertIsNotDisplayed()

            queue.performScrollToIndex(playingIndex - 2)
            playing.assertIsDisplayed()

            composeRule.onNodeWithContentDescription(label(R.string.shuffle_on)).performClick()
            assertPlayingAtTop()
            composeRule.onNodeWithText(titles[playingIndex - 1]).assertIsNotDisplayed()

            composeRule.runOnIdle {
                val playingLast = (
                    titles.indices.filter {
                        it != playingIndex
                    } + playingIndex
                    ).toIntArray()
                player.setShuffleOrder(
                    ShuffleOrder.DefaultShuffleOrder(
                        playingLast,
                        0L,
                    ),
                )
            }
            composeRule.onNodeWithContentDescription(label(R.string.shuffle_off)).performClick()
            playing.assertIsDisplayed()
            composeRule.onNodeWithText(titles.last()).assertIsDisplayed()
            val playingAtEnd = playing.fetchSemanticsNode().boundsInRoot
            assertTrue(playingAtEnd.top > queue.fetchSemanticsNode().boundsInRoot.top)
            queue.performScrollToIndex(titles.lastIndex)
            assertEquals(
                playingAtEnd,
                playing.fetchSemanticsNode().boundsInRoot,
            )
            composeRule.runOnIdle {
                assertEquals(
                    playingIndex,
                    player.currentMediaItemIndex,
                )
            }
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    fun aQuickSecondToggleStillLeavesThePlayingRowVisible() {
        val player = createQueue(touchscreen = true)
        try {
            showQueue(player)
            composeRule.mainClock.autoAdvance = false
            composeRule.onNodeWithContentDescription(label(R.string.shuffle_off)).performClick()
            val shuffled = composeRule.onAllNodesWithContentDescription(label(R.string.shuffle_on))
            composeRule.mainClock.advanceTimeUntil {
                shuffled.fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithContentDescription(label(R.string.shuffle_on)).performClick()
            composeRule.mainClock.advanceTimeBy(900)

            composeRule.onNodeWithText("First").assertIsDisplayed()
            composeRule.runOnIdle {
                assertTrue(!player.shuffleModeEnabled)
                assertEquals(
                    0,
                    player.currentMediaItemIndex,
                )
            }
        } finally {
            composeRule.mainClock.autoAdvance = true
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    fun shuffleAndUnshuffleFocusThePlayingRowOnNonTouchDevices() {
        val player = createQueue(touchscreen = false)
        try {
            showQueue(player)
            val playing = composeRule.onNodeWithText("First")
            composeRule.onNodeWithContentDescription(label(R.string.shuffle_off)).performClick()
            playing.assertIsFocused()
            composeRule.onNodeWithContentDescription(label(R.string.shuffle_on)).performClick()
            playing.assertIsFocused()
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    fun queueShowsActualShuffleOrderAndSeeksTheDisplayedVideo() {
        val player = createQueue(touchscreen = true)
        try {
            composeRule.runOnIdle {
                player.setShuffleOrder(
                    ShuffleOrder.DefaultShuffleOrder(
                        intArrayOf(
                            0,
                            2,
                            1,
                        ),
                        0L,
                    ),
                )
            }
            showQueue(player)
            composeRule.onNodeWithContentDescription(label(R.string.shuffle_off)).performClick()
            assertTrue(center("Third").y < center("Second").y)
            composeRule.onNodeWithText("Third").performClick()
            composeRule.runOnIdle {
                assertEquals(
                    2,
                    player.currentMediaItemIndex,
                )
            }
            composeRule.onNodeWithContentDescription(label(R.string.shuffle_on)).performClick()
            assertTrue(center("Second").y < center("Third").y)
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    fun shuffledQueueRestoresAnUpcomingVideoAtItsShuffledPosition() {
        val player = createQueue(touchscreen = true)
        try {
            composeRule.runOnIdle {
                player.seekToDefaultPosition(1)
                player.setShuffleOrder(
                    ShuffleOrder.DefaultShuffleOrder(
                        intArrayOf(
                            1,
                            0,
                            2,
                        ),
                        0L,
                    ),
                )
                player.shuffleModeEnabled = true
            }
            showQueue(player)

            assertTrue(center("First").y < center("Third").y)

            composeRule.mainClock.autoAdvance = false
            swipeRow(
                "First",
                0.85f,
                0.1f,
            )
            composeRule.mainClock.advanceTimeBy(700)
            composeRule.runOnIdle {
                assertEquals(
                    2,
                    player.mediaItemCount,
                )
            }
            composeRule.onNodeWithText(label(R.string.undo)).performClick()
            composeRule.runOnIdle {
                val order = player.currentTimeline.shuffledIndices()
                assertEquals(
                    listOf(
                        "Second",
                        "First",
                        "Third",
                    ),
                    order.map { player.getMediaItemAt(it).mediaId },
                )
                assertEquals(
                    "Second",
                    player.currentMediaItem?.mediaId,
                )
            }
        } finally {
            composeRule.mainClock.autoAdvance = true
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    fun queueHeaderTogglesShuffleAndCyclesRepeat() {
        val player = createQueue(touchscreen = true)
        try {
            showQueue(player)
            composeRule.onNodeWithContentDescription(label(R.string.shuffle_off)).performClick()
            composeRule.runOnIdle {
                assertEquals(
                    true,
                    player.shuffleModeEnabled,
                )
            }
            composeRule.onNodeWithContentDescription(label(R.string.shuffle_on)).performClick()
            composeRule.runOnIdle {
                assertEquals(
                    false,
                    player.shuffleModeEnabled,
                )
            }

            composeRule.onNodeWithContentDescription(label(R.string.loop_mode_off)).performClick()
            composeRule.runOnIdle {
                assertEquals(
                    Player.REPEAT_MODE_ONE,
                    player.repeatMode,
                )
            }
            composeRule.onNodeWithContentDescription(label(R.string.loop_mode_one)).performClick()
            composeRule.runOnIdle {
                assertEquals(
                    Player.REPEAT_MODE_ALL,
                    player.repeatMode,
                )
            }
            composeRule.onNodeWithContentDescription(label(R.string.loop_mode_all)).performClick()
            composeRule.runOnIdle {
                assertEquals(
                    Player.REPEAT_MODE_OFF,
                    player.repeatMode,
                )
                assertEquals(
                    0,
                    player.currentMediaItemIndex,
                )
            }
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    fun queueWithoutTouchscreenShowsRemoveButton() {
        val player = createQueue(touchscreen = false)
        try {
            showQueue(player)
            val remove = composeRule.activity.getString(R.string.remove)
            composeRule.onAllNodesWithContentDescription(remove).assertCountEquals(3)
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    private fun createQueue(
        touchscreen: Boolean,
        titles: List<String> = listOf(
            "First",
            "Second",
            "Third",
        ),
    ): ExoPlayer = composeRule.runOnIdle {
        shadowOf(composeRule.activity.packageManager).setSystemFeature(
            PackageManager.FEATURE_TOUCHSCREEN,
            touchscreen,
        )
        ExoPlayer.Builder(composeRule.activity).build().apply {
            setMediaItems(
                titles.map { title ->
                    MediaItem.Builder()
                        .setUri("file:///$title.mp4")
                        .setMediaId(title)
                        .setMediaMetadata(MediaMetadata.Builder().setTitle(title).build())
                        .build()
                },
            )
        }
    }

    private fun showQueue(player: Player) {
        composeRule.setContent {
            NextPlayerTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    PlaylistView(
                        show = true,
                        player = player,
                        renamedVideoTitles = emptyMap(),
                    )
                }
            }
        }
    }

    private fun center(title: String) =
        composeRule.onNodeWithText(title).fetchSemanticsNode().boundsInRoot.center

    private fun label(id: Int) = composeRule.activity.getString(id)

    private fun swipeRow(title: String, start: Float, end: Float) {
        val y = center(title).y
        composeRule.onRoot().performTouchInput {
            swipe(
                start = Offset(
                    width * start,
                    y,
                ),
                end = Offset(
                    width * end,
                    y,
                ),
                durationMillis = 460,
            )
        }
    }
}
