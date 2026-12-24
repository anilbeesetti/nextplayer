package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.ui.preview.rememberPreviewPlayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h915dp-port")
class MoreOptionsViewTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun infoReplacesTheButtonsAndBackReturnsToThem() {
        var showingInfo by mutableStateOf(false)
        var inlineActionCount by mutableIntStateOf(0)
        composeRule.setContent {
            NextPlayerTheme {
                val inputModeManager = LocalInputModeManager.current
                LaunchedEffect(Unit) { inputModeManager.requestInputMode(InputMode.Keyboard) }
                Box(modifier = Modifier.fillMaxSize()) {
                    MoreOptionsView(
                        show = true,
                        inlineActionCount = inlineActionCount,
                        player = rememberPreviewPlayer(),
                        showingInfo = showingInfo,
                        onOptionClick = {},
                        onShare = {},
                        onRename = null,
                        onInfo = { showingInfo = true },
                        onDismissInfo = { showingInfo = false },
                    )
                }
            }
        }

        val info = composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(R.string.info),
        )
        val infoSemantics = info.fetchSemanticsNode().config
        assertTrue(SemanticsActions.OnLongClick !in infoSemantics)
        assertTrue(SemanticsActions.CustomActions !in infoSemantics)
        composeRule.onNodeWithText("Shortcuts").assertDoesNotExist()
        val overview = composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.playback_stats_overview),
        )
        val menuTitle = composeRule.onNodeWithText(composeRule.activity.getString(R.string.more))
        val startX = menuTitle.fetchSemanticsNode().positionInRoot.x

        composeRule.mainClock.autoAdvance = false
        info.performClick()
        composeRule.mainClock.advanceTimeBy(96)
        assertTrue(menuTitle.fetchSemanticsNode().positionInRoot.x < startX)
        composeRule.mainClock.autoAdvance = true

        overview.assertExists()
        info.assertDoesNotExist()
        composeRule.onAllNodes(isDialog()).assertCountEquals(0)

        composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(R.string.navigate_up),
        ).assertIsFocused().performClick()
        info.assertExists()
        overview.assertDoesNotExist()
        composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(R.string.audio_track),
        ).assertIsFocused()

        composeRule.runOnIdle { inlineActionCount = 3 }
        composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(R.string.now_playing),
        ).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(R.string.share),
        ).assertIsFocused()
    }

    @Test
    @Config(qualifiers = "w600dp-h1200dp-port")
    fun moreActionsFitFourOnPhonesAndMoreAtWiderWidths() {
        var width by mutableStateOf(360.dp)
        val actions = List(6) { index ->
            val name = "Action $index"
            PlayerMenuAction(
                name,
                R.string.info,
            ) { Text(name) }
        }
        composeRule.setContent {
            NextPlayerTheme {
                Box(Modifier.requiredWidth(width).fillMaxHeight()) {
                    MoreOptionsView(
                        show = true,
                        player = rememberPreviewPlayer(),
                        showingInfo = false,
                        onOptionClick = {},
                        onDismissInfo = {},
                        menuActions = actions,
                    )
                }
            }
        }
        fun rowY(index: Int) =
            composeRule.onNodeWithText("Action $index").fetchSemanticsNode().boundsInRoot.top

        assertEquals(
            rowY(0),
            rowY(3),
            1f,
        )
        assertTrue(rowY(4) > rowY(0))
        composeRule.runOnIdle { width = 540.dp }
        assertEquals(
            rowY(0),
            rowY(5),
            1f,
        )
    }

    @Test
    fun hdrSwitchStaysVisibleAndDisablesInputDuringReconfiguration() {
        var canToggleHdr by mutableStateOf(false)
        var enabled by mutableStateOf(true)
        var switching by mutableStateOf(false)
        composeRule.setContent {
            NextPlayerTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    MoreOptionsView(
                        show = true,
                        inlineActionCount = 0,
                        player = rememberPreviewPlayer(),
                        showingInfo = false,
                        onOptionClick = {},
                        onShare = {},
                        onRename = {},
                        onInfo = {},
                        onDismissInfo = {},
                        hdrEnabled = enabled,
                        hdrSwitchInProgress = switching,
                        onHdrEnabledChange = if (canToggleHdr) {
                            { checked ->
                                enabled = checked
                                switching = true
                            }
                        } else {
                            null
                        },
                    )
                }
            }
        }
        val toggle = composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.hdr_playback),
        )

        toggle.assertDoesNotExist()
        composeRule.runOnIdle { canToggleHdr = true }
        toggle.assertIsDisplayed().assertIsEnabled().assertIsOn()

        val info = composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(R.string.info),
        )
        val infoNode = info.fetchSemanticsNode()
        val infoBottom = infoNode.positionInRoot.y + infoNode.size.height
        assertTrue(toggle.fetchSemanticsNode().positionInRoot.y >= infoBottom)

        toggle.performClick()
        toggle.assertIsDisplayed().assertIsNotEnabled().assertIsOff()
        composeRule.runOnIdle { switching = false }
        toggle.assertIsDisplayed().assertIsEnabled().assertIsOff()
    }

    @Test
    fun conversionSwitchAppearsForEligibleVideoAndCanBeTurnedOnAndOff() {
        var conversion by mutableStateOf<Boolean?>(null)
        var switching by mutableStateOf(false)
        composeRule.setContent {
            NextPlayerTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    MoreOptionsView(
                        show = true,
                        inlineActionCount = 3,
                        player = rememberPreviewPlayer(),
                        showingInfo = false,
                        onOptionClick = {},
                        onShare = {},
                        onRename = {},
                        onInfo = {},
                        onDismissInfo = {},
                        hdrEnabled = true,
                        hdrSwitchInProgress = switching,
                        onHdrEnabledChange = {},
                        dolbyVisionConversion = conversion,
                        onDolbyVisionConversionChange = {
                            conversion = it
                            switching = true
                        },
                    )
                }
            }
        }

        val toggle = composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.dolby_vision_to_hdr10_plus),
        )
        toggle.assertDoesNotExist()
        composeRule.runOnIdle { conversion = false }
        val hdrToggle = composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.hdr_playback),
        )
        toggle.assertIsDisplayed().assertIsOff().performClick()
        toggle.assertIsDisplayed().assertIsOn().assertIsNotEnabled()
        hdrToggle.assertIsDisplayed().assertIsOn().assertIsNotEnabled()
        composeRule.runOnIdle { switching = false }
        hdrToggle.assertIsDisplayed().assertIsEnabled()
        toggle.assertIsEnabled().performClick()
        toggle.assertIsOff().assertIsNotEnabled()
        composeRule.runOnIdle { conversion = null }
        toggle.assertDoesNotExist()
    }
}
