package dev.anilbeesetti.nextplayer.feature.playlist.screens.list

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.test.core.app.ApplicationProvider
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.data.playlist.M3UUrlProgress
import dev.anilbeesetti.nextplayer.core.model.PlaylistSummary
import dev.anilbeesetti.nextplayer.core.model.PlaylistType
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.ui.base.ActionState
import dev.anilbeesetti.nextplayer.core.ui.base.DataState
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PlaylistListScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun longPressDragSelectsPlaylistsAndMoreOpensPlaylistActions() {
        val playlist = playlistSummary().copy(name = "Weekend")
        val second = playlist.copy(
            id = playlist.id + 1,
            name = "Weeknight",
        )
        val selected = mutableStateOf(emptySet<Long>())
        composeRule.setContent {
            NextPlayerTheme {
                PlaylistListScreenContent(
                    state = PlaylistListUiState(
                        playlistsDataState = DataState.Success(
                            listOf(
                                playlist,
                                second,
                            ),
                        ),
                        selectedIds = selected.value,
                    ),
                    readSelectedIds = { selected.value },
                    onAction = {
                        when (it) {
                            is PlaylistUiAction.ToggleSelection -> selected.value = setOf(it.id)
                            is PlaylistUiAction.SetDragSelection -> selected.value = it.ids
                            PlaylistUiAction.ClearSelection -> selected.value = emptySet()
                            else -> Unit
                        }
                    },
                )
            }
        }

        val start = composeRule.onNodeWithText("Weekend").fetchSemanticsNode().boundsInRoot.center
        val end = composeRule.onNodeWithText("Weeknight").fetchSemanticsNode().boundsInRoot.center
        val root = composeRule.onRoot()
        root.performTouchInput { down(start) }
        composeRule.mainClock.advanceTimeBy(700)
        root.performTouchInput {
            moveTo(end)
            up()
        }
        composeRule.onNodeWithText("Import").assertDoesNotExist()
        composeRule.onNodeWithText("2/2").assertIsDisplayed()
        composeRule.onNodeWithText("Deselect all").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("More").performClick()
        composeRule.onNodeWithText("Share").assertIsDisplayed()
        composeRule.onNodeWithText("Export").assertIsDisplayed()
        composeRule.onNodeWithText("Merge playlists").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").assertIsDisplayed()
    }

    @Test
    fun toolbarAddAndImportOpenTheirOwnFlows() {
        val dialog = mutableStateOf(PlaylistCreationDialog.NONE)
        val actions = mutableListOf<PlaylistUiAction>()
        composeRule.setContent {
            NextPlayerTheme {
                PlaylistListScreenContent(
                    state = PlaylistListUiState(
                        playlistsDataState = DataState.Success(value = emptyList()),
                        creationDialog = dialog.value,
                    ),
                    onAction = { action ->
                        actions.add(action)
                        if (action == PlaylistUiAction.ShowImportChooser) {
                            dialog.value = PlaylistCreationDialog.IMPORT_CHOOSER
                        }
                    },
                )
            }
        }

        composeRule.onNodeWithText("Add").performClick()
        composeRule.onNodeWithText("Import").performClick()
        composeRule.onNodeWithText("Create local playlist").assertDoesNotExist()
        composeRule.onNodeWithText("Add M3U playlist from file").assertIsDisplayed()
        composeRule.onNodeWithText("Add M3U playlist from URL").performClick()
        assertEquals(
            listOf(
                PlaylistUiAction.ChooseLocalPlaylist,
                PlaylistUiAction.ShowImportChooser,
                PlaylistUiAction.ChooseM3UUrl,
            ),
            actions,
        )
    }

    @Test
    fun sortByNameAndDateCreatedUsesTheSelectedOrder() {
        val oldest = playlistSummary().copy(
            name = "Zulu",
            createdAt = 10L,
        )
        val newest = oldest.copy(
            id = 6,
            name = "Alpha",
            createdAt = 20L,
        )
        composeRule.setContent {
            NextPlayerTheme {
                PlaylistListScreenContent(
                    state = PlaylistListUiState(
                        playlistsDataState = DataState.Success(
                            value = listOf(
                                newest,
                                oldest,
                            ),
                        ),
                    ),
                )
            }
        }

        fun assertRowOrder(first: String, second: String) {
            val firstTop = composeRule.onNodeWithText(first).getUnclippedBoundsInRoot().top
            val secondTop = composeRule.onNodeWithText(second).getUnclippedBoundsInRoot().top
            assertTrue(firstTop < secondTop)
        }

        val sort = composeRule.onNodeWithContentDescription("Sort by")
        val sheet = composeRule.onNodeWithText("Sort by")
        assertRowOrder(
            oldest.name,
            newest.name,
        )
        sort.performClick()
        composeRule.onNodeWithText("Name").performClick()
        sheet.assertDoesNotExist()
        assertRowOrder(
            newest.name,
            oldest.name,
        )

        sort.performClick()
        composeRule.onNodeWithText("Date created").performClick()
        sheet.assertDoesNotExist()
        assertRowOrder(
            oldest.name,
            newest.name,
        )

        sort.performClick()
        composeRule.onNodeWithText("Ascending").performClick()
        composeRule.onNodeWithText("Descending").assertIsDisplayed()
        composeRule.onNodeWithText("Date created").performClick()
        sheet.assertDoesNotExist()
        assertRowOrder(
            newest.name,
            oldest.name,
        )
    }

    @Test
    fun createDialogEmitsCreateAction() {
        val actions = mutableListOf<PlaylistUiAction>()
        val beach = Video.sample.copy(
            nameWithExtension = "Beach.mp4",
            uriString = "content://beach",
        )
        val concert = Video.sample.copy(
            nameWithExtension = "Concert.mp4",
            uriString = "content://concert",
        )

        composeRule.setContent {
            NextPlayerTheme {
                PlaylistListScreenContent(
                    state = PlaylistListUiState(
                        playlistsDataState = DataState.Success(value = emptyList()),
                        creationDialog = PlaylistCreationDialog.LOCAL_NAME,
                        playlistVideos = listOf(
                            beach,
                            concert,
                        ),
                    ),
                    onAction = actions::add,
                )
            }
        }

        composeRule.onNodeWithText(text = "Create playlist").assertIsDisplayed()
        val nameField = composeRule.onNodeWithText(text = "Playlist name")
        // On TV the field is selected but read-only until the remote activates it.
        if (ApplicationProvider.getApplicationContext<Context>().isTelevision) {
            nameField.performKeyInput { pressKey(Key.DirectionCenter) }
        }
        nameField.performTextInput(text = "Movies")
        nameField.performImeAction()
        composeRule.onNodeWithText(text = "Create playlist").assertIsDisplayed()
        val searchField = composeRule.onNodeWithText(text = "Search videos")
        if (ApplicationProvider.getApplicationContext<Context>().isTelevision) {
            searchField.performKeyInput { pressKey(Key.DirectionCenter) }
        }
        searchField.performTextInput("concert")
        composeRule.onAllNodesWithText(text = "Beach").assertCountEquals(expectedSize = 0)
        composeRule.onNodeWithText(text = "Concert").performClick()
        composeRule.onNodeWithContentDescription(label = "Navigate up").performClick()
        composeRule.onNodeWithText(text = "Movies").assertIsDisplayed()
        composeRule.onNodeWithText(text = "Next").performClick()
        composeRule.onNodeWithText(text = "Create").performClick()

        assertEquals(
            listOf(
                PlaylistUiAction.CreateLocal(
                    name = "Movies",
                    videoUris = listOf(concert.uriString),
                ),
            ),
            actions,
        )
        composeRule.onAllNodesWithText(text = "M3U URL").assertCountEquals(expectedSize = 0)
    }

    @Test
    fun loadingM3UUrlShowsProgressAndCanBeCancelled() {
        val actions = mutableListOf<PlaylistUiAction>()
        composeRule.setContent {
            NextPlayerTheme {
                PlaylistListScreenContent(
                    state = PlaylistListUiState(
                        playlistsDataState = DataState.Success(value = emptyList()),
                        creationDialog = PlaylistCreationDialog.M3U_URL,
                        saveActionState = ActionState.Running,
                        m3uUrlProgress = M3UUrlProgress.Downloading(42),
                    ),
                    onAction = actions::add,
                )
            }
        }

        composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
            .assertIsDisplayed()
        composeRule.onNodeWithText("New M3U playlist").assertIsDisplayed()
        composeRule.onNodeWithText("Downloading playlist…").assertIsDisplayed()
        composeRule.onNodeWithText("42%").assertIsDisplayed()
        composeRule.onAllNodesWithText("Load").assertCountEquals(0)
        composeRule.onNodeWithText("Cancel").performClick()
        assertEquals(
            listOf(PlaylistUiAction.DismissCreation),
            actions,
        )
    }

    @Test
    fun playlistRowShowsCountAndOpensPlaylistWithoutAnOverflowMenu() {
        val playlist = playlistSummary()
        val actions = mutableListOf<PlaylistUiAction>()
        composeRule.setContent {
            NextPlayerTheme {
                PlaylistListScreenContent(
                    state = PlaylistListUiState(
                        playlistsDataState = DataState.Success(value = listOf(playlist)),
                    ),
                    onAction = actions::add,
                )
            }
        }

        composeRule.onNodeWithText("Local · 2 videos").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Playlist actions").assertDoesNotExist()
        composeRule.onNodeWithText(playlist.name).performClick()
        assertEquals(
            listOf(PlaylistUiAction.OnPlaylistClick(playlist)),
            actions,
        )
    }

    @Test
    fun emptySuccessShowsEmptyState() {
        composeRule.setContent {
            NextPlayerTheme {
                PlaylistListScreenContent(
                    state = PlaylistListUiState(
                        playlistsDataState = DataState.Success(value = emptyList()),
                    ),
                )
            }
        }

        composeRule.onNodeWithText(text = "No playlists yet").assertIsDisplayed()
    }
}

private fun playlistSummary() = PlaylistSummary(
    id = 7,
    name = "Movies",
    type = PlaylistType.LOCAL,
    itemCount = 2,
    lastRefreshedAt = null,
)
