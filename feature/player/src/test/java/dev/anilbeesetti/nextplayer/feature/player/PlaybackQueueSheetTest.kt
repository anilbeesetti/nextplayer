package dev.anilbeesetti.nextplayer.feature.player

import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.exoplayer.ExoPlayer
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.service.applyQueueShuffle
import dev.anilbeesetti.nextplayer.feature.player.ui.PlaybackQueueContent
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlaybackQueueSheetTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    @Config(qualifiers = "w400dp-h800dp-port")
    fun shuffleAnchorsThePlayingRowInBothQueueLayouts() {
        val player = composeRule.runOnIdle {
            ExoPlayer.Builder(composeRule.activity).build().apply {
                setMediaItems(
                    List(20) { index ->
                        MediaItem.Builder().setMediaId("$index")
                            .setUri("file:///$index.mp4")
                            .setMediaMetadata(
                                MediaMetadata.Builder().setTitle("Video $index").build(),
                            )
                            .build()
                    },
                    5,
                    3_000L,
                )
            }
        }
        val nextUp = LazyListState()
        val overlay = LazyListState()
        try {
            composeRule.setContent {
                NextPlayerTheme {
                    Column {
                        PlaybackQueueContent(
                            player = player,
                            modifier = Modifier.weight(1f),
                            groupRows = false,
                            lazyListState = nextUp,
                        )
                        PlaybackQueueContent(
                            player = player,
                            modifier = Modifier.weight(1f),
                            lazyListState = overlay,
                        )
                    }
                }
            }
            composeRule.waitForIdle()
            composeRule.runOnIdle {
                nextUp.requestScrollToItem(10)
                overlay.requestScrollToItem(12)
                player.applyQueueShuffle(true)
            }
            composeRule.waitForIdle()
            composeRule.runOnIdle {
                assertEquals(
                    0,
                    nextUp.firstVisibleItemIndex,
                )
                assertEquals(
                    0,
                    overlay.firstVisibleItemIndex,
                )
                assertEquals(
                    "5",
                    player.currentMediaItem?.mediaId,
                )
                player.applyQueueShuffle(false)
            }
            composeRule.waitForIdle()
            composeRule.runOnIdle {
                assertEquals(
                    5,
                    nextUp.firstVisibleItemIndex,
                )
                assertEquals(
                    5,
                    overlay.firstVisibleItemIndex,
                )
                assertEquals(
                    3_000L,
                    player.currentPosition,
                )
            }
            composeRule.mainClock.autoAdvance = false
            for (enabled in listOf(
                true,
                false,
                true,
            )) {
                composeRule.runOnUiThread { player.applyQueueShuffle(enabled) }
                composeRule.waitForIdle()
                composeRule.mainClock.advanceTimeBy(64L)
            }
            composeRule.mainClock.autoAdvance = true
            composeRule.runOnIdle {
                assertEquals(
                    0,
                    nextUp.firstVisibleItemIndex,
                )
                assertEquals(
                    0,
                    overlay.firstVisibleItemIndex,
                )
                assertEquals(
                    "5",
                    player.currentMediaItem?.mediaId,
                )
            }
        } finally {
            composeRule.mainClock.autoAdvance = true
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    @Config(qualifiers = "w400dp-h800dp-port")
    fun queueScrollsBehindTheNavigationInsetAndClearKeepsTheCurrentVideo() {
        val player = composeRule.runOnIdle {
            ExoPlayer.Builder(composeRule.activity).build().apply {
                setMediaItems(
                    List(3) { index ->
                        MediaItem.Builder().setMediaId("$index")
                            .setUri("file:///$index.mp4").build()
                    },
                    1,
                    3_000L,
                )
            }
        }
        lateinit var sheet: PlaybackQueueSheet
        try {
            composeRule.setContent {
                NextPlayerTheme {
                    Box(Modifier.fillMaxSize().padding(bottom = 24.dp)) {
                        sheet = rememberPlaybackQueueSheet()
                        QueuePanel(
                            player = player,
                            sheet = sheet,
                            bottomInset = 24.dp,
                        )
                    }
                }
            }
            composeRule.runOnIdle {
                sheet.setAnchors(
                    closed = 700f,
                    half = 160f,
                    full = 20f,
                )
                sheet.snapTo(QueueStage.HALF)
            }
            val viewport = composeRule.onNode(hasScrollToIndexAction()).getUnclippedBoundsInRoot()
            assertEquals(
                composeRule.onRoot().getUnclippedBoundsInRoot().bottom,
                viewport.bottom,
            )

            val toolbarActions = composeRule.onNodeWithContentDescription(
                composeRule.activity.getString(R.string.queue_actions),
            )
            toolbarActions.assertDoesNotExist()
            composeRule.runOnIdle { sheet.dragBy(-112f) }
            val enteringToolbarTop = toolbarActions.getUnclippedBoundsInRoot().top
            val nextUpHeader = composeRule.onNodeWithText(
                composeRule.activity.getString(R.string.queue_next_up),
            )
            val enteringHeaderTop = nextUpHeader.getUnclippedBoundsInRoot().top
            composeRule.runOnIdle { sheet.animateTo(QueueStage.QUEUE) }
            assertEquals(
                enteringHeaderTop - nextUpHeader.getUnclippedBoundsInRoot().top,
                enteringToolbarTop - toolbarActions.getUnclippedBoundsInRoot().top,
            )
            composeRule.runOnIdle { sheet.stepBack() }
            toolbarActions.assertDoesNotExist()

            composeRule.runOnIdle { sheet.animateTo(QueueStage.QUEUE) }
            val clear = composeRule.activity.getString(R.string.queue_clear)
            toolbarActions.performClick()
            composeRule.onNodeWithText(clear).performClick()
            composeRule.onNode(hasText(clear) and hasClickAction()).performClick()
            composeRule.runOnIdle {
                assertEquals(
                    1,
                    player.mediaItemCount,
                )
                assertEquals(
                    "1",
                    player.currentMediaItem?.mediaId,
                )
                assertEquals(
                    3_000L,
                    player.currentPosition,
                )
            }
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    @Config(qualifiers = "w400dp-h800dp-port")
    fun bottomRowHandleReordersWithoutMovingTheSheet() = verifyQueueReorder(itemCount = 4)

    @Test
    @Config(qualifiers = "w400dp-h800dp-port")
    fun bottomRowHandleAutoScrollsToTheTopWithoutMovingTheSheet() =
        verifyQueueReorder(itemCount = 12)

    @Test
    @Config(qualifiers = "w400dp-h800dp-port")
    fun downwardDragLowersTheSheetBesideTheHandleAndReordersOnTheHandle() = verifyQueueReorder(
        itemCount = 4,
        downward = true,
    )

    @Test
    @Config(qualifiers = "w400dp-h800dp-port")
    fun playingRowFollowsTheFingerInNextUp() = verifyPlayingRowReorder(inSheet = true)

    @Test
    @Config(qualifiers = "w400dp-h800dp-port")
    fun playingRowFollowsTheFingerInThePlayerQueue() = verifyPlayingRowReorder(inSheet = false)

    @Test
    @Config(qualifiers = "w400dp-h800dp-port")
    fun playingRowAutoScrollsNextUp() = verifyPlayingRowReorder(
        inSheet = true,
        checkEdge = true,
    )

    @Test
    @Config(qualifiers = "w400dp-h800dp-port")
    fun playingRowAutoScrollsThePlayerQueue() = verifyPlayingRowReorder(
        inSheet = false,
        checkEdge = true,
    )

    @Test
    @Config(qualifiers = "w400dp-h800dp-port")
    fun interruptedNextUpDragDoesNotDropThePlayingRow() = verifyPlayingRowReorder(
        inSheet = true,
        cancelDrag = true,
    )

    @Test
    @Config(qualifiers = "w400dp-h800dp-port")
    fun interruptedPlayerQueueDragDoesNotDropThePlayingRow() = verifyPlayingRowReorder(
        inSheet = false,
        cancelDrag = true,
    )

    @Test
    @Config(qualifiers = "w400dp-h800dp-port")
    fun playingRowStaysAttachedAfterFastDragToNextUpTopEdge() {
        verifyPlayingRowReorder(
            inSheet = true,
            checkTopEdge = true,
        )
    }

    private fun verifyPlayingRowReorder(
        inSheet: Boolean,
        checkEdge: Boolean = false,
        cancelDrag: Boolean = false,
        checkTopEdge: Boolean = false,
    ) {
        val playingIndex = if (checkTopEdge) 15 else 2
        val player = composeRule.runOnIdle {
            ExoPlayer.Builder(composeRule.activity).build().apply {
                setMediaItems(
                    List(if (checkEdge || checkTopEdge) 30 else 5) { index ->
                        MediaItem.Builder().setMediaId("$index").setUri("file:///$index.mp4")
                            .setMediaMetadata(
                                MediaMetadata.Builder().setTitle("Video $index").build(),
                            )
                            .build()
                    },
                    playingIndex,
                    3_000L,
                )
            }
        }
        val listState = LazyListState()
        lateinit var sheet: PlaybackQueueSheet
        try {
            composeRule.setContent {
                NextPlayerTheme {
                    if (inSheet) {
                        sheet = rememberPlaybackQueueSheet()
                        QueuePanel(
                            player = player,
                            sheet = sheet,
                            bottomInset = 0.dp,
                        )
                    } else {
                        PlaybackQueueContent(
                            player = player,
                            modifier = Modifier.fillMaxSize(),
                            lazyListState = listState,
                        )
                    }
                }
            }
            if (inSheet) {
                composeRule.runOnIdle {
                    sheet.setAnchors(
                        closed = 800f,
                        half = 420f,
                        full = 20f,
                    )
                    sheet.snapTo(QueueStage.QUEUE)
                }
            }
            val list = composeRule.onNode(hasScrollToIndexAction())
            list.performScrollToIndex(if (checkTopEdge) 10 else 0)
            val root = composeRule.onRoot()
            val playing = composeRule.onNodeWithText(
                "Video $playingIndex",
                useUnmergedTree = true,
            )
            if (checkTopEdge) {
                val title = playing.fetchSemanticsNode().boundsInRoot.center
                val start = title.copy(x = 35f)
                val top = list.fetchSemanticsNode().boundsInRoot.top
                val atEdge = start.copy(y = top + 22f)
                fun scrollPosition(): Float = list.fetchSemanticsNode()
                    .config[SemanticsProperties.VerticalScrollAxisRange].value()
                val startScroll = scrollPosition()
                composeRule.mainClock.autoAdvance = false
                root.performTouchInput { down(start) }
                for (y in listOf(
                    start.y - 25f,
                    start.y - 220f,
                    atEdge.y,
                )) {
                    root.performTouchInput { moveTo(start.copy(y = y)) }
                    composeRule.mainClock.advanceTimeByFrame()
                }
                composeRule.mainClock.advanceTimeBy(900)
                // Reproduce the backing row leaving the viewport before the pointer is released.
                list.performScrollToIndex(23)
                composeRule.mainClock.advanceTimeBy(100)
                val recoveredScroll = scrollPosition()
                composeRule.mainClock.advanceTimeBy(650)
                assertTrue(
                    "Edge scrolling stopped after recovery",
                    recoveredScroll > scrollPosition(),
                )
                assertTrue(
                    "The queue jumped forward during the upward drag",
                    scrollPosition() <= startScroll,
                )
                playing.assertIsDisplayed()
                val returnTo = atEdge.copy(y = top + 265f)
                root.performTouchInput { moveTo(returnTo) }
                composeRule.mainClock.advanceTimeBy(200)
                val tolerance = with(composeRule.density) { 24.dp.toPx() }
                assertTrue(
                    "The playing row stopped following the gesture",
                    abs(
                        playing.fetchSemanticsNode().boundsInRoot.center.y - returnTo.y,
                    ) < tolerance,
                )
                composeRule.runOnIdle {
                    assertEquals(
                        playingIndex,
                        player.currentMediaItemIndex,
                    )
                }
                root.performTouchInput { up() }
                composeRule.mainClock.autoAdvance = true
                composeRule.waitForIdle()
                playing.assertIsDisplayed()
                assertTrue(composeRule.runOnIdle { player.currentMediaItemIndex < playingIndex })
                return
            }
            if (checkEdge) {
                val title = playing.fetchSemanticsNode().boundsInRoot.center
                val start = title.copy(x = if (inSheet) 35f else title.x)
                val edgeInset = with(composeRule.density) {
                    (if (inSheet) QueueToolbarHeight + QueueToolbarBottomMargin else 0.dp).toPx()
                }
                val end = start.copy(
                    y =
                        list.fetchSemanticsNode().boundsInRoot.bottom - edgeInset - 12f,
                )
                fun scrollPosition(): Float = list.fetchSemanticsNode()
                    .config[SemanticsProperties.VerticalScrollAxisRange].value()
                val initialScroll = scrollPosition()
                composeRule.mainClock.autoAdvance = false
                root.performTouchInput { down(start) }
                composeRule.mainClock.advanceTimeBy(650)
                repeat(12) { index ->
                    root.performTouchInput {
                        moveTo(
                            lerp(
                                start,
                                end,
                                (index + 1) / 12f,
                            ),
                        )
                    }
                    composeRule.mainClock.advanceTimeByFrame()
                }
                composeRule.mainClock.advanceTimeBy(800)
                val whileDragging = scrollPosition()
                playing.assertIsDisplayed()
                root.performTouchInput { up() }
                composeRule.mainClock.autoAdvance = true
                composeRule.waitForIdle()
                assertTrue(
                    "The queue did not scroll at the edge",
                    whileDragging > initialScroll,
                )
                assertEquals(
                    whileDragging,
                    scrollPosition(),
                    1f,
                )
                playing.assertIsDisplayed()
                assertTrue(composeRule.runOnIdle { player.currentMediaItemIndex > 2 })
                return
            }
            val first = composeRule.onNodeWithText(
                "Video 0",
                useUnmergedTree = true,
            )
            val last = composeRule.onNodeWithText(
                "Video 4",
                useUnmergedTree = true,
            )
            if (cancelDrag) {
                val title = playing.fetchSemanticsNode().boundsInRoot.center
                val start = title.copy(x = if (inSheet) 35f else title.x)
                val end = start.copy(y = first.fetchSemanticsNode().boundsInRoot.center.y)
                root.performTouchInput { down(start) }
                if (!inSheet) composeRule.mainClock.advanceTimeBy(650)
                repeat(12) { index ->
                    root.performTouchInput {
                        moveTo(
                            lerp(
                                start,
                                end,
                                (index + 1) / 12f,
                            ),
                        )
                    }
                }
                val previewY = playing.fetchSemanticsNode().boundsInRoot.center.y
                assertTrue(
                    "The playing row did not move in the preview",
                    previewY < title.y,
                )
                root.performTouchInput { cancel() }
                composeRule.runOnIdle {
                    assertEquals(
                        2,
                        player.currentMediaItemIndex,
                    )
                    assertEquals(
                        "2",
                        player.currentMediaItem?.mediaId,
                    )
                }
                return
            }
            val destinations = listOf(
                first to 0,
                last to 4,
            )
            for ((destination, expectedIndex) in destinations) {
                val titlePosition = playing.fetchSemanticsNode().boundsInRoot.center
                val start = titlePosition.copy(x = if (inSheet) 35f else titlePosition.x)
                val end = start.copy(y = destination.fetchSemanticsNode().boundsInRoot.center.y)
                val originalOrder = composeRule.runOnIdle {
                    List(player.mediaItemCount) { player.getMediaItemAt(it).mediaId }
                }
                root.performTouchInput { down(start) }
                if (!inSheet) composeRule.mainClock.advanceTimeBy(650)
                repeat(12) { index ->
                    val point = lerp(
                        start,
                        end,
                        (index + 1) / 12f,
                    )
                    root.performTouchInput { moveTo(point) }
                    val titleCenter = playing.fetchSemanticsNode().boundsInRoot.center
                    val tolerance = with(composeRule.density) { 24.dp.toPx() }
                    assertTrue(
                        "Playing row drifted away from the finger",
                        abs(titleCenter.y - point.y) < tolerance,
                    )
                }
                composeRule.runOnIdle {
                    assertEquals(
                        originalOrder,
                        List(player.mediaItemCount) { player.getMediaItemAt(it).mediaId },
                    )
                    if (inSheet) {
                        assertEquals(
                            20f,
                            sheet.panelTop,
                            0f,
                        )
                    }
                }
                root.performTouchInput { up() }
                composeRule.runOnIdle {
                    assertEquals(
                        expectedIndex,
                        player.currentMediaItemIndex,
                    )
                    assertEquals(
                        "2",
                        player.currentMediaItem?.mediaId,
                    )
                    assertEquals(
                        3_000L,
                        player.currentPosition,
                    )
                }
            }
        } finally {
            composeRule.mainClock.autoAdvance = true
            composeRule.runOnIdle { player.release() }
        }
    }

    private fun verifyQueueReorder(itemCount: Int, downward: Boolean = false) {
        val player = composeRule.runOnIdle {
            shadowOf(composeRule.activity.packageManager)
                .setSystemFeature(
                    PackageManager.FEATURE_TOUCHSCREEN,
                    true,
                )
            ExoPlayer.Builder(composeRule.activity).build().apply {
                setMediaItems(
                    List(itemCount) {
                        MediaItem.Builder().setMediaId("$it").setUri("file:///$it.mp4").build()
                    },
                )
            }
        }
        lateinit var sheet: PlaybackQueueSheet
        try {
            composeRule.setContent {
                NextPlayerTheme {
                    sheet = rememberPlaybackQueueSheet()
                    QueuePanel(
                        player = player,
                        sheet = sheet,
                        bottomInset = 24.dp,
                    )
                }
            }
            composeRule.runOnIdle {
                sheet.setAnchors(
                    closed = 700f,
                    half = 160f,
                    full = 20f,
                )
                sheet.snapTo(QueueStage.HALF)
            }

            val list = composeRule.onNode(hasScrollToIndexAction())
            val autoScroll = itemCount > 4
            if (autoScroll) list.performScrollToIndex(itemCount - 1)
            val handles = composeRule.onAllNodesWithContentDescription(
                label = composeRule.activity.getString(R.string.reorder_playlist_item),
                useUnmergedTree = true,
            )
            val last = handles[handles.fetchSemanticsNodes().lastIndex]
                .fetchSemanticsNode().boundsInRoot.center
            val first = handles[0].fetchSemanticsNode().boundsInRoot
            val start = if (downward) first.center else last
            val target = when {
                autoScroll -> last.copy(y = list.fetchSemanticsNode().boundsInRoot.top + 8f)
                downward -> last
                else -> first.center
            }
            val root = composeRule.onRoot()
            if (downward) {
                val besideHandle = first.center.copy(x = first.right + 16f)
                val end = besideHandle.copy(y = besideHandle.y + 80f)
                root.performTouchInput {
                    down(besideHandle)
                    moveTo(end)
                }
                composeRule.runOnIdle {
                    assertTrue(sheet.panelTop > 160f)
                }
                root.performTouchInput {
                    moveTo(
                        end,
                        delayMillis = 300,
                    )
                    up()
                }
                composeRule.waitForIdle()
            }
            root.performTouchInput { down(start) }
            repeat(12) { step ->
                root.performTouchInput {
                    moveTo(
                        lerp(
                            start,
                            target,
                            (step + 1) / 12f,
                        ),
                    )
                }
                composeRule.runOnIdle {
                    assertEquals(
                        160f,
                        sheet.panelTop,
                        0f,
                    )
                }
            }
            if (autoScroll) composeRule.mainClock.advanceTimeBy(2_000)
            composeRule.runOnIdle {
                assertEquals(
                    "0",
                    player.getMediaItemAt(0).mediaId,
                )
                assertEquals(
                    160f,
                    sheet.panelTop,
                    0f,
                )
            }
            root.performTouchInput { up() }
            composeRule.runOnIdle {
                assertEquals(
                    if (downward) "0" else (itemCount - 1).toString(),
                    player.getMediaItemAt(if (downward) itemCount - 1 else 0).mediaId,
                )
                assertEquals(
                    QueueStage.HALF,
                    sheet.stage,
                )
                assertEquals(
                    160f,
                    sheet.panelTop,
                    0f,
                )
            }
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    fun rotationPreservesThePortraitStageAcrossLandscape() {
        lateinit var sheet: PlaybackQueueSheet
        composeRule.setContent { sheet = rememberPlaybackQueueSheet() }
        composeRule.runOnIdle {
            for (portraitStage in QueueStage.entries) {
                sheet.setAnchors(
                    closed = 700f,
                    half = 420f,
                    full = 76f,
                )
                sheet.snapTo(portraitStage)
                sheet.setAnchors(
                    closed = 400f,
                    half = 235f,
                    full = 70f,
                    halfStage = false,
                )
                assertEquals(
                    portraitStage,
                    sheet.stage,
                )
                assertEquals(
                    if (portraitStage == QueueStage.PLAYER) 400f else 70f,
                    sheet.panelTop,
                    0f,
                )
                if (portraitStage == QueueStage.HALF) sheet.settle(velocity = -2_000f)

                sheet.setAnchors(
                    closed = 700f,
                    half = 420f,
                    full = 76f,
                )
                assertEquals(
                    portraitStage,
                    sheet.stage,
                )
                assertEquals(
                    when (portraitStage) {
                        QueueStage.PLAYER -> 700f
                        QueueStage.HALF -> 420f
                        QueueStage.QUEUE -> 76f
                    },
                    sheet.panelTop,
                    0f,
                )
            }
        }
    }

    @Test
    fun upwardFlingAtFullExpansionLeavesTheQueueAtItsAnchor() {
        lateinit var sheet: PlaybackQueueSheet
        composeRule.setContent { sheet = rememberPlaybackQueueSheet() }
        composeRule.runOnIdle {
            sheet.setAnchors(
                closed = 600f,
                half = 300f,
                full = 100f,
            )
            sheet.snapTo(QueueStage.QUEUE)
        }

        composeRule.mainClock.autoAdvance = false
        composeRule.runOnUiThread {
            assertEquals(
                0f,
                sheet.dragBy(-48f),
                0f,
            )
            sheet.settle(velocity = -2_000f)
        }
        composeRule.mainClock.advanceTimeBy(64)
        composeRule.runOnUiThread {
            assertEquals(
                100f,
                sheet.panelTop,
                0f,
            )
            assertEquals(
                2f,
                sheet.progress,
                0f,
            )
        }

        composeRule.mainClock.autoAdvance = true
        composeRule.runOnIdle {
            sheet.dragBy(100f)
            sheet.settle(velocity = 2_000f)
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            assertEquals(
                QueueStage.HALF,
                sheet.stage,
            )
        }
    }
}
