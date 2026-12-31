package dev.anilbeesetti.nextplayer.feature.videopicker.composables

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.Video
import org.junit.Assert.assertEquals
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
    fun thumbnailHasItsOwnClick() {
        val clicks = mutableListOf<String>()
        composeRule.setContent {
            VideoItem(
                video = Video.sample,
                isRecentlyPlayedVideo = false,
                preferences = ApplicationPreferences(),
                onClick = { clicks += "item" },
                onThumbnailClick = { clicks += "thumbnail" },
            )
        }

        // The thumbnail is at the start of the list item.
        composeRule.onRoot().performTouchInput {
            click(
                Offset(
                    x = width * 0.1f,
                    y = centerY,
                ),
            )
        }
        composeRule.onRoot().performTouchInput {
            click(
                Offset(
                    x = width * 0.9f,
                    y = centerY,
                ),
            )
        }

        composeRule.runOnIdle {
            assertEquals(
                listOf(
                    "thumbnail",
                    "item",
                ),
                clicks,
            )
        }
    }
}
