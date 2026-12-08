package dev.anilbeesetti.nextplayer

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.ui.base.DataState
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.more.screens.history.HistoryAction
import dev.anilbeesetti.nextplayer.feature.more.screens.history.HistoryScreenContent
import dev.anilbeesetti.nextplayer.feature.more.screens.history.HistoryUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HistoryScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun turningHistoryOffAndOnRequiresConfirmation() {
        val state = mutableStateOf(
            value = HistoryUiState(history = DataState.Success(value = listOf(Video.sample))),
        )
        val actions = mutableListOf<HistoryAction>()
        composeRule.setContent {
            NextPlayerTheme {
                HistoryScreenContent(state = state.value) { action ->
                    actions += action
                    if (action is HistoryAction.SetHistoryEnabled) {
                        state.value = state.value.copy(
                            preferences = state.value.preferences.copy(
                                isHistoryPaused = !action.enabled,
                            ),
                            history = DataState.Success(value = emptyList()),
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithContentDescription(label = "Turn off watch history").performClick()
        composeRule.onNodeWithText(
            text = "Turning off watch history will clear your watch history " +
                "and stop recording videos you watch.",
        ).assertExists()
        composeRule.runOnIdle {
            assertEquals(
                emptyList<HistoryAction>(),
                actions,
            )
        }
        composeRule.onNodeWithText(text = "Cancel").performClick()
        composeRule.runOnIdle {
            assertEquals(
                emptyList<HistoryAction>(),
                actions,
            )
        }

        composeRule.onNodeWithContentDescription(label = "Turn off watch history").performClick()
        confirm(text = "Turn off watch history")
        composeRule.onNodeWithText(text = "Watch history is turned off").assertExists()
        composeRule.runOnIdle {
            assertEquals(
                listOf(HistoryAction.SetHistoryEnabled(enabled = false)),
                actions,
            )
        }

        composeRule.onNodeWithText(text = "Clear history").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription(label = "Turn on watch history").performClick()
        composeRule.onNodeWithText(
            text = "Start recording videos you watch in your watch history?",
        ).assertExists()
        composeRule.onNodeWithText(text = "Cancel").performClick()
        composeRule.onNodeWithText(text = "Watch history is turned off").assertExists()
        composeRule.runOnIdle {
            assertEquals(
                1,
                actions.size,
            )
        }

        composeRule.onNodeWithContentDescription(label = "Turn on watch history").performClick()
        confirm(text = "Turn on watch history")
        composeRule.onNodeWithText(text = "No watch history").assertExists()
        composeRule.runOnIdle {
            assertEquals(
                listOf(
                    HistoryAction.SetHistoryEnabled(enabled = false),
                    HistoryAction.SetHistoryEnabled(enabled = true),
                ),
                actions,
            )
        }
    }

    @Test
    fun clearHistoryRequiresConfirmationAndShowsEmptyState() {
        val state = mutableStateOf(
            value = HistoryUiState(history = DataState.Success(value = listOf(Video.sample))),
        )
        val actions = mutableListOf<HistoryAction>()
        composeRule.setContent {
            NextPlayerTheme {
                HistoryScreenContent(state = state.value) { action ->
                    actions += action
                    if (action == HistoryAction.ClearHistory) {
                        state.value =
                            state.value.copy(history = DataState.Success(value = emptyList()))
                    }
                }
            }
        }
        composeRule.onNodeWithText(text = "Clear history").performClick()
        composeRule.onNodeWithText(text = "Remove all watched videos from history?").assertExists()
        composeRule.onNodeWithText(text = "Cancel").performClick()
        composeRule.runOnIdle {
            assertEquals(
                emptyList<HistoryAction>(),
                actions,
            )
        }
        composeRule.onNodeWithText(text = "Clear history").performClick()
        composeRule.onNodeWithText(text = "Clear all").performClick()
        composeRule.onNodeWithText(text = "No watch history").assertExists()
        composeRule.runOnIdle {
            assertEquals(
                listOf(element = HistoryAction.ClearHistory),
                actions,
            )
        }
    }

    @Test
    fun longPressAndDragSelectsVideosAndRemovesOnlyTheSelection() {
        val first = Video.sample.copy(
            uriString = "content://first",
            nameWithExtension = "First.mp4",
        )
        val second = Video.sample.copy(
            uriString = "content://second",
            nameWithExtension = "Second.mp4",
        )
        val third = Video.sample.copy(
            uriString = "content://third",
            nameWithExtension = "Third.mp4",
        )
        val videos = mutableStateOf(
            value = listOf(
                first,
                second,
                third,
            ),
        )
        val actions = mutableListOf<HistoryAction>()
        composeRule.setContent {
            NextPlayerTheme {
                HistoryScreenContent(
                    state = HistoryUiState(history = DataState.Success(value = videos.value)),
                ) { action ->
                    actions += action
                    if (action is HistoryAction.RemoveFromHistory) {
                        videos.value = videos.value.filterNot { it.uriString in action.uris }
                    }
                }
            }
        }

        composeRule.onNodeWithText(first.displayName).performTouchInput { longClick() }
        composeRule.onNodeWithText(text = "1/3").assertExists()
        composeRule.onNodeWithText(text = "All").performClick()
        composeRule.onNodeWithText(text = "3/3").assertExists()
        composeRule.onNode(matcher = hasText(text = "3/3") and hasClickAction()).performClick()
        composeRule.onNodeWithContentDescription(label = "Remove from history").assertDoesNotExist()

        val firstRow = composeRule.onNodeWithText(first.displayName).fetchSemanticsNode()
        val secondRow = composeRule.onNodeWithText(second.displayName).fetchSemanticsNode()
        composeRule.onRoot().performTouchInput { down(firstRow.boundsInRoot.center) }
        composeRule.mainClock.advanceTimeBy(650)
        composeRule.onRoot().performTouchInput {
            moveTo(secondRow.boundsInRoot.center)
            up()
        }
        composeRule.onNodeWithText(text = "2/3").assertExists()
        composeRule.onNodeWithContentDescription(label = "Remove from history").performClick()

        composeRule.onNodeWithText(first.displayName).assertDoesNotExist()
        composeRule.onNodeWithText(second.displayName).assertDoesNotExist()
        composeRule.onNodeWithText(third.displayName).assertExists()
        composeRule.onNodeWithText(text = "History").assertExists()
        composeRule.runOnIdle {
            assertEquals(
                listOf(
                    HistoryAction.RemoveFromHistory(
                        uris = listOf(
                            first.uriString,
                            second.uriString,
                        ),
                    ),
                ),
                actions,
            )
        }
    }

    @Test
    fun disabledHistoryHidesExistingEntries() {
        composeRule.setContent {
            NextPlayerTheme {
                HistoryScreenContent(
                    state = HistoryUiState(
                        history = DataState.Success(value = listOf(Video.sample)),
                        preferences = ApplicationPreferences(isHistoryPaused = true),
                    ),
                    onAction = {},
                )
            }
        }
        composeRule.onNodeWithText(text = "Watch history is turned off").assertExists()
        composeRule.onNodeWithText(Video.sample.displayName).assertDoesNotExist()
    }

    private fun confirm(text: String) {
        composeRule.onNode(matcher = hasText(text = text) and hasClickAction()).performClick()
    }
}
