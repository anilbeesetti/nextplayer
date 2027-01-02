package dev.anilbeesetti.nextplayer

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.requestFocus
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.navigation.rememberTopLevelNavState
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationLayoutFocusTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun dpadCanMoveBetweenContentAndNavigationRail() {
        showScreen()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_DOWN)
        composeRule.onNodeWithText(text = "Second item").requestFocus()
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_LEFT)
        composeRule.onNode(
            matcher =
                isFocused() and SemanticsMatcher.expectValue(
                    SemanticsProperties.Role,
                    Role.Tab,
                ),
        ).assertExists()

        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_RIGHT)
        composeRule.onNodeWithText(text = "Settings").assertIsFocused()
    }

    private fun showScreen() {
        assumeTrue(composeRule.activity.isTelevision)
        composeRule.setContent {
            NextPlayerTheme {
                NavigationLayout(
                    state = rememberTopLevelNavState(),
                ) {
                    Column(
                        Modifier.fillMaxSize().padding(
                            start = it.calculateStartPadding(LocalLayoutDirection.current),
                        ),
                    ) {
                        Button(onClick = {}) { Text(text = "Settings") }
                        Box(Modifier.fillMaxSize()) {
                            Column(Modifier.fillMaxSize().focusRestorer().focusGroup()) {
                                Button(onClick = {}) { Text(text = "First item") }
                                Button(onClick = {}) { Text(text = "Second item") }
                            }
                        }
                    }
                }
            }
        }
    }
}
