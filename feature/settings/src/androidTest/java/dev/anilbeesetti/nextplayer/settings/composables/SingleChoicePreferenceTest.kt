package dev.anilbeesetti.nextplayer.settings.composables

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SingleChoicePreferenceTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun selectingAnOptionClosesTheSheetAndUpdatesTheRow() {
        val selected = mutableStateOf("Wavy")
        composeRule.setContent {
            NextPlayerTheme {
                SingleChoicePreference(
                    title = "Seek bar style",
                    description = "Choose how the seek bar looks",
                    icon = NextIcons.GraphicEq,
                    options = listOf(
                        "Wavy",
                        "Flat",
                        "Classic",
                        "Thick",
                    ),
                    selectedOption = selected.value,
                    label = { it },
                    onSelect = { selected.value = it },
                )
            }
        }

        val preference = composeRule.onNodeWithText("Seek bar style")
        val sheetPane = SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle)
        val sheet = composeRule.onNode(sheetPane)
        fun option(label: String) = composeRule.onNode(hasText(label) and hasAnyAncestor(sheetPane))

        composeRule.onNodeWithText("Wavy").assertExists()
        composeRule.onNodeWithText("Thick").assertDoesNotExist()
        preference.performClick()
        option("Wavy").assertIsSelected()
        pressBack()
        sheet.assertDoesNotExist()
        composeRule.onNodeWithText("Wavy").assertExists()

        preference.performClick()
        option("Thick").performClick()
        sheet.assertDoesNotExist()
        composeRule.onNodeWithText("Thick").assertExists()

        preference.performClick()
        option("Thick").assertIsSelected()
    }
}
