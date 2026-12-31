package dev.anilbeesetti.nextplayer.settings.composables

import android.app.Application
import android.provider.Settings
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [36],
    application = Application::class,
)
class ManageMediaPreferenceTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun clickOpensTheSystemPermissionScreenOfThisApp() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        composeRule.setContent { ManageMediaPreference() }

        composeRule.onRoot().performClick()
        composeRule.waitForIdle()

        val intent = shadowOf(application).nextStartedActivity
        assertEquals(
            Settings.ACTION_REQUEST_MANAGE_MEDIA,
            intent.action,
        )
        assertEquals(
            "package:${application.packageName}",
            intent.dataString,
        )
    }
}
