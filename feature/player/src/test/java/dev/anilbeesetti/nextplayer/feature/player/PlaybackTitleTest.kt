package dev.anilbeesetti.nextplayer.feature.player

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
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
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlaybackTitleTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun overflowingPortraitTitleWaitsScrollsAndHoldsItsPlaceWhenPaused() {
        val title = mutableStateOf("An extra long video title that cannot fit on this line")
        val scrolling = mutableStateOf(true)
        val clock = composeRule.mainClock
        clock.autoAdvance = false
        composeRule.setContent {
            NextPlayerTheme {
                PlaybackTitle(
                    title = title.value,
                    style = MaterialTheme.typography.headlineSmall,
                    scrolling = scrolling.value,
                    modifier = Modifier.width(210.dp).testTag("title"),
                )
            }
        }
        clock.advanceTimeBy(100)
        val node = composeRule.onNodeWithTag("title")
        val initial = node.captureToImage().toPixelMap().buffer
        clock.advanceTimeBy(1_400)
        assertTrue(initial.contentEquals(node.captureToImage().toPixelMap().buffer))
        clock.advanceTimeBy(1_100)
        assertFalse(initial.contentEquals(node.captureToImage().toPixelMap().buffer))

        composeRule.runOnIdle { scrolling.value = false }
        clock.advanceTimeBy(64)
        val paused = node.captureToImage().toPixelMap().buffer
        clock.advanceTimeBy(1_000)
        assertTrue(paused.contentEquals(node.captureToImage().toPixelMap().buffer))
        composeRule.runOnIdle { scrolling.value = true }
        clock.advanceTimeBy(64)
        composeRule.waitForIdle()
        clock.advanceTimeBy(400)
        assertFalse(paused.contentEquals(node.captureToImage().toPixelMap().buffer))

        composeRule.runOnIdle { title.value = "Short title" }
        clock.advanceTimeBy(64)
        val short = node.captureToImage().toPixelMap().buffer
        clock.advanceTimeBy(3_000)
        assertTrue(short.contentEquals(node.captureToImage().toPixelMap().buffer))
    }
}
