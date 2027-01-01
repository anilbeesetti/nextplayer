package dev.anilbeesetti.nextplayer.feature.videopicker.screens.search

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.anilbeesetti.nextplayer.core.domain.SearchResults
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.Folder
import dev.anilbeesetti.nextplayer.core.model.MediaLayoutMode
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.LocalNavigationBottomPadding
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker.MediaPickerAction
import dev.anilbeesetti.nextplayer.feature.videopicker.state.toSelectedVideo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class SearchScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun lastSearchResultScrollsAboveTheMiniPlayer() {
        val videos = (1L..20L).map(::video)
        val playbackInset = 112.dp
        composeRule.setContent {
            NextPlayerTheme {
                CompositionLocalProvider(LocalNavigationBottomPadding provides playbackInset) {
                    SearchScreenContent(
                        state = SearchUiState(
                            query = "Movie",
                            searchResults = SearchResults(videos = videos),
                        ),
                        onAction = {},
                    )
                }
            }
        }

        val results = composeRule.onNode(hasScrollToIndexAction())
        val lastResult = composeRule.onNodeWithText(videos.last().displayName)
        results.performScrollToIndex(videos.size)
        lastResult.assertIsDisplayed()

        val gap = results.fetchSemanticsNode().boundsInRoot.bottom -
            lastResult.fetchSemanticsNode().boundsInRoot.bottom
        val insetPixels = with(composeRule.density) { playbackInset.roundToPx() }
        assertTrue(
            "Expected at least ${insetPixels}px below the last result, got ${gap}px",
            gap >= insetPixels,
        )
    }

    @Test
    fun selectAllAndPlaySearchResults() {
        val videos = (1L..12L).map(::video)
        val actions = mutableListOf<MediaPickerAction>()
        composeRule.setContent {
            NextPlayerTheme {
                SearchScreenContent(
                    state = SearchUiState(
                        query = "Movie",
                        searchResults = SearchResults(videos = videos),
                    ),
                    onAction = {},
                    onSelectionAction = actions::add,
                )
            }
        }

        composeRule.onNodeWithText(videos.first().displayName).performTouchInput { longClick() }
        composeRule.onNodeWithText("01/12").assertIsDisplayed()
        composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.selection_all),
        )
            .performClick()
        composeRule.onNodeWithText(
            composeRule.activity.getString(
                R.string.selection_count,
                "12",
                12,
            ),
        )
            .assertIsDisplayed()
        composeRule.onNodeWithContentDescription(composeRule.activity.getString(R.string.more))
            .performClick()
        composeRule.onNodeWithContentDescription(composeRule.activity.getString(R.string.rename))
            .assertDoesNotExist()
        val play = composeRule.onNodeWithText(composeRule.activity.getString(R.string.play_all))
        play.performClick()
        play.assertDoesNotExist()

        assertEquals(
            listOf(MediaPickerAction.PlaySelectedItems(videos.map(Video::toSelectedVideo).toSet())),
            actions,
        )
    }

    @Test
    fun likingVideosClosesTheSheetAndClearsSelection() {
        val videos = listOf(
            video(1),
            video(2).copy(likedAt = 1L),
        )
        val actions = mutableListOf<MediaPickerAction>()
        composeRule.setContent {
            NextPlayerTheme {
                SearchScreenContent(
                    state = SearchUiState(
                        query = "Movie",
                        searchResults = SearchResults(videos = videos),
                    ),
                    onAction = {},
                    onSelectionAction = actions::add,
                )
            }
        }

        val first = composeRule.onNodeWithText(videos.first().displayName)
        val second = composeRule.onNodeWithText(videos.last().displayName)
        first.performTouchInput { longClick() }
        second.performClick()
        composeRule.onNodeWithContentDescription(composeRule.activity.getString(R.string.more))
            .performClick()
        val like = composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(R.string.like_video),
        )
        like.performClick()

        like.assertDoesNotExist()
        first.assertIsNotSelected()
        second.assertIsNotSelected()
        assertEquals(
            listOf(
                MediaPickerAction.SetVideosLiked(
                    uris = videos.mapTo(
                        mutableSetOf(),
                        Video::uriString,
                    ),
                    liked = true,
                ),
            ),
            actions,
        )
    }

    @Test
    fun selectionCountKeepsItsWidthWithAThreeDigitTotal() {
        val videos = (1L..120L).map(::video)
        composeRule.setContent {
            NextPlayerTheme {
                SearchScreenContent(
                    state = SearchUiState(
                        query = "Movie",
                        searchResults = SearchResults(videos = videos),
                    ),
                    onAction = {},
                )
            }
        }

        composeRule.onNodeWithText(videos.first().displayName).performTouchInput { longClick() }
        val firstCount = composeRule.onNodeWithText("001/120")
        val firstWidth = firstCount.fetchSemanticsNode().boundsInRoot.width

        composeRule.onNodeWithText(videos[1].displayName).performScrollTo().performClick()
        val secondCount = composeRule.onNodeWithText("002/120")
        assertEquals(
            firstWidth,
            secondCount.fetchSemanticsNode().boundsInRoot.width,
        )
    }

    @Test
    fun gridCardsMatchTheTallestCardInTheirOwnRow() {
        val names = listOf(
            "Short",
            "Folder title\nSecond line",
            "Other",
            "Tiny",
        )
        val folders = names.map { name ->
            Folder.sample.copy(
                path = "/$name",
                name = name,
            )
        }
        composeRule.setContent {
            NextPlayerTheme {
                Box(modifier = Modifier.width(360.dp)) {
                    SearchScreenContent(
                        state = SearchUiState(
                            query = "Folder",
                            searchResults = SearchResults(folders = folders),
                            preferences = ApplicationPreferences(
                                mediaLayoutMode = MediaLayoutMode.GRID,
                            ),
                        ),
                        onAction = {},
                    )
                }
            }
        }

        val bounds = names.map { name ->
            composeRule.onNodeWithText(name).fetchSemanticsNode().boundsInRoot
        }
        val heights = bounds.map { it.height }
        assertEquals(
            listOf(
                heights[0],
                heights[0],
                heights[0],
            ),
            heights.take(3),
        )
        assertTrue(
            "Expected the last row to keep its shorter height, got $bounds",
            heights[3] > 0f && heights[3] < heights[0],
        )
    }

    @Test
    fun switchingToGridKeepsTheVisibleFolderInView() {
        var preferences by mutableStateOf(ApplicationPreferences())
        val folders = (1..40).map { index ->
            Folder.sample.copy(
                path = "/folder-$index",
                name = "Folder $index",
            )
        }
        composeRule.setContent {
            NextPlayerTheme {
                Box(modifier = Modifier.width(360.dp)) {
                    SearchScreenContent(
                        state = SearchUiState(
                            query = "Folder",
                            searchResults = SearchResults(folders = folders),
                            preferences = preferences,
                        ),
                        onAction = {},
                    )
                }
            }
        }

        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(20)
        val anchor = composeRule.onNodeWithText("Folder 20")
        anchor.assertIsDisplayed()

        composeRule.runOnIdle {
            preferences = preferences.copy(mediaLayoutMode = MediaLayoutMode.GRID)
        }
        anchor.assertIsDisplayed()
    }

    @Test
    fun selectionNumbersFollowTapOrderAndCloseGaps() {
        val first = video(1)
        val second = video(2)
        composeRule.setContent {
            NextPlayerTheme {
                SearchScreenContent(
                    state = SearchUiState(
                        query = "Movie",
                        searchResults = SearchResults(
                            videos = listOf(
                                first,
                                second,
                            ),
                        ),
                    ),
                    onAction = {},
                )
            }
        }

        val firstRow = hasText(first.displayName)
        val secondRow = hasText(second.displayName)
        val positionOne = hasContentDescription(
            composeRule.activity.getString(
                R.string.selection_position,
                1,
            ),
        )
        val positionTwo = hasContentDescription(
            composeRule.activity.getString(
                R.string.selection_position,
                2,
            ),
        )

        composeRule.onNode(secondRow).performTouchInput { longClick() }
        composeRule.onNode(firstRow).performClick()
        composeRule.onNode(secondRow and positionOne).assertIsDisplayed()
        composeRule.onNode(firstRow and positionTwo).assertIsDisplayed()

        composeRule.onNode(secondRow).performClick()
        composeRule.onNode(firstRow and positionOne).assertIsDisplayed()
        composeRule.onNode(positionTwo).assertDoesNotExist()
    }

    @Test
    fun compactSelectionExposesActionsThroughMore() {
        val selected = video(1)
        val actions = mutableListOf<MediaPickerAction>()
        composeRule.setContent {
            NextPlayerTheme {
                Box(modifier = Modifier.width(360.dp)) {
                    SearchScreenContent(
                        state = SearchUiState(
                            query = "Movie",
                            searchResults = SearchResults(videos = listOf(selected)),
                        ),
                        onAction = {},
                        onSelectionAction = actions::add,
                    )
                }
            }
        }

        composeRule.onNodeWithText(selected.displayName).performTouchInput { longClick() }
        val play = composeRule.onNodeWithText(composeRule.activity.getString(R.string.play))
        val copy = composeRule.onNodeWithText(composeRule.activity.getString(R.string.copy))
        val delete = composeRule.onNodeWithText(composeRule.activity.getString(R.string.delete))
        play.assertDoesNotExist()
        composeRule.onNodeWithContentDescription(composeRule.activity.getString(R.string.more))
            .performClick()
        composeRule.onNodeWithContentDescription(composeRule.activity.getString(R.string.rename))
            .assertIsDisplayed()
        composeRule.onNodeWithContentDescription(composeRule.activity.getString(R.string.share))
            .assertIsDisplayed()
        play.assertIsDisplayed()
        copy.assertIsDisplayed()
        delete.performScrollTo().assertIsDisplayed()
        val playlistBounds = composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.add_to_playlist),
        ).fetchSemanticsNode().boundsInRoot
        val infoBounds = composeRule.onNodeWithText(composeRule.activity.getString(R.string.info))
            .fetchSemanticsNode().boundsInRoot
        assertTrue(playlistBounds.top < infoBounds.top)

        copy.performScrollTo().performClick()
        delete.assertIsNotDisplayed()

        assertEquals(
            listOf(MediaPickerAction.CopySelectedItems(setOf(selected.toSelectedVideo()))),
            actions,
        )
    }

    @Test
    fun selectionDropsRemovedResultsAndBackExitsSelection() {
        val first = video(1)
        val second = video(2)
        var results by mutableStateOf(
            SearchResults(
                videos = listOf(
                    first,
                    second,
                ),
            ),
        )
        composeRule.setContent {
            NextPlayerTheme {
                SearchScreenContent(
                    state = SearchUiState(
                        query = "Movie",
                        searchResults = results,
                    ),
                    onAction = {},
                )
            }
        }

        composeRule.onNodeWithText(first.displayName).performTouchInput { longClick() }
        composeRule.onNodeWithText(second.displayName).performScrollTo().performClick()
        composeRule.runOnIdle { results = SearchResults(videos = listOf(second)) }
        composeRule.onNodeWithText(
            composeRule.activity.getString(
                R.string.selection_count,
                "1",
                1,
            ),
        )
            .assertIsDisplayed()

        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.onNodeWithText(
            composeRule.activity.getString(
                R.string.selection_count,
                "1",
                1,
            ),
        )
            .assertDoesNotExist()
        composeRule.onNodeWithText(second.displayName).assertIsDisplayed()
    }

    @Test
    fun changingQueryClearsSelectionForAnOverlappingResult() {
        val video = video(1)
        var query by mutableStateOf("Movie")
        var isSearching by mutableStateOf(false)
        composeRule.setContent {
            NextPlayerTheme {
                SearchScreenContent(
                    state = SearchUiState(
                        query = query,
                        searchResults = SearchResults(videos = listOf(video)),
                        isSearching = isSearching,
                    ),
                    onAction = {},
                )
            }
        }

        val result = composeRule.onNodeWithText(video.displayName)
        result.performTouchInput { longClick() }
        result.assertIsSelected()

        composeRule.runOnIdle {
            query = "ovie 1"
            isSearching = true
        }
        result.assertIsDisplayed()
        result.assertIsNotSelected()
        composeRule.runOnIdle { isSearching = false }
        result.performTouchInput { longClick() }
        result.assertIsSelected()
    }

    private fun video(id: Long) = Video.sample.copy(
        id = id,
        uriString = "content://media/external/video/media/$id",
        nameWithExtension = "Movie $id.mp4",
    )
}
