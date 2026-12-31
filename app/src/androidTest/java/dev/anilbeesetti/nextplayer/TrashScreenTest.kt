package dev.anilbeesetti.nextplayer

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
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
import dev.anilbeesetti.nextplayer.feature.more.screens.trash.TrashAction
import dev.anilbeesetti.nextplayer.feature.more.screens.trash.TrashScreenContent
import dev.anilbeesetti.nextplayer.feature.more.screens.trash.TrashUiState
import dev.anilbeesetti.nextplayer.feature.more.screens.trash.sortedForTrash
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TrashScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val videos = (1..3).map { index ->
        Video.sample.copy(
            id = index.toLong(),
            uriString = "content://video/$index",
            nameWithExtension = "Clip $index.mp4",
            height = 1080,
            dateAdded = System.currentTimeMillis() / 1000,
            expiresAtEpochSeconds = System.currentTimeMillis() / 1000 + (index * 24 - 1) * 3600,
        )
    }
    private val actions = mutableListOf<TrashAction>()

    @Test
    fun expirySortAndDeleteAllConfirmation() {
        showTrash()
        composeRule.onNodeWithText("Deletes in 3 days").assertExists()
        composeRule.onNodeWithText("NEW").assertDoesNotExist()
        composeRule.onNodeWithText("1080p").assertDoesNotExist()
        assertTrue(topOf("Clip 3") < topOf("Clip 1"))

        val sort = composeRule.onNodeWithContentDescription("Sort by")
        sort.performClick()
        composeRule.onNodeWithText("Date deleted").assertExists()
        composeRule.onNodeWithText("Descending").performClick()
        composeRule.onNodeWithText("Ascending").assertExists()
        composeRule.onNodeWithText("Duration").assertExists()
        composeRule.onNodeWithText("Size").assertExists()
        composeRule.onNodeWithText("Title").performClick()
        composeRule.onNodeWithText("Date deleted").assertDoesNotExist()
        assertTrue(topOf("Clip 1") < topOf("Clip 3"))

        val deleteAll = composeRule.onNodeWithText("Delete all")
        deleteAll.performClick()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.runOnIdle { assertTrue(actions.isEmpty()) }
        deleteAll.performClick()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.runOnIdle {
            val action = actions.single() as TrashAction.DeletePermanently
            assertEquals(
                videos.map {
                    it.uriString
                }.toSet(),
                action.selectionItems.map { it.id }.toSet(),
            )
        }
    }

    @Test
    fun longPressDragSelectsRowsAndMoreRestoresThem() {
        showTrash()
        val first = composeRule.onNodeWithText("Clip 3").fetchSemanticsNode().boundsInRoot.center
        val last = composeRule.onNodeWithText("Clip 1").fetchSemanticsNode().boundsInRoot.center
        composeRule.onRoot().performTouchInput { down(first) }
        composeRule.mainClock.advanceTimeBy(650)
        composeRule.onRoot().performTouchInput {
            moveTo(last)
            up()
        }
        composeRule.onNodeWithText("3/3").assertExists()
        composeRule.onNodeWithContentDescription("Restore").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Delete").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("More").performClick()
        composeRule.onNodeWithText("3 videos selected").assertExists()
        composeRule.onNodeWithText("Delete").assertIsEnabled()
        composeRule.onNodeWithText("Restore").performClick()
        composeRule.runOnIdle {
            val action = actions.single() as TrashAction.Restore
            assertEquals(
                videos.map {
                    it.uriString
                }.toSet(),
                action.selectionItems.map { it.id }.toSet(),
            )
        }
        composeRule.onNodeWithText("Delete all").assertExists()
    }

    @Test
    fun deletingFromMoreRequiresConfirmationAndUsesTheSelection() {
        showTrash()
        composeRule.onNodeWithText("Clip 2").performTouchInput { longClick() }
        composeRule.onNodeWithContentDescription("More").performClick()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.onNodeWithText("Delete permanently").assertExists()
        composeRule.onNodeWithText("Cancel").performClick()

        composeRule.runOnIdle { assertTrue(actions.isEmpty()) }
        composeRule.onNodeWithText("1/3").assertExists()
        composeRule.onNodeWithContentDescription("More").performClick()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.onNodeWithText("Delete permanently").assertExists()
        composeRule.onNodeWithText("Delete").performClick()

        composeRule.runOnIdle {
            val action = actions.single() as TrashAction.DeletePermanently
            assertEquals(
                listOf(videos[1].uriString),
                action.selectionItems.map { it.id },
            )
        }
        composeRule.onNodeWithText("Delete all").assertExists()
    }

    private fun showTrash() {
        val initialState = TrashUiState(
            preferences = ApplicationPreferences(
                showExtensionField = false,
                showResolutionField = true,
            ),
        )
        val state = mutableStateOf(
            initialState.copy(videos = DataState.Success(videos.sortedForTrash(initialState.sort))),
        )
        composeRule.setContent {
            NextPlayerTheme {
                TrashScreenContent(
                    state = state.value,
                    onAction = { action ->
                        if (action is TrashAction.ChangeSort) {
                            state.value = state.value.copy(
                                sort = action.sort,
                                videos = DataState.Success(videos.sortedForTrash(action.sort)),
                            )
                        } else {
                            actions += action
                        }
                    },
                )
            }
        }
    }

    private fun topOf(title: String) =
        composeRule.onNodeWithText(title).getUnclippedBoundsInRoot().top
}
