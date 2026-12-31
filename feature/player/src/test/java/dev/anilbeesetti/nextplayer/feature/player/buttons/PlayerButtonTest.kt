package dev.anilbeesetti.nextplayer.feature.player.buttons

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlayerButtonTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var clicks = 0
    private val repeating = mutableListOf<Boolean>()

    @Test
    fun holdingARepeatingButtonClicksUntilRelease() {
        composeRule.setContent {
            PlayerButton(
                modifier = Modifier.size(48.dp).testTag("button"),
                onClick = { clicks++ },
                repeatWhileHeld = true,
                onRepeatingChange = { repeating += it },
            ) {}
        }
        val button = composeRule.onNodeWithTag("button")

        button.performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(2_000)
        button.performTouchInput { up() }

        var clicksAtRelease = 0
        composeRule.runOnIdle {
            clicksAtRelease = clicks
            assertEquals(
                listOf(
                    true,
                    false,
                ),
                repeating,
            )
            assertTrue(
                "only $clicks clicks",
                clicks >= 3,
            )
        }
        composeRule.mainClock.advanceTimeBy(2_000)
        composeRule.runOnIdle {
            assertEquals(
                clicksAtRelease,
                clicks,
            )
        }
    }
}
