package dev.anilbeesetti.nextplayer

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import androidx.window.core.layout.WindowSizeClass
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.common.storagePermission
import dev.anilbeesetti.nextplayer.core.ui.R
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TopLevelFabFocusTest {
    @get:Rule(order = 0)
    val permissionRule: GrantPermissionRule = GrantPermissionRule.grant(storagePermission)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val tab = SemanticsMatcher.expectValue(
        SemanticsProperties.Role,
        Role.Tab,
    )

    @Before
    fun requireTv() {
        assumeTrue(composeRule.activity.isTelevision)
    }

    @Test
    fun homeFabUpReturnsToContent() = checkFabUp(tabIndex = 0)

    @Test
    fun playlistsFabUpReturnsToContent() = checkFabUp(tabIndex = 1)

    @Test
    fun moreFabUpReturnsToContent() = checkFabUp(tabIndex = 3)

    @Test
    fun openingMoreFocusesItsFirstActionEvenAfterSwitchingTabs() {
        composeRule.onAllNodes(matcher = tab)[3].performClick()
        composeRule.onNodeWithText(text = "Vault").assertIsFocused()
        composeRule.onNodeWithText(text = "Pick file").requestFocus()
        composeRule.onAllNodes(matcher = tab)[0].performClick()
        composeRule.onAllNodes(matcher = tab)[3].performClick()
        composeRule.onNodeWithText(text = "Vault").assertIsFocused()
    }

    @Test
    fun switchingTabsKeepsFabUpInTheCurrentScreen() {
        listOf(
            2,
            0,
            3,
            1,
            0,
            2,
            3,
        ).forEach(action = ::checkFabUp)
    }

    @Test
    fun remoteCanMoveBetweenNamedTabsAndOpenNetwork() {
        assumeTrue(
            composeRule.activity.resources.configuration.screenWidthDp >=
                WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND,
        )
        composeRule.onNode(matcher = tabWithLabel(R.string.home)).requestFocus()
        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.onNode(matcher = tabWithLabel(R.string.playlists)).assertIsFocused()
        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.onNode(matcher = tabWithLabel(R.string.network)).assertIsFocused()
        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionCenter) }
        composeRule.onNodeWithText(text = composeRule.activity.getString(R.string.network))
            .assertIsDisplayed()
        composeRule.onNodeWithText(text = composeRule.activity.getString(R.string.example_url))
            .assertIsFocused()
    }

    private fun tabWithLabel(id: Int) = tab and
        hasContentDescription(value = composeRule.activity.getString(id))

    private fun checkFabUp(tabIndex: Int) {
        composeRule.onAllNodes(matcher = tab)[tabIndex].performClick()
        composeRule.onNodeWithTag(testTag = "top_level_fab").requestFocus()
        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionUp) }
        composeRule.onNode(
            matcher = isFocused() and !tab and !hasTestTag(testTag = "top_level_fab"),
        )
            .assertExists()
    }
}
