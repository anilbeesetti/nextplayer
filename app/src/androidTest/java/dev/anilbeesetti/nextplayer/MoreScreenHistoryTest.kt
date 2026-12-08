package dev.anilbeesetti.nextplayer

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.more.screens.more.MoreScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MoreScreenHistoryTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun historyShortcutOpensHistory() {
        var clicks = 0
        composeRule.setContent {
            NextPlayerTheme {
                MoreScreen(
                    onHistoryClick = { clicks++ },
                    onSettingsClick = {},
                    onTrashClick = {},
                    onVaultClick = {},
                    onLikedClick = {},
                )
            }
        }

        composeRule.onNodeWithText(text = "No watch history").assertDoesNotExist()
        composeRule.onNodeWithText(text = "History").performClick()
        composeRule.runOnIdle {
            assertEquals(
                1,
                clicks,
            )
        }
    }
}
