package dev.anilbeesetti.nextplayer

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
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
    fun layoutCarouselRotatesAndTheEditorLocksOnlyWhileOpen() {
        val activity = composeRule.activity
        val settings = activity.getString(R.string.settings)
        val player = activity.getString(R.string.player_name)
        val customizeControls = activity.getString(R.string.landscape_player_layout)
        val layoutSettings = activity.getString(R.string.layout_settings)
        val newLayout = activity.getString(R.string.new_player_layout)
        val copyFrom = activity.getString(R.string.player_layout_copy_from)
        val youTubeStyle = activity.getString(R.string.player_layout_youtube)
        val customizeLayout = activity.getString(R.string.customize_layout)
        val layoutName = activity.getString(R.string.player_layout_name)
        composeRule.onNodeWithContentDescription(label = settings).performClick()
        composeRule.onNodeWithText(text = player).performClick()
        composeRule.onNodeWithText(text = customizeControls).performClick()
        composeRule.onNodeWithContentDescription(label = layoutSettings).assertDoesNotExist()
        val repository = GlobalContext.get().get<PreferencesRepository>()
        val layouts = repository.playerPreferences.value.playerLayouts
        val carousel = composeRule.onNode(
            SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex),
        )
        val initialScrollAxis = if (activity.resources.configuration.orientation ==
            Configuration.ORIENTATION_PORTRAIT
        ) {
            SemanticsProperties.VerticalScrollAxisRange
        } else {
            SemanticsProperties.HorizontalScrollAxisRange
        }
        carousel.assert(SemanticsMatcher.keyIsDefined(initialScrollAxis))
        val layoutCount = layouts.size
        carousel.performScrollToIndex(layouts.indexOfFirst { it.id == PlayerLayoutPresets.YouTube })
        val youTubeCard = composeRule.onNodeWithContentDescription(label = youTubeStyle)
        youTubeCard.performClick()
        composeRule.onNodeWithText(text = settings).performClick()
        composeRule.onNodeWithText(
            text = activity.getString(R.string.material_you_controls),
        ).assertIsDisplayed()
        composeRule.onNodeWithText(text = activity.getString(R.string.done)).assertDoesNotExist()
        pressBack()

        youTubeCard.performClick()
        composeRule.onNodeWithText(text = settings).assertIsDisplayed()
        composeRule.onNodeWithText(text = customizeLayout).assertDoesNotExist()
        composeRule.onNodeWithText(
            text = activity.getString(R.string.copy_player_layout_action),
        ).performClick()
        composeRule.onNodeWithText(text = copyFrom).assertIsDisplayed()
        composeRule.onNode(hasText(youTubeStyle) and hasAnyAncestor(isDialog()))
            .assertIsDisplayed()
        composeRule.onNodeWithText(text = activity.getString(R.string.cancel)).performClick()

        carousel.performScrollToIndex(layoutCount)
        composeRule.onNodeWithText(text = activity.getString(R.string.create)).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(label = layoutSettings).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(label = newLayout).performClick()
        composeRule.onNodeWithText(text = activity.getString(R.string.player_layout_blank))
            .assertIsDisplayed()
        composeRule.onNode(hasText(layoutName) and hasSetTextAction())
            .performTextReplacement("Rotation test copy")
        composeRule.onNodeWithText(text = copyFrom).performClick()
        composeRule.onNodeWithText(text = youTubeStyle).performClick()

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
        composeRule.onNodeWithText(text = youTubeStyle).assertIsDisplayed()
        composeRule.onNodeWithText(text = customizeLayout)
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.activity.requestedOrientation ==
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        val title = composeRule.onNodeWithText(text = activity.getString(R.string.media_name))
            .fetchSemanticsNode().boundsInRoot
        val toolbarHandle = composeRule.onNodeWithContentDescription(
            label = activity.getString(R.string.move_editor_toolbar),
        ).fetchSemanticsNode().boundsInRoot
        assertTrue(toolbarHandle.left > title.right)
        assertTrue(toolbarHandle.center.y in title.top..title.bottom)

        pressBack()
        carousel.assert(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange),
        )
        composeRule.onNodeWithText(text = newLayout).assertIsDisplayed()
        assertEquals(
            layoutCount,
            repository.playerPreferences.value.playerLayouts.size,
        )
        composeRule.onNodeWithText(text = activity.getString(R.string.create)).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(label = newLayout).performClick()
        composeRule.onNode(hasText(layoutName) and hasSetTextAction()).assertIsDisplayed()
        composeRule.onNodeWithText(text = activity.getString(R.string.cancel)).performClick()
        composeRule.activityRule.scenario.onActivity {
            assertEquals(
                ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
                it.requestedOrientation,
            )
        }
    }

    @Test
    fun portraitLayoutCarouselSelectsImmediatelyAndReturnsAfterRotation() {
        val repository = GlobalContext.get().get<PreferencesRepository>()
        val original = repository.playerPreferences.value
        val activity = composeRule.activity
        val customizeControls = composeRule.onNodeWithText(
            text = activity.getString(R.string.portrait_player_layout),
        )
        val playerSettings = activity.getString(R.string.player_name)
        val back = composeRule.onNodeWithContentDescription(
            label = activity.getString(R.string.navigate_up),
        )

        try {
            runBlocking {
                repository.updatePlayerPreferences {
                    it.copy(
                        activePlayerLayoutId = PlayerLayoutPresets.YouTube,
                        activePlayerLayoutIds = emptyMap(),
                    )
                }
            }
            composeRule.onNodeWithContentDescription(label = activity.getString(R.string.settings))
                .performClick()
            composeRule.onNodeWithText(text = playerSettings).performClick()
            composeRule.onNodeWithText(text = activity.getString(R.string.landscape_player_layout))
                .assertIsDisplayed()
            customizeControls.performClick()
            back.assertIsDisplayed()
            composeRule.onNodeWithContentDescription(
                label = activity.getString(R.string.player_layout_youtube),
            ).assert(isSelected())
            composeRule.activityRule.scenario.onActivity {
                it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            }
            composeRule.waitUntil(timeoutMillis = 10_000) {
                composeRule.activity.resources.configuration.orientation ==
                    Configuration.ORIENTATION_LANDSCAPE
            }
            back.performTouchInput { click() }
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText(text = playerSettings)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            customizeControls.assertIsDisplayed()

            customizeControls.performClick()
            back.assertIsDisplayed()
            composeRule.activityRule.scenario.onActivity {
                it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
            composeRule.waitUntil(timeoutMillis = 10_000) {
                composeRule.activity.resources.configuration.orientation ==
                    Configuration.ORIENTATION_PORTRAIT
            }
            val mxIndex = repository.playerPreferences.value.playerLayouts.indexOfFirst {
                it.id == PlayerLayoutPresets.Mx
            }
            composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex))
                .performScrollToIndex(mxIndex)
            composeRule.onNodeWithText(text = activity.getString(R.string.apply))
                .assertDoesNotExist()
            val mxCard = composeRule.onNodeWithContentDescription(
                label = activity.getString(R.string.player_layout_mx),
            )
            mxCard.performClick()
            mxCard.assert(isSelected())
            composeRule.waitUntil(timeoutMillis = 5_000) {
                repository.playerPreferences.value.resolvePlayerLayout(
                    BottomControlsOrientation.PORTRAIT,
                ).id == PlayerLayoutPresets.Mx
            }
            assertEquals(
                PlayerLayoutPresets.YouTube,
                repository.playerPreferences.value.resolvePlayerLayout(
                    BottomControlsOrientation.LANDSCAPE,
                ).id,
            )
            back.performTouchInput { click() }
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText(text = playerSettings)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            customizeControls.assertIsDisplayed()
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
        val layoutOptions = composeRule.onNodeWithContentDescription(
            label = activity.getString(
                R.string.player_layout_options,
                layout.name,
            ),
        )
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
            composeRule.onNodeWithText(text = layout.name).assertIsDisplayed()
            layoutOptions.performClick()
            composeRule.onNodeWithText(text = activity.getString(R.string.customize_layout))
                .assertIsDisplayed()
            composeRule.onNodeWithText(text = settings).performClick()
            composeRule.onNodeWithText(text = deleteLayout).assertDoesNotExist()
            pressBack()

            layoutOptions.performClick()
            composeRule.onNodeWithText(text = deleteLayout).performClick()
            composeRule.onNodeWithText(text = cancel).performClick()
            composeRule.onNodeWithText(text = layout.name).assertIsDisplayed()

            layoutOptions.performClick()
            composeRule.onNodeWithText(text = deleteLayout).performClick()
            composeRule.onNodeWithText(text = delete).performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                repository.playerPreferences.value.activePlayerLayout.id ==
                    PlayerLayoutPresets.YouTube
            }
            composeRule.onNodeWithText(text = layout.name).assertDoesNotExist()
            composeRule.onNodeWithText(text = youTubeStyle).assertIsDisplayed()
            composeRule.onNodeWithContentDescription(
                label = activity.getString(
                    R.string.player_layout_options,
                    youTubeStyle,
                ),
            ).performClick()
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
