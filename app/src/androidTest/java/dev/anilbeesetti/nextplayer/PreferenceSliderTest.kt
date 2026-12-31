package dev.anilbeesetti.nextplayer

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceSlider
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PreferenceSliderTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun displaysValueBesideTitleAndResetsFromTheSliderRow() {
        val value = mutableFloatStateOf(4f)
        composeRule.setContent {
            NextPlayerTheme {
                PreferenceSlider(
                    title = "Max lines",
                    description = "Choose how many lines to show.",
                    titleValue = value.floatValue.toInt().toString(),
                    value = value.floatValue,
                    valueRange = 0f..5f,
                    steps = 4,
                    onValueChange = { value.floatValue = it },
                    onReset = { value.floatValue = 2f },
                    resetButtonLabel = "Reset max lines",
                )
            }
        }
        val title = composeRule.onNodeWithText(
            "Max lines",
            useUnmergedTree = true,
        )
            .getUnclippedBoundsInRoot()
        val displayValue = composeRule.onNodeWithText(
            "4",
            useUnmergedTree = true,
        )
            .getUnclippedBoundsInRoot()
        assertTrue(title.right < displayValue.left)
        assertTrue(title.bottom > displayValue.top)

        val slider = composeRule.onNode(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo),
        )
        val reset = composeRule.onNodeWithContentDescription("Reset max lines")
        assertTrue(slider.getUnclippedBoundsInRoot().right < reset.getUnclippedBoundsInRoot().left)
        reset.performClick()
        composeRule.onNodeWithText(
            "2",
            useUnmergedTree = true,
        ).assertExists()
    }

    @Test
    fun directionKeysVisitAdjacentStopsOnSmallDiscreteRange() {
        val value = mutableFloatStateOf(0f)
        composeRule.setContent {
            NextPlayerTheme {
                PreferenceSlider(
                    title = "Max lines",
                    description = "Choose how many lines to show.",
                    titleValue = value.floatValue.toInt().toString(),
                    value = value.floatValue,
                    valueRange = 0f..5f,
                    steps = 4,
                    onValueChange = { value.floatValue = it },
                    onReset = { value.floatValue = 2f },
                    resetButtonLabel = "Reset max lines",
                )
            }
        }

        val row = composeRule.onNode(hasText("Max lines") and hasClickAction())
        row.performSemanticsAction(SemanticsActions.RequestFocus) { it() }
        row.performKeyInput { pressKey(Key.DirectionRight) }
        composeRule.runOnIdle {
            assertEquals(
                1f,
                value.floatValue,
                0f,
            )
        }
        row.performKeyInput { pressKey(Key.DirectionLeft) }
        composeRule.runOnIdle {
            assertEquals(
                0f,
                value.floatValue,
                0f,
            )
        }
        row.performKeyInput { pressKey(Key.Enter) }
        composeRule.runOnIdle {
            assertEquals(
                2f,
                value.floatValue,
                0f,
            )
        }
    }
}
