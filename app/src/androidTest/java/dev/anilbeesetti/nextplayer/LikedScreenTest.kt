package dev.anilbeesetti.nextplayer

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.ui.base.DataState
import dev.anilbeesetti.nextplayer.core.ui.components.LocalNavigationBottomPadding
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.more.screens.liked.LikedScreenContent
import dev.anilbeesetti.nextplayer.feature.more.screens.liked.LikedUiState
import dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker.MediaPickerAction
import dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker.MediaPickerUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LikedScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun lastLikedVideoScrollsAboveTheMiniPlayer() {
        val videos = (20L downTo 1L).map(::likedVideo)
        val playbackInset = 112.dp
        composeRule.setContent {
            NextPlayerTheme {
                CompositionLocalProvider(LocalNavigationBottomPadding provides playbackInset) {
                    LikedScreenContent(
                        state = LikedUiState(data = DataState.Success(videos)),
                        pickerState = MediaPickerUiState(folderName = null),
                        onNavigateUp = {},
                        onPlay = {},
                        onSelectionAction = {},
                    )
                }
            }
        }

        val list = composeRule.onNode(hasScrollToIndexAction())
        list.performScrollToIndex(videos.lastIndex)
        val lastVideo = composeRule.onNodeWithText(videos.last().displayName).assertIsDisplayed()
        val gap = list.fetchSemanticsNode().boundsInRoot.bottom -
            lastVideo.fetchSemanticsNode().boundsInRoot.bottom
        val insetPixels = with(composeRule.density) { playbackInset.roundToPx() }
        assertTrue(
            "Expected at least ${insetPixels}px below the last video, got ${gap}px",
            gap >= insetPixels,
        )
    }

    @Test
    fun dragSelectionOpensVideoActionsAndUnlikeClearsRemovedSelection() {
        val first = likedVideo(number = 3)
        val second = likedVideo(number = 2)
        val third = likedVideo(number = 1)
        val videos = mutableStateOf(
            value = listOf(
                first,
                second,
                third,
            ),
        )
        val actions = mutableListOf<MediaPickerAction>()

        composeRule.setContent {
            NextPlayerTheme {
                LikedScreenContent(
                    state = LikedUiState(data = DataState.Success(videos.value)),
                    pickerState = MediaPickerUiState(folderName = null),
                    onNavigateUp = {},
                    onPlay = { error("Selection must not start playback") },
                    onSelectionAction = { action ->
                        actions += action
                        if (action is MediaPickerAction.SetVideosLiked && !action.liked) {
                            videos.value = videos.value.filterNot { it.uriString in action.uris }
                        }
                    },
                )
            }
        }

        val firstRow = composeRule.onNodeWithText(first.displayName).fetchSemanticsNode()
        val secondRow = composeRule.onNodeWithText(second.displayName).fetchSemanticsNode()
        composeRule.onRoot().performTouchInput { down(firstRow.boundsInRoot.center) }
        composeRule.mainClock.advanceTimeBy(650)
        composeRule.onRoot().performTouchInput {
            moveTo(secondRow.boundsInRoot.center)
            up()
        }
        composeRule.onNodeWithText(text = "2/3").assertExists()
        composeRule.onNodeWithContentDescription(label = "More").performClick()
        composeRule.onNodeWithText(text = "2 videos selected").assertExists()
        composeRule.onNodeWithText(text = "Play all").assertExists()
        composeRule.onNodeWithText(text = "Add to playlist").assertExists()
        composeRule.onNodeWithText(text = "Add to queue").assertDoesNotExist()
        composeRule.onNodeWithContentDescription(label = "Unlike").performClick()

        composeRule.onNodeWithText(first.displayName).assertDoesNotExist()
        composeRule.onNodeWithText(second.displayName).assertDoesNotExist()
        composeRule.onNodeWithText(third.displayName).assertExists()
        composeRule.onNodeWithText(text = "Shuffle").assertExists()
        composeRule.runOnIdle {
            assertEquals(
                listOf(
                    MediaPickerAction.SetVideosLiked(
                        uris = setOf(
                            first.uriString,
                            second.uriString,
                        ),
                        liked = false,
                    ),
                ),
                actions,
            )
        }
    }

    private fun likedVideo(number: Long) = Video.sample.copy(
        id = number,
        uriString = "content://liked/$number",
        nameWithExtension = "Liked $number.mp4",
        likedAt = number,
    )
}
