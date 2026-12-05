package dev.anilbeesetti.nextplayer.feature.videopicker.screens.vault

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import dev.anilbeesetti.nextplayer.core.model.MediaLayoutMode
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VaultScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `pressing a layout or sort button expands it and compresses its neighbor`() {
        showScreen()
        composeRule.onNodeWithContentDescription(label = "Quick Settings").performClick()

        val groups = listOf(
            "List" to "Grid",
            "Title" to "Duration",
        )
        for ((label, neighborLabel) in groups) {
            val button = composeRule.onNodeWithText(text = label).performScrollTo()
            val neighbor = composeRule.onNodeWithText(text = neighborLabel)
            val restWidth = button.fetchSemanticsNode().size.width
            val neighborRestWidth = neighbor.fetchSemanticsNode().size.width

            composeRule.mainClock.autoAdvance = false
            try {
                button.performTouchInput { down(center) }
                composeRule.mainClock.advanceTimeBy(500)
                assertTrue(button.fetchSemanticsNode().size.width > restWidth)
                assertTrue(neighbor.fetchSemanticsNode().size.width < neighborRestWidth)
                button.performTouchInput { cancel() }
            } finally {
                composeRule.mainClock.autoAdvance = true
            }
        }
    }

    @Test
    fun `quick settings apply grid and vault specific sort choices`() {
        val actions = showScreen()
        composeRule.onNodeWithContentDescription(label = "Quick Settings").performClick()
        composeRule.onNodeWithText(text = "Location").assertDoesNotExist()
        val sortWidths = listOf(
            "Title",
            "Duration",
            "Date hidden",
            "Size",
        ).map { label ->
            composeRule.onNodeWithText(text = label)
                .performScrollTo()
                .fetchSemanticsNode()
                .size.width
        }
        assertEquals(
            1,
            sortWidths.distinct().size,
        )
        val grid = composeRule.onNodeWithText(text = "Grid")
        grid.performClick().assertIsSelected()
        composeRule.onNodeWithText(text = "List").assertIsNotSelected()
        grid.performClick().assertIsSelected()
        composeRule.onNodeWithText(text = "Date hidden")
            .performScrollTo()
            .performClick()
            .assertIsSelected()
        composeRule.onNode(hasScrollAction() and hasAnyDescendant(hasText("Sort")))
            .performTouchInput { swipeUp() }
        composeRule.onNodeWithText(text = "Newest")
            .assertIsDisplayed()
            .performClick()
            .assertIsSelected()
        assertTrue(actions.isEmpty())
        composeRule.onNodeWithText(text = "Done").performClick()
        assertEquals(
            listOf(
                VaultAction.UpdateQuickSettings(
                    MediaLayoutMode.GRID,
                    sort = Sort(
                        Sort.By.DATE,
                        Sort.Order.DESCENDING,
                    ),
                ),
            ),
            actions,
        )
    }

    @Test
    fun `cancel does not change vault settings`() {
        val actions = showScreen()
        composeRule.onNodeWithContentDescription(label = "Quick Settings").performClick()
        composeRule.onNodeWithText(text = "Grid").performClick()
        composeRule.onNodeWithText(text = "Duration")
            .performScrollTo()
            .performClick()
            .assertIsSelected()
        composeRule.onNodeWithText(text = "Cancel").performClick()
        assertTrue(actions.isEmpty())
        composeRule.onNodeWithContentDescription(label = "Quick Settings").performClick()
        composeRule.onNodeWithText(text = "Done").performClick()
        assertEquals(
            listOf(
                VaultAction.UpdateQuickSettings(
                    MediaLayoutMode.LIST,
                    sort = Sort(
                        Sort.By.TITLE,
                        Sort.Order.ASCENDING,
                    ),
                ),
            ),
            actions,
        )
    }

    @Test
    fun `locked vault does not expose quick settings`() {
        composeRule.setContent {
            NextPlayerTheme {
                VaultScreenContent(
                    state = VaultUiState(stage = VaultStage.LOCKED),
                    onAction = {},
                )
            }
        }
        composeRule.onNodeWithContentDescription(label = "Quick Settings").assertDoesNotExist()
    }

    @Test
    fun `dismissing quick settings sheet discards staged changes`() {
        val actions = showScreen()
        composeRule.onNodeWithContentDescription(label = "Quick Settings").performClick()
        composeRule.onNodeWithText(text = "Grid").performClick()
        composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss))
            .performSemanticsAction(SemanticsActions.Dismiss)
        composeRule.onNodeWithText(text = "Done").assertDoesNotExist()
        assertTrue(actions.isEmpty())

        composeRule.onNodeWithContentDescription(label = "Quick Settings").performClick()
        composeRule.onNodeWithText(text = "List").assertIsSelected()
    }

    private fun showScreen(): MutableList<VaultAction> {
        val actions = mutableListOf<VaultAction>()
        composeRule.setContent {
            NextPlayerTheme {
                VaultScreenContent(
                    state = VaultUiState(
                        stage = VaultStage.UNLOCKED,
                        sort = Sort(
                            Sort.By.TITLE,
                            Sort.Order.ASCENDING,
                        ),
                    ),
                    onAction = actions::add,
                )
            }
        }
        return actions
    }
}
