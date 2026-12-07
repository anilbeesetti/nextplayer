package dev.anilbeesetti.nextplayer.feature.videopicker.screens.vault

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import dev.anilbeesetti.nextplayer.core.model.AudioStreamInfo
import dev.anilbeesetti.nextplayer.core.model.MediaInfo
import dev.anilbeesetti.nextplayer.core.model.MediaLayoutMode
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.model.SubtitleStreamInfo
import dev.anilbeesetti.nextplayer.core.model.Video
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
    @Config(qualifiers = "w320dp-h900dp")
    fun `portrait keypad stays in place through PIN confirmation`() {
        verifyPinSetup(sideBySide = false)
    }

    @Test
    @Config(qualifiers = "w540dp-h360dp-land")
    fun `landscape keypad fits beside the prompt and stays in place through PIN confirmation`() {
        verifyPinSetup(sideBySide = true)
    }

    private fun verifyPinSetup(sideBySide: Boolean) {
        val state = mutableStateOf(VaultUiState(stage = VaultStage.SET_PIN))
        val actions = mutableListOf<VaultAction>()
        composeRule.setContent {
            NextPlayerTheme {
                VaultScreenContent(state = state.value) { action ->
                    actions += action
                    if (action is VaultAction.SubmitNewPin) {
                        state.value = state.value.copy(stage = VaultStage.CONFIRM_PIN)
                    }
                }
            }
        }

        val setupTitle = composeRule.onNodeWithText("Set vault PIN").assertIsDisplayed()
        val firstKey = composeRule.onNodeWithText("1").assertIsDisplayed()
        val titleBounds = setupTitle.fetchSemanticsNode().boundsInRoot
        val keyBounds = firstKey.fetchSemanticsNode().boundsInRoot
        if (sideBySide) {
            assertTrue(titleBounds.right < keyBounds.left)
        } else {
            assertTrue(titleBounds.bottom < keyBounds.top)
        }
        composeRule.onNodeWithText("0").assertIsDisplayed()
        composeRule.onNodeWithText("9").performClick()
        composeRule.onNodeWithContentDescription(
            "Delete last digit",
        ).performScrollTo().performClick()
        for (digit in "1234") {
            composeRule.onNodeWithText(digit.toString()).performScrollTo().performClick()
        }

        val confirmTitle = composeRule.onNodeWithText("Confirm PIN").assertIsDisplayed()
        setupTitle.assertDoesNotExist()
        assertEquals(
            titleBounds.top,
            confirmTitle.fetchSemanticsNode().boundsInRoot.top,
            0f,
        )
        assertEquals(
            keyBounds.top,
            firstKey.fetchSemanticsNode().boundsInRoot.top,
            0f,
        )
        for (digit in "1234") {
            composeRule.onNodeWithText(digit.toString()).performScrollTo().performClick()
        }
        assertEquals(
            listOf(
                VaultAction.SubmitNewPin("1234"),
                VaultAction.SubmitPinConfirmation("1234"),
            ),
            actions,
        )
    }

    @Test
    fun `pressing a layout button expands it and compresses its neighbor`() {
        showScreen()
        composeRule.onNodeWithContentDescription(label = "Quick Settings").performClick()

        val button = composeRule.onNodeWithText(text = "List").performScrollTo()
        val neighbor = composeRule.onNodeWithText(text = "Grid")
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

    @Test
    fun `quick settings apply immediately and close after picking a sort field`() {
        val actions = showScreen()
        composeRule.onNodeWithContentDescription(label = "Quick Settings").performClick()
        composeRule.onNodeWithText(text = "Sort by").assertIsDisplayed()
        composeRule.onNodeWithText(text = "Quick Settings").assertDoesNotExist()
        composeRule.onNodeWithText(text = "Location").assertDoesNotExist()
        composeRule.onNodeWithText(text = "Cancel").assertDoesNotExist()
        composeRule.onNodeWithText(text = "Done").assertDoesNotExist()

        val grid = composeRule.onNodeWithText(text = "Grid").performScrollTo()
        grid.performClick().assertIsSelected()
        composeRule.onNodeWithText(text = "List").assertIsNotSelected()
        composeRule.onNodeWithText(text = "Ascending").performScrollTo().performClick()
        composeRule.onNodeWithText(text = "Descending").assertIsDisplayed()
        assertEquals(
            listOf(
                VaultAction.UpdateQuickSettings(
                    MediaLayoutMode.GRID,
                    sort = Sort(
                        Sort.By.TITLE,
                        Sort.Order.ASCENDING,
                    ),
                ),
                VaultAction.UpdateQuickSettings(
                    MediaLayoutMode.GRID,
                    sort = Sort(
                        Sort.By.TITLE,
                        Sort.Order.DESCENDING,
                    ),
                ),
            ),
            actions,
        )

        composeRule.onNodeWithText(text = "Date hidden").performScrollTo().performClick()
        composeRule.onNodeWithText(text = "Sort by").assertDoesNotExist()
        assertEquals(
            VaultAction.UpdateQuickSettings(
                MediaLayoutMode.GRID,
                sort = Sort(
                    Sort.By.DATE,
                    Sort.Order.DESCENDING,
                ),
            ),
            actions.last(),
        )
    }

    @Test
    fun `shuffle is left of sort and is enabled when the vault contains videos`() {
        val state = mutableStateOf(VaultUiState(stage = VaultStage.UNLOCKED))
        val actions = mutableListOf<VaultAction>()
        composeRule.setContent {
            NextPlayerTheme {
                VaultScreenContent(
                    state = state.value,
                    onAction = actions::add,
                )
            }
        }
        val shuffle = composeRule.onNodeWithText("Shuffle").assertIsNotEnabled()
        val sort = composeRule.onNodeWithContentDescription("Quick Settings")
        assertTrue(
            shuffle.fetchSemanticsNode().boundsInRoot.right <
                sort.fetchSemanticsNode().boundsInRoot.left,
        )
        composeRule.runOnIdle {
            state.value = state.value.copy(hiddenVideos = listOf(Video.sample))
        }
        shuffle.performClick()
        assertEquals(
            listOf(VaultAction.Shuffle),
            actions,
        )
    }

    @Test
    fun `long press drag selects a range and opens vault actions from the toolbar`() {
        val videos = List(3) { index ->
            Video.sample.copy(
                id = index.toLong(),
                nameWithExtension = "Hidden clip ${index + 1}.mp4",
                uriString = "content://example/vault/$index",
            )
        }
        val actions = mutableListOf<VaultAction>()
        composeRule.setContent {
            NextPlayerTheme {
                VaultScreenContent(
                    state = VaultUiState(
                        stage = VaultStage.UNLOCKED,
                        hiddenVideos = videos,
                    ),
                    onAction = actions::add,
                )
            }
        }

        val first = composeRule.onNodeWithText(
            "Hidden clip 1",
        ).fetchSemanticsNode().boundsInRoot.center
        val last = composeRule.onNodeWithText(
            "Hidden clip 3",
        ).fetchSemanticsNode().boundsInRoot.center
        composeRule.onRoot().performTouchInput { down(first) }
        composeRule.mainClock.advanceTimeBy(650)
        composeRule.onRoot().performTouchInput {
            moveTo(last)
            up()
        }

        composeRule.onNodeWithText("3/3").assertIsDisplayed()
        composeRule.onNodeWithText("Hidden videos").assertIsDisplayed()
        composeRule.onNodeWithText("Shuffle").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("More").performClick()
        composeRule.onNodeWithText("Unhide").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").assertIsDisplayed()
        composeRule.onNodeWithText("Play").performClick()
        composeRule.runOnIdle {
            val action = actions.single() as VaultAction.PlaySelected
            assertEquals(
                videos.map { it.uriString },
                action.selectionItems.map { it.id },
            )
        }
        composeRule.onNodeWithText("Shuffle").assertIsDisplayed()
    }

    @Test
    fun `vault settings sheet opens current PIN verification`() {
        val state = mutableStateOf(VaultUiState(stage = VaultStage.UNLOCKED))
        composeRule.setContent {
            NextPlayerTheme {
                VaultScreenContent(state = state.value) { action ->
                    if (action == VaultAction.ChangePin) {
                        state.value = state.value.copy(stage = VaultStage.VERIFY_CURRENT_PIN)
                    }
                }
            }
        }

        composeRule.onNodeWithContentDescription("Vault settings").performClick()
        composeRule.onNodeWithText("Vault settings").assertIsDisplayed()
        composeRule.onNodeWithText("Change PIN").performClick()
        composeRule.onNodeWithText("Vault settings").assertDoesNotExist()
        composeRule.onNodeWithText("Enter current PIN").assertIsDisplayed()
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
        composeRule.onNodeWithText("Shuffle").assertDoesNotExist()
    }

    @Test
    fun `dismissing quick settings keeps applied layout changes`() {
        val actions = showScreen()
        composeRule.onNodeWithContentDescription(label = "Quick Settings").performClick()
        composeRule.onNodeWithText(text = "Grid")
            .performScrollTo()
            .performClick()
            .assertIsSelected()
        composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss))
            .performSemanticsAction(SemanticsActions.Dismiss)
        composeRule.onNodeWithText(text = "Sort by").assertDoesNotExist()
        assertEquals(
            listOf(
                VaultAction.UpdateQuickSettings(
                    MediaLayoutMode.GRID,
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
    fun `media info scrolls to the final track and can be dismissed without Okay`() {
        val actions = showScreen(
            mediaInfo = MediaInfo(
                video = Video.sample,
                audioStreams = List(2) { index ->
                    AudioStreamInfo(
                        index = index,
                        title = "Audio ${index + 1}",
                        codecName = "AAC",
                        language = null,
                        disposition = 0,
                        bitRate = 0,
                        sampleFormat = null,
                        sampleRate = 0,
                        channels = 0,
                        channelLayout = null,
                    )
                },
                subtitleStreams = List(8) { index ->
                    SubtitleStreamInfo(
                        index = index,
                        title = "Subtitle ${index + 1}",
                        codecName = "SubRip",
                        language = null,
                        disposition = 0,
                    )
                },
            ),
        )

        composeRule.onNodeWithText(text = "Okay").assertDoesNotExist()
        composeRule.onNodeWithText(text = "General").assertIsDisplayed()
        val fileName = composeRule.onNodeWithText(text = Video.sample.nameWithExtension)
            .fetchSemanticsNode().boundsInRoot
        val location = composeRule.onNodeWithText(text = Video.sample.parentPath)
            .fetchSemanticsNode().boundsInRoot
        assertEquals(
            fileName.left,
            location.left,
            0f,
        )
        composeRule.onNodeWithText(text = "Audio").assertDoesNotExist()
        composeRule.onNodeWithText(text = "Audio Track #1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(text = "Audio Track #2").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(text = "Audio 2").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(text = "Subtitle").assertDoesNotExist()
        composeRule.onNodeWithText(text = "Subtitle Track #8").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(text = "Subtitle 8").performScrollTo().assertIsDisplayed()
        composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss))
            .performSemanticsAction(SemanticsActions.Dismiss)
        composeRule.runOnIdle {
            assertEquals(
                listOf(VaultAction.DismissMediaInfo),
                actions,
            )
        }
    }

    private fun showScreen(mediaInfo: MediaInfo? = null): MutableList<VaultAction> {
        val actions = mutableListOf<VaultAction>()
        composeRule.setContent {
            NextPlayerTheme {
                VaultScreenContent(
                    state = VaultUiState(
                        stage = VaultStage.UNLOCKED,
                        mediaInfo = mediaInfo,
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
