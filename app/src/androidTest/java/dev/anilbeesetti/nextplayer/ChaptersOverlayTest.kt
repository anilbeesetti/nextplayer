package dev.anilbeesetti.nextplayer

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.media3.extractor.metadata.Chapter
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.ui.ChaptersView
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ChaptersOverlayTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun showsChapterTimestampsAndSelectsTheClickedChapter() {
        val first = Chapter.Builder().setStartTimeMs(0L).build()
        val second = Chapter.Builder().setStartTimeMs(15_000L).build()
        var selected: Chapter? = null
        composeRule.setContent {
            NextPlayerTheme {
                Box(Modifier.fillMaxSize()) {
                    ChaptersView(
                        show = true,
                        videoSource = null,
                        chapters = listOf(
                            first,
                            second,
                        ),
                        currentChapterIndex = 0,
                        onChapterSelected = { selected = it },
                    )
                }
            }
        }

        val activity = composeRule.activity
        composeRule.onNodeWithText(
            activity.getString(
                R.string.chapter_number,
                1,
            ),
        ).assertIsSelected().assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.Role,
                Role.Button,
            ),
        )
        composeRule.onNodeWithText("00:15").assertExists()
        composeRule.onNodeWithContentDescription(
            activity.getString(R.string.reorder_playlist_item),
        ).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(
            activity.getString(R.string.remove),
        ).assertDoesNotExist()
        val secondChapter = composeRule.onNodeWithText(
            activity.getString(
                R.string.chapter_number,
                2,
            ),
        )
        secondChapter.performTouchInput { swipeLeft() }
        secondChapter.assertExists()
        composeRule.runOnIdle { selected = null }
        secondChapter.performClick()
        composeRule.runOnIdle {
            assertEquals(
                second,
                selected,
            )
        }
    }
}
