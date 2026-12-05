package dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.anilbeesetti.nextplayer.core.domain.MediaHolder
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.Folder
import dev.anilbeesetti.nextplayer.core.model.MediaLayoutMode
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.MediaView
import dev.anilbeesetti.nextplayer.feature.videopicker.state.SelectionManager
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class MediaDragSelectionTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun longPressDragSelectsSkippedRowsAndRestoresSelectionOnReversal() {
        val folders = (1..4).map {
            Folder.sample.copy(
                name = "Folder $it",
                path = "/folder/$it",
            )
        }
        val selection = SelectionManager()
        selection.selectFolder(folders[1])
        composeRule.setContent {
            NextPlayerTheme {
                MediaView(
                    mediaHolder = MediaHolder(
                        videos = emptyList(),
                        folders = folders,
                    ),
                    recentlyPlayedVideo = null,
                    recentlyPlayedFolder = null,
                    preferences = ApplicationPreferences(mediaLayoutMode = MediaLayoutMode.LIST),
                    showHeaders = false,
                    selectionManager = selection,
                    onFolderClick = {},
                    onVideoClick = {},
                )
            }
        }

        val points = folders.map {
            composeRule.onNodeWithText(it.name).fetchSemanticsNode().boundsInRoot.center
        }
        composeRule.onRoot().performTouchInput { down(points.first()) }
        composeRule.mainClock.advanceTimeBy(650)
        composeRule.onRoot().performTouchInput { moveTo(points[2]) }
        composeRule.runOnIdle {
            assertEquals(
                listOf(
                    "/folder/2",
                    "/folder/1",
                    "/folder/3",
                ),
                selection.selectionItems.map {
                    it.id
                },
            )
        }
        composeRule.onRoot().performTouchInput {
            moveTo(points.first())
            up()
        }
        composeRule.runOnIdle {
            assertEquals(
                listOf(
                    "/folder/2",
                    "/folder/1",
                ),
                selection.selectionItems.map { it.id },
            )
        }
    }
}
