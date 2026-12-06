package dev.anilbeesetti.nextplayer

import android.content.pm.PackageManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.requestFocus
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.common.storagePermission
import dev.anilbeesetti.nextplayer.core.ui.R
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TopLevelFabFocusTest {
    @get:Rule(order = 0)
    val permissionRule = TestRule { base, description ->
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        if (context.checkSelfPermission(storagePermission) == PackageManager.PERMISSION_GRANTED) {
            base
        } else {
            GrantPermissionRule.grant(storagePermission).apply(
                base,
                description,
            )
        }
    }

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val tab = SemanticsMatcher.expectValue(
        SemanticsProperties.Role,
        Role.Tab,
    )

    @Test
    fun tabsWithToolbarActionsHaveNoFab() {
        val home = composeRule.activity.getString(R.string.home)
        assumeTrue(
            composeRule.onAllNodesWithContentDescription(home).fetchSemanticsNodes().isNotEmpty(),
        )
        for (label in listOf(
            R.string.playlists,
            R.string.network,
            R.string.more,
        )) {
            val description = composeRule.activity.getString(label)
            composeRule.onNode(tab and hasContentDescription(description)).performClick()
            composeRule.onNodeWithTag(testTag = "top_level_fab").assertDoesNotExist()
        }
    }

    @Test
    fun openingMoreFocusesItsFirstActionEvenAfterSwitchingTabs() {
        assumeTrue(composeRule.activity.isTelevision)
        composeRule.onAllNodes(matcher = tab)[3].performClick()
        composeRule.onNodeWithText(text = "Vault").assertIsFocused()
        composeRule.onNodeWithText(text = "Pick file").requestFocus()
        composeRule.onAllNodes(matcher = tab)[0].performClick()
        composeRule.onAllNodes(matcher = tab)[3].performClick()
        composeRule.onNodeWithText(text = "Vault").assertIsFocused()
    }
}
