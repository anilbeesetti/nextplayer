package dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.anilbeesetti.nextplayer.feature.videopicker.state.SelectionItem
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
// Its own SDK gives this dialog a separate sandbox; in a shared one it upsets later focus tests.
@Config(
    sdk = [35],
    application = android.app.Application::class,
)
class DeleteConfirmationDialogTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun permanentDeletionCanBePreselected() {
        var confirmed: Boolean? = null
        composeRule.setContent {
            DeleteConfirmationDialog(
                selectionItems = setOf(
                    SelectionItem.Video(
                        name = "video.mp4",
                        uriString = "content://media/1",
                        path = "/storage/video.mp4",
                    ),
                ),
                trashSupported = true,
                permanentlyByDefault = true,
                onConfirm = { confirmed = it },
                onCancel = {},
            )
        }

        composeRule.onNodeWithText("Delete").performClick()

        composeRule.runOnIdle {
            assertEquals(
                true,
                confirmed,
            )
        }
    }
}
