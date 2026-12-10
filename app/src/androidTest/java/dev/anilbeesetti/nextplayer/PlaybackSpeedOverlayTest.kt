package dev.anilbeesetti.nextplayer

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.media3.exoplayer.ExoPlayer
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.ui.PlaybackSpeedSelectorView
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PlaybackSpeedOverlayTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun speedOverlayStepsAppliesPresetsAndAcceptsAnExactSpeed() {
        val player = composeRule.runOnIdle { ExoPlayer.Builder(composeRule.activity).build() }
        try {
            composeRule.setContent {
                NextPlayerTheme {
                    Box(Modifier.fillMaxSize()) {
                        PlaybackSpeedSelectorView(
                            show = true,
                            player = player,
                        )
                    }
                }
            }

            composeRule.onNodeWithText(label(R.string.playback_speed)).assertExists()
            val decrease = action(R.string.decrease_playback_speed).getUnclippedBoundsInRoot()
            val increase = action(R.string.increase_playback_speed).getUnclippedBoundsInRoot()
            val row = composeRule.onNodeWithText(label(R.string.skip_silence))
                .getUnclippedBoundsInRoot()
            assertEquals(
                row.left.value,
                decrease.left.value,
                0.01f,
            )
            assertEquals(
                row.right.value,
                increase.right.value,
                0.01f,
            )
            assertEquals(
                48.dp.value,
                (decrease.right - decrease.left).value,
                0.5f,
            )
            assertEquals(
                48.dp.value,
                (increase.right - increase.left).value,
                0.5f,
            )
            action(R.string.increase_playback_speed).performClick()
            assertSpeed(
                player,
                1.05f,
            )
            action(R.string.decrease_playback_speed).performClick()
            assertSpeed(
                player,
                1f,
            )
            val slider = composeRule.onNode(
                SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress),
            )
            slider.performSemanticsAction(SemanticsActions.SetProgress) { it(0.25f) }
            assertSpeed(
                player,
                0.25f,
            )
            action(R.string.decrease_playback_speed).assertIsNotEnabled()
            slider.performSemanticsAction(SemanticsActions.SetProgress) { it(8f) }
            assertSpeed(
                player,
                8f,
            )
            action(R.string.increase_playback_speed).assertIsNotEnabled()
            val presetWidths = listOf(
                "0.25×",
                "1×",
                "8×",
            ).map { label ->
                val bounds = composeRule.onNodeWithText(label).performScrollTo()
                    .getUnclippedBoundsInRoot()
                (bounds.right - bounds.left).value
            }
            presetWidths.forEach { width ->
                assertEquals(
                    presetWidths.first(),
                    width,
                    0.01f,
                )
            }
            composeRule.onNodeWithText("2×").performScrollTo().performClick()
            assertSpeed(
                player,
                2f,
            )

            action(R.string.edit_playback_speed).performClick()
            val field = composeRule.onNodeWithText(label(R.string.speed))
            val dialogDone = composeRule.onNode(
                hasText(label(R.string.done)) and hasAnyAncestor(isDialog()),
            )
            field.performTextReplacement("9")
            dialogDone.assertIsNotEnabled()
            field.performTextReplacement("1,37")
            dialogDone.assertIsEnabled().performClick()
            assertSpeed(
                player,
                1.37f,
            )

            composeRule.onNodeWithText(label(R.string.done)).assertDoesNotExist()
            val skipSilence = composeRule.onNodeWithText(
                label(R.string.skip_silence),
            ).performScrollTo()
            skipSilence.assertIsOff().performClick().assertIsOn()
            skipSilence.performClick().assertIsOff()
            assertSpeed(
                player,
                1.37f,
            )
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    private fun assertSpeed(player: ExoPlayer, speed: Float) {
        composeRule.runOnIdle {
            assertEquals(
                speed,
                player.playbackParameters.speed,
                0.001f,
            )
        }
    }

    private fun action(id: Int) = composeRule.onNodeWithContentDescription(label(id))

    private fun label(id: Int) = composeRule.activity.getString(id)
}
