package dev.anilbeesetti.nextplayer

import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.common.storagePermission
import dev.anilbeesetti.nextplayer.core.ui.R
import java.util.Locale
import org.junit.Assert.assertTrue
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

    private val moreTabs = hasAnyAncestor(hasTestTag("more_tabs"))
    private val tabRole = SemanticsMatcher.expectValue(
        SemanticsProperties.Role,
        Role.Tab,
    )
    private val tab = tabRole and !moreTabs

    @Test
    fun moreTabsSwitchContentAndKeepMoreSelected() {
        val localTabs = tabRole and moreTabs
        val more = composeRule.activity.getString(R.string.more)
        val moreDestination = composeRule.onNode(
            tab and (hasText(more) or hasContentDescription(more)),
        )
        val locale = Locale.getDefault()
        val overview = composeRule.activity.getString(R.string.more_overview).uppercase(locale)
        val history = composeRule.activity.getString(R.string.history).uppercase(locale)
        val trash = composeRule.activity.getString(R.string.trash).uppercase(locale)
        val settings = composeRule.activity.getString(R.string.settings)
        composeRule.onNodeWithTag("more_tabs").assertDoesNotExist()
        moreDestination.performClick().assertIsSelected()
        composeRule.onNode(localTabs and hasText(overview)).assertIsSelected()
        composeRule.onNode(localTabs and hasText(history)).performClick().assertIsSelected()
        composeRule.onNodeWithContentDescription(composeRule.activity.getString(R.string.menu))
            .assertExists()
        moreDestination.assertIsSelected()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            composeRule.onNode(localTabs and hasText(trash)).performClick().assertIsSelected()
            composeRule.onNodeWithContentDescription(composeRule.activity.getString(R.string.menu))
                .assertDoesNotExist()
        }
        composeRule.onNode(localTabs and hasText(overview)).performClick().assertIsSelected()
        composeRule.onNodeWithContentDescription(settings).assertExists()
    }

    @Test
    fun pickFileAppearsBeforeSearchOnVideosOnly() {
        val pickFile = composeRule.activity.getString(R.string.pick_file)
        val search = composeRule.activity.getString(R.string.search)
        val more = composeRule.activity.getString(R.string.more)
        val pickFileAction = composeRule.onNodeWithContentDescription(pickFile)
        val searchAction = composeRule.onNodeWithContentDescription(search)

        val pickFileRight = pickFileAction.getUnclippedBoundsInRoot().right
        val searchLeft = searchAction.getUnclippedBoundsInRoot().left
        assertTrue(pickFileRight <= searchLeft)

        composeRule.onNode(tab and (hasText(more) or hasContentDescription(more))).performClick()
        pickFileAction.assertDoesNotExist()
        composeRule.onNodeWithText(pickFile).assertDoesNotExist()
    }

    @Test
    fun topLevelTabsHaveNoFab() {
        for (label in listOf(
            R.string.videos,
            R.string.playlists,
            R.string.network,
            R.string.more,
        )) {
            val description = composeRule.activity.getString(label)
            val destination = composeRule.onNode(
                tab and (hasText(description) or hasContentDescription(description)),
            )
            destination.performClick().assertIsSelected()
            composeRule.onNodeWithTag(testTag = "top_level_fab").assertDoesNotExist()
        }
    }

    @Test
    fun draggingAcrossBottomTabsSelectsTheDestinationOnRelease() {
        val videoLabel = composeRule.activity.getString(R.string.videos)
        assumeTrue(
            composeRule.onAllNodes(tab and hasContentDescription(videoLabel))
                .fetchSemanticsNodes().isEmpty(),
        )
        val video = composeRule.onNode(tab and hasText(videoLabel))
        val network = composeRule.onNode(
            tab and hasText(composeRule.activity.getString(R.string.network)),
        )
        val start = video.fetchSemanticsNode().boundsInRoot.center
        val end = network.fetchSemanticsNode().boundsInRoot.center

        video.assertIsSelected()
        composeRule.onRoot().performTouchInput {
            swipe(
                start,
                end,
            )
        }
        network.assertIsSelected()
    }

    @Test
    fun tabScreensSlideInFromTheDirectionOfTheDestination() {
        val video = composeRule.activity.getString(R.string.videos)
        val more = composeRule.activity.getString(R.string.more)
        val videoHeading = composeRule.onNode(hasText(video) and !hasClickAction())
        val moreHeading = composeRule.onNode(hasText(more) and !hasClickAction())
        val restingLeft = videoHeading.getUnclippedBoundsInRoot().left

        composeRule.mainClock.autoAdvance = false
        try {
            composeRule.onNode(tab and (hasText(more) or hasContentDescription(more)))
                .performClick()
            composeRule.mainClock.advanceTimeBy(160)
            assertTrue(moreHeading.getUnclippedBoundsInRoot().left > restingLeft)
            composeRule.mainClock.advanceTimeBy(400)

            composeRule.onNode(tab and (hasText(video) or hasContentDescription(video)))
                .performClick()
            composeRule.mainClock.advanceTimeBy(160)
            assertTrue(videoHeading.getUnclippedBoundsInRoot().left < restingLeft)
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun openingMoreFocusesItsFirstActionEvenAfterSwitchingTabs() {
        assumeTrue(composeRule.activity.isTelevision)
        composeRule.onAllNodes(matcher = tab)[3].performClick()
        composeRule.onNodeWithText(text = "Vault").assertIsFocused()
        composeRule.onNodeWithText(text = "Trash").requestFocus()
        composeRule.onAllNodes(matcher = tab)[0].performClick()
        composeRule.onAllNodes(matcher = tab)[3].performClick()
        composeRule.onNodeWithText(text = "Vault").assertIsFocused()
    }
}
