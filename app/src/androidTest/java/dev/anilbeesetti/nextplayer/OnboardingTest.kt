package dev.anilbeesetti.nextplayer

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.BottomBarStyle
import dev.anilbeesetti.nextplayer.core.model.MediaLayoutMode
import dev.anilbeesetti.nextplayer.core.model.ThemeConfig
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.onboarding.OnboardingContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OnboardingTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun skipVideoAccessAndCustomizeBeforeFinishing() {
        var preferences by mutableStateOf(ApplicationPreferences())
        var completed = false
        composeRule.setContent {
            NextPlayerTheme {
                OnboardingContent(
                    preferences = preferences,
                    hasVideoAccess = false,
                    needsPermissionSettings = false,
                    onRequestVideoAccess = {
                        error("Video access should only be requested explicitly")
                    },
                    onPreferencesChange = { preferences = it(preferences) },
                    onFinish = { completed = true },
                )
            }
        }

        composeRule.onNodeWithText("Welcome to Next Player").assertIsDisplayed()
        composeRule.onNodeWithText("Continue").performClick()
        composeRule.onNodeWithText("Find your videos").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Navigate up").performClick()
        composeRule.onNodeWithText("Welcome to Next Player").assertIsDisplayed()
        composeRule.onNodeWithText("Continue").performClick()
        composeRule.onNodeWithText("Skip for now").performClick()
        composeRule.onNodeWithText("Make it yours").assertIsDisplayed()
        composeRule.onNodeWithText("Dark").performScrollTo().performClick()
        composeRule.onNodeWithText("Grid").performScrollTo().performClick()
        composeRule.onNodeWithText("Docked").performScrollTo().performClick()
        composeRule.onNodeWithText("Start watching").performClick()

        composeRule.runOnIdle {
            assertEquals(
                ThemeConfig.ON,
                preferences.themeConfig,
            )
            assertEquals(
                MediaLayoutMode.GRID,
                preferences.mediaLayoutMode,
            )
            assertEquals(
                BottomBarStyle.MATERIAL,
                preferences.bottomBarStyle,
            )
            assertTrue(completed)
        }
    }

    @Test
    fun grantingVideoAccessRevealsContinue() {
        var granted by mutableStateOf(false)
        composeRule.setContent {
            NextPlayerTheme {
                OnboardingContent(
                    preferences = ApplicationPreferences(),
                    hasVideoAccess = granted,
                    needsPermissionSettings = false,
                    onRequestVideoAccess = { granted = true },
                    onPreferencesChange = {},
                    onFinish = {},
                )
            }
        }

        composeRule.onNodeWithText("Continue").performClick()
        composeRule.onNodeWithText("Allow video access").performClick()
        composeRule.onNodeWithText("Video access is on").assertIsDisplayed()
        composeRule.onNodeWithText("Continue").performClick()
        composeRule.onNodeWithText("Make it yours").assertIsDisplayed()
    }
}
