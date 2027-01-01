package dev.anilbeesetti.nextplayer

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import dev.anilbeesetti.nextplayer.core.common.storagePermission
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.model.BottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.model.PlayerLayoutControls
import dev.anilbeesetti.nextplayer.core.model.PlayerLayoutPresets
import dev.anilbeesetti.nextplayer.core.model.SavedPlayerLayout
import dev.anilbeesetti.nextplayer.core.model.resolvePlayerLayout
import dev.anilbeesetti.nextplayer.core.ui.R
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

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
    fun landscapeLayoutEditorCanRotateWithAnUnsavedDraft() {
        val activity = composeRule.activity
        val landscapeLayout = activity.getString(R.string.landscape_player_layout)
        val presets = listOf(
            activity.getString(R.string.player_layout_youtube),
            activity.getString(R.string.player_layout_mx),
        )
        val repository = GlobalContext.get().get<PreferencesRepository>()
        val preferences = repository.playerPreferences.value
        val cancel = composeRule.onNodeWithText(text = activity.getString(R.string.cancel))
        val undo = composeRule.onNodeWithContentDescription(
            label = activity.getString(R.string.undo),
        )
        val addShortcut = composeRule.onNodeWithContentDescription(
            label = activity.getString(R.string.add_shortcut_slot),
        )
        val grid = composeRule.onNode(
            SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex),
        )

        fun rotate(request: Int, orientation: Int) {
            composeRule.activityRule.scenario.onActivity { it.requestedOrientation = request }
            composeRule.waitUntil(timeoutMillis = 10_000) {
                composeRule.activity.resources.configuration.orientation == orientation &&
                    composeRule.activity.requestedOrientation == request
            }
        }
        rotate(
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            Configuration.ORIENTATION_PORTRAIT,
        )
        composeRule.onNodeWithContentDescription(label = activity.getString(R.string.settings))
            .performClick()
        composeRule.onNodeWithText(text = activity.getString(R.string.player_name))
            .performClick()
        composeRule.onNodeWithText(text = landscapeLayout).performClick()
        grid.assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        cancel.assertDoesNotExist()

        composeRule.onNodeWithContentDescription(label = presets.first())
            .performSemanticsAction(SemanticsActions.OnClick)
        cancel.assertIsDisplayed()
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            composeRule.activity.requestedOrientation,
        )
        addShortcut.performClick()
        undo.assertIsEnabled()

        rotate(
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
            Configuration.ORIENTATION_LANDSCAPE,
        )
        undo.assertIsDisplayed().assertIsEnabled()
        rotate(
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            Configuration.ORIENTATION_PORTRAIT,
        )
        undo.assertIsDisplayed().assertIsEnabled().performClick()
        undo.assertIsNotEnabled()
        cancel.performClick()
        grid.assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        assertEquals(
            preferences.savedPlayerLayouts,
            repository.playerPreferences.value.savedPlayerLayouts,
        )
        assertEquals(
            preferences.activePlayerLayoutIds,
            repository.playerPreferences.value.activePlayerLayoutIds,
        )

        grid.performScrollToIndex(preferences.playerLayouts.size)
        composeRule.onNodeWithContentDescription(
            label = activity.getString(R.string.new_player_layout),
        ).performClick()
        composeRule.onNodeWithText(
            text = activity.getString(R.string.player_layout_copy_from),
        ).performClick()
        presets.forEach { preset -> composeRule.onNodeWithText(text = preset).assertIsDisplayed() }
    }

    @Test
    fun portraitLayoutGridOpensPresetsAndAppliesEditsAsCopies() {
        val repository = GlobalContext.get().get<PreferencesRepository>()
        val original = repository.playerPreferences.value
        val activity = composeRule.activity
        val portrait = BottomControlsOrientation.PORTRAIT
        val landscape = BottomControlsOrientation.LANDSCAPE
        val mx = activity.getString(R.string.player_layout_mx)
        val youtube = activity.getString(R.string.player_layout_youtube)
        val copyName = activity.getString(
            R.string.player_layout_copy_name,
            1,
            mx,
        )
        val mxCard = composeRule.onNodeWithContentDescription(label = mx)
        val layoutSettings = activity.getString(R.string.settings)
        val apply = composeRule.onNodeWithText(text = activity.getString(R.string.apply))
        val grid = composeRule.onNode(
            SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex),
        )
        fun toggleSystemBars() {
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithContentDescription(label = layoutSettings)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithContentDescription(label = layoutSettings).performClick()
            composeRule.onNodeWithText(
                text = activity.getString(R.string.show_system_bars_with_controls),
            ).performClick()
            pressBack()
        }

        try {
            runBlocking {
                repository.updatePlayerPreferences {
                    it.copy(
                        activePlayerLayoutId = PlayerLayoutPresets.YouTube,
                        activePlayerLayoutIds = mapOf(landscape to PlayerLayoutPresets.YouTube),
                        builtInLayoutOptions = emptyMap(),
                        savedPlayerLayouts = emptyList(),
                        showSystemBarsWithControls = true,
                    )
                }
            }
            composeRule.onNodeWithContentDescription(label = activity.getString(R.string.settings))
                .performClick()
            composeRule.onNodeWithText(text = activity.getString(R.string.player_name))
                .performClick()
            composeRule.onNodeWithText(text = activity.getString(R.string.portrait_player_layout))
                .performClick()
            val first = composeRule.onNodeWithContentDescription(label = youtube)
                .fetchSemanticsNode().boundsInRoot
            val second = mxCard.fetchSemanticsNode().boundsInRoot
            assertEquals(
                first.top,
                second.top,
            )
            assertTrue(second.left >= first.right)

            mxCard.performTouchInput { click() }
            apply.performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                repository.playerPreferences.value.resolvePlayerLayout(portrait).id ==
                    PlayerLayoutPresets.Mx
            }
            assertTrue(repository.playerPreferences.value.savedPlayerLayouts.isEmpty())

            mxCard.performSemanticsAction(SemanticsActions.OnClick)
            toggleSystemBars()
            apply.performClick()
            composeRule.onNode(hasText(copyName) and hasSetTextAction()).assertIsDisplayed()
            composeRule.onNodeWithText(text = activity.getString(R.string.save)).performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                repository.playerPreferences.value.resolvePlayerLayout(portrait).name == copyName
            }
            val preferences = repository.playerPreferences.value
            val copy = preferences.savedPlayerLayouts.single()
            assertEquals(
                PlayerLayoutPresets.Mx,
                copy.basePresetId,
            )
            assertEquals(
                false,
                copy.controls.options?.showSystemBarsWithControls,
            )
            assertEquals(
                PlayerLayoutPresets.YouTube,
                preferences.resolvePlayerLayout(landscape).id,
            )
            assertTrue(preferences.builtInLayoutOptions.isEmpty())
            composeRule.onNodeWithContentDescription(label = copyName)
                .assertIsDisplayed().performSemanticsAction(SemanticsActions.OnClick)
            toggleSystemBars()
            apply.performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                repository.playerPreferences.value.savedPlayerLayouts.singleOrNull()
                    ?.controls?.options?.showSystemBarsWithControls == true
            }
            assertEquals(
                copy.id,
                repository.playerPreferences.value.resolvePlayerLayout(portrait).id,
            )

            grid.performScrollToIndex(preferences.playerLayouts.size)
            composeRule.onNodeWithContentDescription(
                label = activity.getString(R.string.new_player_layout),
            ).performClick()
            composeRule.onNodeWithText(
                text = activity.getString(R.string.player_layout_copy_from),
            ).performClick()
            composeRule.onNodeWithText(text = youtube).assertIsDisplayed()
            composeRule.onNodeWithText(text = mx).assertIsDisplayed()
        } finally {
            runBlocking { repository.updatePlayerPreferences { original } }
        }
    }

    @Test
    fun deletingACustomLayoutRequiresConfirmationAndRestoresTheDefault() {
        val repository = GlobalContext.get().get<PreferencesRepository>()
        val original = repository.playerPreferences.value
        val layout = SavedPlayerLayout(
            id = "delete-layout-test",
            name = "Delete layout test",
            controls = PlayerLayoutControls(),
        )
        val activity = composeRule.activity
        val deleteLayout = activity.getString(R.string.delete_player_layout)
        val delete = activity.getString(R.string.delete)
        val cancel = activity.getString(R.string.cancel)
        val settings = activity.getString(R.string.settings)
        val youTubeStyle = activity.getString(R.string.player_layout_youtube)
        val layoutCard = composeRule.onNodeWithContentDescription(label = layout.name)
        val youTubeCard = composeRule.onNodeWithContentDescription(label = youTubeStyle)
        try {
            runBlocking {
                repository.updatePlayerPreferences {
                    it.copy(
                        activePlayerLayoutId = layout.id,
                        activePlayerLayoutIds = emptyMap(),
                        savedPlayerLayouts = listOf(layout),
                    )
                }
            }
            composeRule.onNodeWithContentDescription(label = activity.getString(R.string.settings))
                .performClick()
            composeRule.onNodeWithText(
                text = activity.getString(R.string.player_name),
            ).performClick()
            composeRule.onNodeWithText(text = activity.getString(R.string.portrait_player_layout))
                .performClick()
            val grid = composeRule.onNode(
                SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex),
            )
            grid.performScrollToIndex(
                repository.playerPreferences.value.playerLayouts.indexOfFirst {
                    it.id == layout.id
                },
            )
            layoutCard.assertIsDisplayed()
            layoutCard.performTouchInput { longClick() }
            composeRule.onNodeWithText(text = deleteLayout).assertIsDisplayed()
            composeRule.onNodeWithText(text = settings).assertDoesNotExist()
            pressBack()

            layoutCard.performSemanticsAction(SemanticsActions.OnLongClick)
            composeRule.onNodeWithText(text = deleteLayout).performClick()
            composeRule.onNodeWithText(text = cancel).performClick()
            layoutCard.assertIsDisplayed()

            layoutCard.performSemanticsAction(SemanticsActions.OnLongClick)
            composeRule.onNodeWithText(text = deleteLayout).performClick()
            composeRule.onNodeWithText(text = delete).performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                repository.playerPreferences.value.activePlayerLayout.id ==
                    PlayerLayoutPresets.YouTube
            }
            layoutCard.assertDoesNotExist()
            grid.performScrollToIndex(0)
            youTubeCard.assertIsDisplayed()
            youTubeCard.performSemanticsAction(SemanticsActions.OnLongClick)
            composeRule.onNodeWithText(text = deleteLayout).assertDoesNotExist()
        } finally {
            runBlocking { repository.updatePlayerPreferences { original } }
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
