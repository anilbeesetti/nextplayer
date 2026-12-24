package dev.anilbeesetti.nextplayer.feature.player

import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import org.junit.Assert.assertEquals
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
    fun bottomRowHandleReordersWithoutMovingTheSheet() = verifyBottomRowReorder(itemCount = 4)

    @Test
    @Config(qualifiers = "w400dp-h800dp-port")
    fun bottomRowHandleAutoScrollsToTheTopWithoutMovingTheSheet() =
        verifyBottomRowReorder(itemCount = 12)

    private fun verifyBottomRowReorder(itemCount: Int) {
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
            val target = if (autoScroll) {
                last.copy(y = list.fetchSemanticsNode().boundsInRoot.top + 8f)
            } else {
                handles[0].fetchSemanticsNode().boundsInRoot.center
            }
            val root = composeRule.onRoot()
            root.performTouchInput { down(last) }
            repeat(12) { step ->
                root.performTouchInput {
                    moveTo(
                        lerp(
                            last,
                            target,
                            (step + 1) / 12f,
                        ),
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
                    (itemCount - 1).toString(),
                    player.getMediaItemAt(0).mediaId,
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
