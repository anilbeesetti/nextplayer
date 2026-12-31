package dev.anilbeesetti.nextplayer.feature.videopicker.composables

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [36],
    application = android.app.Application::class,
)
class ManageMediaHintDialogTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun buttonsReportTheChoice() {
        val choices = mutableListOf<String>()
        composeRule.setContent {
            ManageMediaHintDialog(
                onOpenSettings = { choices += "settings" },
                onDontAskAgain = { choices += "dismiss" },
                onCancel = { choices += "cancel" },
            )
        }

        composeRule.onNodeWithText("Open Settings").performClick()
        composeRule.onNodeWithText("Don't ask again").performClick()

        composeRule.runOnIdle {
            assertEquals(
                listOf(
                    "settings",
                    "dismiss",
                ),
                choices,
            )
        }
    }
}
