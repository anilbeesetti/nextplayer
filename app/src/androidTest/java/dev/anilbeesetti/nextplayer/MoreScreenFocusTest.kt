package dev.anilbeesetti.nextplayer

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.media.services.MediaOperationsService
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.more.screens.more.MoreScreen
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MoreScreenFocusTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun enterDpadMode() {
        assumeTrue(composeRule.activity.isTelevision)
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_DOWN)
    }

    @Test
    fun enteringMoreFocusesVault() {
        showMore()
        composeRule.onNodeWithText(text = "Vault").assertIsFocused()
    }

    @Test
    fun downVisitsEachShortcutInOrder() {
        showMore()
        if (MediaOperationsService.supportsTrash()) {
            press(Key.DirectionDown)
            composeRule.onNodeWithText(text = "Trash").assertIsFocused()
        }
        press(Key.DirectionDown)
        composeRule.onNodeWithText(text = "Liked").assertIsFocused()
        press(Key.DirectionDown)
        composeRule.onNodeWithText(text = "History").assertIsFocused()
        press(Key.DirectionUp)
        composeRule.onNodeWithText(text = "Liked").assertIsFocused()
    }

    private fun showMore() {
        composeRule.setContent {
            NextPlayerTheme {
                MoreScreen(
                    onHistoryClick = {},
                    onSettingsClick = {},
                    onTrashClick = {},
                    onVaultClick = {},
                    onLikedClick = {},
                )
            }
        }
    }

    private fun press(key: Key) {
        composeRule.onRoot().performKeyInput { pressKey(key = key) }
    }
}
