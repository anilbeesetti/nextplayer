package dev.anilbeesetti.nextplayer.feature.player

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlaybackQueueSheetTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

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
