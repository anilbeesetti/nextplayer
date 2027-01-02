package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import dev.anilbeesetti.nextplayer.core.ui.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlaybackSpeedGestureIndicatorTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun firstAdjustableHoldShowsHintForFiveSecondsAndLaterHoldsOnlyShowSpeed() {
        val visible = mutableStateOf(false)
        val speed = mutableStateOf(2f)
        val hasShownHint = mutableStateOf(false)
        val hint = composeRule.activity.getString(R.string.swipe_to_adjust_playback_speed)

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            Box(Modifier.fillMaxSize()) {
                PlaybackSpeedGestureIndicator(
                    visible = visible.value,
                    speed = speed.value,
                    hasShownHint = hasShownHint.value,
                    onHintShown = { hasShownHint.value = true },
                    enableSpeedAdjustment = true,
                )
            }
        }

        composeRule.runOnIdle {
            visible.value = true
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeBy(600)
        composeRule.onNodeWithText(hint).assertExists()

        composeRule.runOnIdle {
            speed.value = 2.5f
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeBy(4_200)
        composeRule.onNodeWithText(hint).assertExists()

        composeRule.mainClock.advanceTimeBy(700)
        composeRule.onNodeWithText(hint).assertDoesNotExist()
        assertSpeedPill(2.5f)

        composeRule.runOnIdle {
            visible.value = false
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.runOnIdle {
            visible.value = true
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeBy(500)

        composeRule.onNodeWithText(hint).assertDoesNotExist()
        assertSpeedPill(2.5f)
    }

    @Test
    fun previouslyShownHintStaysHiddenInNewPlayer() {
        composeRule.setContent {
            Box(Modifier.fillMaxSize()) {
                PlaybackSpeedGestureIndicator(
                    visible = true,
                    speed = 2f,
                    hasShownHint = true,
                    onHintShown = { error("Hint already shown") },
                    enableSpeedAdjustment = true,
                )
            }
        }

        assertOnlySpeedPill()
    }

    @Test
    fun fixedSpeedHoldShowsSpeedWithoutConsumingHint() {
        composeRule.setContent {
            Box(Modifier.fillMaxSize()) {
                PlaybackSpeedGestureIndicator(
                    visible = true,
                    speed = 2f,
                    hasShownHint = false,
                    onHintShown = { error("Fixed-speed holds do not show the hint") },
                    enableSpeedAdjustment = false,
                )
            }
        }

        assertOnlySpeedPill()
    }

    private fun assertOnlySpeedPill() {
        composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.swipe_to_adjust_playback_speed),
        ).assertDoesNotExist()
        assertSpeedPill(2f)
    }

    private fun assertSpeedPill(speed: Float) {
        composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(
                R.string.fast_playback_speed,
                speed,
            ),
        ).assertExists()
    }
}
