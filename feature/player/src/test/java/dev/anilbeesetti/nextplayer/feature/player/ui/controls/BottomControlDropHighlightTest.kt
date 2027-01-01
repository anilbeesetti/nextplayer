package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.components.BottomControlSlotSurface
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BottomControlDropHighlightTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun hoveredSlotUsesAccentFillUntilHoverClears() {
        val colors = lightColorScheme(
            primary = Color.Blue,
            surfaceVariant = Color.LightGray,
        )
        var hovered by mutableStateOf(false)
        composeRule.setContent {
            MaterialTheme(colorScheme = colors) {
                BottomControlSlotSurface(
                    isSelected = false,
                    isEmpty = true,
                    isDropHovered = hovered,
                    modifier = Modifier.size(48.dp).testTag("drop-slot"),
                ) {}
            }
        }
        fun slotFill(): Color {
            val pixels = composeRule.onNodeWithTag("drop-slot").captureToImage().toPixelMap()
            return pixels[
                pixels.width / 2,
                pixels.height / 2,
            ]
        }

        assertEquals(
            colors.surfaceVariant,
            slotFill(),
        )
        composeRule.runOnIdle { hovered = true }
        assertEquals(
            colors.primary,
            slotFill(),
        )
        composeRule.runOnIdle { hovered = false }
        assertEquals(
            colors.surfaceVariant,
            slotFill(),
        )
    }
}
