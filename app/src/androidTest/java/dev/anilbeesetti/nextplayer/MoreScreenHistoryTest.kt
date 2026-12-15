package dev.anilbeesetti.nextplayer

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.anilbeesetti.nextplayer.core.media.services.MediaOperationsService
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.more.screens.more.MoreScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MoreScreenHistoryTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun fullWidthShortcutsStackVerticallyAndHistoryOpens() {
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

        val shortcutLabels = buildList {
            add(R.string.vault)
            if (MediaOperationsService.supportsTrash()) add(R.string.trash)
            add(R.string.liked)
            add(R.string.history)
        }
        val rootBounds = composeRule.onRoot().getUnclippedBoundsInRoot()
        val shortcutBounds = shortcutLabels.map { label ->
            composeRule.onNodeWithText(text = composeRule.activity.getString(label))
                .getUnclippedBoundsInRoot()
        }
        shortcutBounds.forEach { bounds ->
            assertEquals(
                (rootBounds.left + 12.dp).value,
                bounds.left.value,
                1f,
            )
            assertEquals(
                (rootBounds.right - 12.dp).value,
                bounds.right.value,
                1f,
            )
        }
        shortcutBounds.zipWithNext().forEach { (above, below) ->
            assertTrue(above.bottom < below.top)
        }

        composeRule.onNodeWithText(text = "No watch history").assertDoesNotExist()
        composeRule.onNodeWithText(text = composeRule.activity.getString(R.string.history))
            .performClick()
        composeRule.runOnIdle {
            assertEquals(
                1,
                clicks,
            )
        }
    }
}
