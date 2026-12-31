package dev.anilbeesetti.nextplayer.feature.player

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [36],
    qualifiers = "mdpi",
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlaybackOutputRowTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun selectingAnOutputKeepsItsPositionBasedCorners() {
        val selected = mutableStateOf(false)
        composeRule.setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    surfaceContainerHigh = Color.White,
                    secondaryContainer = Color.Cyan,
                ),
            ) {
                Column(Modifier.background(Color.Black)) {
                    repeat(3) { index ->
                        PlaybackOutputRow(
                            icon = Icons.Rounded.Cast,
                            title = "Output ${index + 1}",
                            summary = null,
                            selected = selected.value && index == 1,
                            onClick = {},
                            modifier = Modifier.testTag("output-$index"),
                            index = index,
                            count = 3,
                        )
                    }
                }
            }
        }

        fun corners(index: Int): List<Color> {
            val pixels = composeRule.onNodeWithTag("output-$index").captureToImage().toPixelMap()
            return listOf(
                pixels[3, 3],
                pixels[3, pixels.height - 4],
            )
        }

        assertEquals(
            listOf(
                Color.Black,
                Color.White,
            ),
            corners(0),
        )
        assertEquals(
            listOf(
                Color.White,
                Color.White,
            ),
            corners(1),
        )
        assertEquals(
            listOf(
                Color.White,
                Color.Black,
            ),
            corners(2),
        )

        composeRule.runOnIdle { selected.value = true }
        assertEquals(
            listOf(
                Color.Cyan,
                Color.Cyan,
            ),
            corners(1),
        )
    }
}
