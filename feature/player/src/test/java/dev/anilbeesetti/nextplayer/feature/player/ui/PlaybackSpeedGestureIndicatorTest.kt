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
    fun hintDisappearsAfterTheTimeoutOrAsSoonAsTheUserSwipes() {
        val visible = mutableStateOf(false)
        val speed = mutableStateOf(2f)
        val hasSwiped = mutableStateOf(false)
        val hint = composeRule.activity.getString(R.string.swipe_to_adjust_playback_speed)

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            Box(Modifier.fillMaxSize()) {
                PlaybackSpeedGestureIndicator(
                    visible = visible.value,
                    speed = speed.value,
                    hasSwiped = hasSwiped.value,
                    enableSpeedAdjustment = true,
                )
            }
        }

        composeRule.runOnIdle {
            visible.value = true
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeBy(2_800)
        composeRule.onNodeWithText(hint).assertExists()

        composeRule.runOnIdle {
            speed.value = 2.5f
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeBy(600)

        composeRule.onNodeWithText(hint).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(
                R.string.fast_playback_speed,
                2.5f,
            ),
        ).assertExists()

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

        composeRule.onNodeWithText(hint).assertExists()
        composeRule.runOnIdle {
            hasSwiped.value = true
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeBy(500)

        composeRule.onNodeWithText(hint).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(
                R.string.fast_playback_speed,
                2.5f,
            ),
        ).assertExists()
    }

    @Test
    fun fixedSpeedHoldShowsSpeedWithoutSwipeHint() {
        composeRule.setContent {
            Box(Modifier.fillMaxSize()) {
                PlaybackSpeedGestureIndicator(
                    visible = true,
                    speed = 2f,
                    hasSwiped = false,
                    enableSpeedAdjustment = false,
                )
            }
        }

        composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.swipe_to_adjust_playback_speed),
        ).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(
                R.string.fast_playback_speed,
                2f,
            ),
        ).assertExists()
    }
}
