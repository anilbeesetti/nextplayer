package dev.anilbeesetti.nextplayer

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import dev.anilbeesetti.nextplayer.core.common.storagePermission
import dev.anilbeesetti.nextplayer.core.ui.R
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityNavigationTest {
    @get:Rule(order = 0)
    val permissionRule: GrantPermissionRule = GrantPermissionRule.grant(storagePermission)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun settingsOpensAfterActivityRecreation() {
        recreateHome()
        val settings = composeRule.activity.getString(R.string.settings)

        composeRule.onNodeWithContentDescription(label = settings).performClick()

        composeRule.onNodeWithText(text = settings).assertIsDisplayed()
    }

    @Test
    fun layoutCarouselRotatesAndTheEditorLocksOnlyWhileOpen() {
        val activity = composeRule.activity
        val settings = activity.getString(R.string.settings)
        val player = activity.getString(R.string.player_name)
        val customizeControls = activity.getString(R.string.customize_controls)
        val copyLayout = activity.getString(R.string.copy_player_layout_action)
        val copyAndCustomize = activity.getString(R.string.copy_and_customize_player_layout)
        val layoutName = activity.getString(R.string.player_layout_name)
        composeRule.onNodeWithContentDescription(label = settings).performClick()
        composeRule.onNodeWithText(text = player).performClick()
        composeRule.onNodeWithText(text = customizeControls).performClick()
        composeRule.onNodeWithContentDescription(
            label = activity.getString(R.string.layout_settings),
        ).performClick()
        composeRule.onNodeWithText(
            text = activity.getString(R.string.copy_player_layout_settings_hint),
        ).assertIsDisplayed()
        composeRule.onNode(hasText(copyLayout) and hasAnyAncestor(isDialog())).performClick()
        composeRule.onNode(hasText(layoutName) and hasSetTextAction())
            .performTextReplacement("Rotation test copy")

        composeRule.activityRule.scenario.onActivity {
            assertEquals(
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
                it.requestedOrientation,
            )
            it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.activity.resources.configuration.orientation ==
                Configuration.ORIENTATION_LANDSCAPE
        }
        composeRule.onNodeWithText(text = "Rotation test copy").assertIsDisplayed()
        composeRule.onNodeWithText(text = copyAndCustomize)
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.activity.requestedOrientation ==
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }

        pressBack()
        composeRule.onNodeWithText(text = copyLayout).assertIsDisplayed()
        composeRule.activityRule.scenario.onActivity {
            assertEquals(
                ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
                it.requestedOrientation,
            )
        }
    }

    @Test
    fun quickSettingsOpensFromTheVideoListActions() {
        val activity = composeRule.activity
        val shuffle = activity.getString(R.string.playlist_shuffle)
        val quickSettings = activity.getString(R.string.quick_settings)

        composeRule.onNodeWithText(text = shuffle).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(label = quickSettings).performClick()

        composeRule.onNodeWithText(text = quickSettings).assertIsDisplayed()
    }

    @Test
    fun settingsOpensFromMoreTopBar() {
        val activity = composeRule.activity
        val more = activity.getString(R.string.more)
        val settings = activity.getString(R.string.settings)

        composeRule.onNodeWithText(text = more).performClick()
        composeRule.onNodeWithContentDescription(label = settings).performClick()

        composeRule.onNodeWithText(text = settings).assertIsDisplayed()
    }

    @Test
    fun darkThemeCanBeChangedFromAppearance() {
        val activity = composeRule.activity
        val settings = activity.getString(R.string.settings)
        val appearance = activity.getString(R.string.appearance_name)
        val description = activity.getString(R.string.dark_theme_description)
        val choices = listOf(
            R.string.on,
            R.string.off,
            R.string.system,
        ).map { activity.getString(it) }
        composeRule.onNodeWithContentDescription(label = settings).performClick()
        composeRule.onNodeWithText(text = appearance).performClick()
        composeRule.onNodeWithText(text = description).assertIsDisplayed()

        fun isThemeSelected(choice: String): Boolean = composeRule
            .onAllNodes(hasText(choice) and isSelected())
            .fetchSemanticsNodes().size == 1

        fun selectTheme(choice: String) {
            composeRule.onNodeWithText(text = choice).performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) { isThemeSelected(choice) }
        }

        val originalChoice = choices.single(::isThemeSelected)
        try {
            choices.forEach(::selectTheme)
        } finally {
            selectTheme(originalChoice)
        }
    }

    @Test
    fun vaultOpensAfterActivityRecreation() {
        recreateHome()
        val more = composeRule.activity.getString(R.string.more)
        val vault = composeRule.activity.getString(R.string.vault)
        val enterPin = composeRule.activity.getString(R.string.enter_vault_pin)
        val setPin = composeRule.activity.getString(R.string.set_vault_pin)

        composeRule.onNodeWithText(text = more).performClick()
        composeRule.onNodeWithText(text = vault).performClick()

        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText(text = enterPin).fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onAllNodesWithText(text = setPin).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun preferredAudioLanguageSheetFiltersAndSavesSelection() {
        val activity = composeRule.activity
        val preference = activity.getString(R.string.preferred_audio_lang)
        val language = Locale.forLanguageTag("af").displayLanguage

        composeRule.onNodeWithContentDescription(label = activity.getString(R.string.settings))
            .performClick()
        composeRule.onNodeWithText(text = activity.getString(R.string.audio)).performClick()
        composeRule.onNodeWithText(text = preference).performClick()
        composeRule.onNodeWithText(text = activity.getString(R.string.cancel)).assertDoesNotExist()
        val sheetTitle = activity.getString(R.string.preferred_language)
        composeRule.onNodeWithText(text = sheetTitle).assertIsDisplayed()
        val searchLabel = activity.getString(R.string.search_languages)
        val search = composeRule.onNode(hasText(searchLabel) and hasSetTextAction())
        search.performTextReplacement("zzzz")
        composeRule.onNodeWithText(text = activity.getString(R.string.no_results_found))
            .assertIsDisplayed()
        val clearSearch = activity.getString(R.string.clear_search)
        composeRule.onNodeWithContentDescription(label = clearSearch).performClick()
        composeRule.onNodeWithText(text = activity.getString(R.string.none)).assertIsDisplayed()
        search.performTextReplacement(" ${language.uppercase()} ")
        composeRule.onNodeWithText(text = activity.getString(R.string.none)).assertDoesNotExist()
        composeRule.mainClock.autoAdvance = false
        try {
            composeRule.onNode(hasText(language) and !hasText(preference))
                .performSemanticsAction(SemanticsActions.OnClick)
            composeRule.mainClock.advanceTimeBy(64)
            search.assertExists()
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
        search.assertDoesNotExist()

        composeRule.onNodeWithText(text = preference).performClick()
        composeRule.onNode(hasText(language) and isSelected()).assertIsDisplayed()
        pressBack()

        composeRule.onNode(hasText(preference) and hasText(language)).assertIsDisplayed()
    }

    @Test
    fun subtitleEncodingSheetFiltersOptions() {
        val activity = composeRule.activity
        val preference = activity.getString(R.string.subtitle_text_encoding)
        val searchLabel = activity.getString(R.string.search_encodings)

        composeRule.onNodeWithContentDescription(label = activity.getString(R.string.settings))
            .performClick()
        composeRule.onNodeWithText(text = activity.getString(R.string.subtitle)).performClick()
        composeRule.onNodeWithText(text = preference).performClick()

        val heading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)
        composeRule.onNode(hasText(preference) and heading).assertIsDisplayed()
        composeRule.onNode(hasText(searchLabel) and hasSetTextAction())
            .performTextReplacement("utf-8")
        composeRule.onNodeWithText(text = "Unicode (UTF-8)").assertIsDisplayed()
        composeRule.onNode(hasText("Auto detect") and !hasText(preference)).assertDoesNotExist()
    }

    private fun recreateHome() {
        val settings = composeRule.activity.getString(R.string.settings)
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithContentDescription(
                label = settings,
            ).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.activityRule.scenario.recreate()
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithContentDescription(
                label = settings,
            ).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
