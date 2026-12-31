package dev.anilbeesetti.nextplayer.feature.videopicker.composables

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.Video
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [36],
    application = android.app.Application::class,
)
class VideoItemTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun detailedResolutionAndRoundedFrameRateShareOneBadge() {
        composeRule.setContent {
            CompositionLocalProvider(LocalFrameRateLoader provides { 29.97 }) {
                VideoItem(
                    video = Video.sample,
                    isRecentlyPlayedVideo = false,
                    preferences = ApplicationPreferences(
                        showResolutionField = true,
                        showDetailedResolutionField = true,
                        showFrameRateField = true,
                    ),
                )
            }
        }

        composeRule.onNodeWithText(
            text = "1920\u00d71080 @30fps",
            useUnmergedTree = true,
        ).assertExists()
        composeRule.onNodeWithText(
            text = "1080p",
            useUnmergedTree = true,
        ).assertDoesNotExist()
    }
}
