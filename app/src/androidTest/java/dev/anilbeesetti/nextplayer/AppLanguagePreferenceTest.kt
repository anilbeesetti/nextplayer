package dev.anilbeesetti.nextplayer

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.core.os.LocaleListCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import dev.anilbeesetti.nextplayer.core.common.storagePermission
import dev.anilbeesetti.nextplayer.core.ui.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppLanguagePreferenceTest {
    @get:Rule(order = 0)
    val permissionRule: GrantPermissionRule = GrantPermissionRule.grant(storagePermission)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun languageUpdatesTheCurrentScreenAndCanReturnToSystemDefault() {
        val original = AppCompatDelegate.getApplicationLocales()
        try {
            composeRule.activityRule.scenario.onActivity {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
            }
            composeRule.waitForIdle()
            val context = composeRule.activity
            val language = context.getString(R.string.app_language)
            val system = context.getString(R.string.system_default)
            val systemLocale = context.resources.configuration.locales[0]
            composeRule.onNodeWithContentDescription(context.getString(R.string.settings))
                .performClick()
            composeRule.onNodeWithText(context.getString(R.string.appearance_name)).performClick()
            val setting = composeRule.onNodeWithText(language)
            setting.performClick()
            composeRule.onNode(hasSetTextAction()).performTextReplacement("Espa")
            composeRule.onNodeWithText("Español").performClick()
            composeRule.waitUntil(timeoutMillis = 10_000) {
                composeRule.activity.resources.configuration.locales[0].language == "es"
            }
            composeRule.onAllNodesWithText("Apariencia")[0].assertIsDisplayed()
            setting.assertIsDisplayed()
            assertEquals(
                "es",
                AppCompatDelegate.getApplicationLocales().toLanguageTags(),
            )

            setting.performClick()
            val localizedSystem = composeRule.activity.getString(R.string.system_default)
            // The preference's selected pill is Spanish, so only the sheet has this text.
            composeRule.onNodeWithText(localizedSystem).performClick()
            composeRule.waitUntil(timeoutMillis = 10_000) {
                composeRule.activity.resources.configuration.locales[0] == systemLocale
            }
            setting.assertIsDisplayed()
            composeRule.onNodeWithText(system).assertIsDisplayed()
            assertTrue(AppCompatDelegate.getApplicationLocales().isEmpty)
        } finally {
            composeRule.activityRule.scenario.onActivity {
                AppCompatDelegate.setApplicationLocales(original)
            }
        }
    }
}
