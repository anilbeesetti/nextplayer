package dev.anilbeesetti.nextplayer

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import dev.anilbeesetti.nextplayer.core.common.storagePermission
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityLauncherTest {
    @get:Rule(order = 0)
    val permissionRule: GrantPermissionRule = GrantPermissionRule.grant(storagePermission)

    @get:Rule(order = 1)
    val composeRule = createEmptyComposeRule()

    @Test
    fun duplicateLauncherIntentKeepsSearchOpen() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            composeRule.onNodeWithContentDescription("Search").performClick()
            composeRule.onNodeWithText("Search videos and folders").assertIsDisplayed()

            lateinit var original: MainActivity
            scenario.onActivity { activity ->
                original = activity
                activity.startActivity(
                    Intent(Intent.ACTION_MAIN)
                        .setComponent(activity.componentName)
                        .addCategory(Intent.CATEGORY_LAUNCHER),
                )
            }
            composeRule.runOnIdle {
                val resumed = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(
                    Stage.RESUMED,
                )
                assertSame(
                    original,
                    resumed.single(),
                )
            }
            composeRule.onNodeWithText("Search videos and folders").assertIsDisplayed()
        }
    }
}
