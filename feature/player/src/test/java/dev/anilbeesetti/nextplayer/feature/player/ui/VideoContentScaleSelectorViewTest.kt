package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.anilbeesetti.nextplayer.core.model.VideoContentScale
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [36],
    qualifiers = "w411dp-h915dp-port",
)
class VideoContentScaleSelectorViewTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun selectsZoomOptionAndDismissesOverlay() {
        var showing by mutableStateOf(true)
        var scale by mutableStateOf(VideoContentScale.BEST_FIT)
        composeRule.setContent {
            NextPlayerTheme {
                Box(Modifier.fillMaxSize()) {
                    VideoContentScaleSelectorView(
                        show = showing,
                        videoContentScale = scale,
                        onVideoContentScaleChanged = { scale = it },
                        onDismiss = { showing = false },
                    )
                }
            }
        }

        composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.best_fit),
        ).assertIsSelected()
        composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.crop),
        ).assertIsNotSelected().performClick()
        composeRule.runOnIdle {
            assertEquals(
                VideoContentScale.CROP,
                scale,
            )
        }
        composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.video_zoom),
        ).assertDoesNotExist()
    }
}
