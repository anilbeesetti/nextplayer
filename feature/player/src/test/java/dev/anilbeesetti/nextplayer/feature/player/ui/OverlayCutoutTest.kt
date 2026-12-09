package dev.anilbeesetti.nextplayer.feature.player.ui

import android.graphics.Rect
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.DisplayCutoutCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.LocalAvoidOverlayDisplayCutout
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [36],
    qualifiers = "w915dp-h411dp-land",
)
class OverlayCutoutTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun overlayOnlyAvoidsTheCutoutWhenEnabledAndAlwaysAvoidsSystemBars() {
        val avoidCutout = mutableStateOf(false)
        composeRule.setContent {
            NextPlayerTheme {
                CompositionLocalProvider(
                    LocalAvoidOverlayDisplayCutout provides avoidCutout.value,
                ) {
                    Box(Modifier.fillMaxSize()) {
                        OverlayView(
                            show = true,
                            title = null,
                            onDismiss = {},
                        ) {
                            Box(Modifier.fillMaxWidth().height(24.dp).testTag("overlay_content"))
                        }
                    }
                }
            }
        }

        val content = composeRule.onNodeWithTag("overlay_content")
        val right = content.fetchSemanticsNode().boundsInRoot.right
        val cutout = 40
        val navigationBar = 12
        composeRule.runOnIdle {
            val view = composeRule.activity.findViewById<View>(android.R.id.content)
            ViewCompat.dispatchApplyWindowInsets(
                view,
                WindowInsetsCompat.Builder()
                    .setDisplayCutout(
                        DisplayCutoutCompat(
                            Rect(
                                0,
                                0,
                                cutout,
                                0,
                            ),
                            emptyList(),
                        ),
                    )
                    .setInsets(
                        WindowInsetsCompat.Type.displayCutout(),
                        Insets.of(
                            0,
                            0,
                            cutout,
                            0,
                        ),
                    )
                    .setInsets(
                        WindowInsetsCompat.Type.navigationBars(),
                        Insets.of(
                            0,
                            0,
                            navigationBar,
                            0,
                        ),
                    )
                    .setVisible(
                        WindowInsetsCompat.Type.navigationBars(),
                        true,
                    )
                    .build(),
            )
        }

        assertEquals(
            right - navigationBar,
            content.fetchSemanticsNode().boundsInRoot.right,
            1f,
        )
        composeRule.runOnIdle { avoidCutout.value = true }
        assertEquals(
            right - cutout,
            content.fetchSemanticsNode().boundsInRoot.right,
            1f,
        )
        composeRule.runOnIdle { avoidCutout.value = false }
        assertEquals(
            right - navigationBar,
            content.fetchSemanticsNode().boundsInRoot.right,
            1f,
        )
    }
}
