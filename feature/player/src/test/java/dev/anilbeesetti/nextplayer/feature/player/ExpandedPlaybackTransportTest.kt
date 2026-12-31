package dev.anilbeesetti.nextplayer.feature.player

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.state.rememberPlaybackSnapshot
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExpandedPlaybackTransportTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()
    private val player = MiniPlayerTestPlayer()
    private val feedback = mutableListOf<HapticFeedbackType>()

    @After
    fun tearDown() = composeRule.runOnIdle { player.release() }

    @Test
    fun shortTapSqueezesTheNeighborsAndTransportClicksUseMatchingHaptics() {
        composeRule.setContent {
            val haptics = object : HapticFeedback {
                override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                    feedback += hapticFeedbackType
                }
            }
            NextPlayerTheme {
                CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                    PlaybackTransportControls(
                        player,
                        rememberPlaybackSnapshot(player),
                        enabled = true,
                    )
                }
            }
        }

        val restPlayWidth = width(R.string.play)
        val restPreviousWidth = width(R.string.player_controls_previous)
        val clock = composeRule.mainClock
        clock.autoAdvance = false
        try {
            button(R.string.play).performTouchInput { click() }
            clock.advanceTimeBy(112)
            val centerControl = composeRule.onNode(
                hasContentDescription(composeRule.activity.getString(R.string.play)) or
                    hasContentDescription(composeRule.activity.getString(R.string.pause_playback)),
            ).getUnclippedBoundsInRoot()
            assertTrue(centerControl.right - centerControl.left > restPlayWidth)
            assertTrue(width(R.string.player_controls_previous) < restPreviousWidth)
        } finally {
            clock.autoAdvance = true
        }
        assertEquals(
            restPlayWidth,
            width(R.string.pause_playback),
        )
        button(R.string.pause_playback).performClick()
        button(R.string.player_controls_previous).performClick()
        button(R.string.player_controls_next).performClick()
        composeRule.runOnIdle {
            assertEquals(
                listOf(
                    HapticFeedbackType.ToggleOn,
                    HapticFeedbackType.ToggleOff,
                    HapticFeedbackType.VirtualKey,
                    HapticFeedbackType.VirtualKey,
                ),
                feedback,
            )
        }
    }

    private fun button(label: Int) =
        composeRule.onNodeWithContentDescription(composeRule.activity.getString(label))

    private fun width(label: Int) = button(label).getUnclippedBoundsInRoot().let {
        it.right -
            it.left
    }
}
