package dev.anilbeesetti.nextplayer

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.anilbeesetti.nextplayer.core.ui.components.ConnectedSingleChoiceButtonGroup
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ConnectedButtonGroupTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun compressedLabelEllipsizesOnOneLineDuringPress() {
        val longLabel = "System default"
        composeRule.setContent {
            NextPlayerTheme {
                Box(modifier = Modifier.width(240.dp)) {
                    ConnectedSingleChoiceButtonGroup(
                        options = listOf(
                            "On",
                            "Off",
                            longLabel,
                        ),
                        selectedOption = "On",
                        onSelect = {},
                        label = { it },
                    )
                }
            }
        }

        val neighbor = composeRule.onNodeWithText(
            text = longLabel,
            useUnmergedTree = true,
        )
        fun labelLayout(): TextLayoutResult {
            val results = mutableListOf<TextLayoutResult>()
            neighbor.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
            return results.single()
        }

        val initialWidth = labelLayout().size.width
        val button = composeRule.onNode(hasText("Off") and hasClickAction())
        button.performTouchInput { down(center) }
        try {
            val compressed = labelLayout()
            assertTrue(compressed.size.width < initialWidth)
            assertEquals(
                1,
                compressed.lineCount,
            )
            assertTrue(compressed.isLineEllipsized(0))
        } finally {
            button.performTouchInput { cancel() }
        }
    }
}
