package dev.anilbeesetti.nextplayer

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.anilbeesetti.nextplayer.core.ui.components.NextEmptyState
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EmptyStateTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun descriptionCanBeScrolledIntoShortListViewport() {
        val description = "Videos you move to Trash will appear here."
        composeRule.setContent {
            NextPlayerTheme {
                LazyColumn(modifier = Modifier.height(88.dp)) {
                    item {
                        NextEmptyState(
                            icon = NextIcons.Delete,
                            title = "Trash is empty",
                            description = description,
                            modifier = Modifier.fillParentMaxHeight(),
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithText(description).performScrollTo().assertIsDisplayed()
    }
}
