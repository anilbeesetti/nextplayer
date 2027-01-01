package dev.anilbeesetti.nextplayer

import android.content.res.Configuration
import android.os.Looper
import android.view.SurfaceView
import androidx.activity.ComponentActivity
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.core.view.allViews
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.anilbeesetti.nextplayer.core.common.extensions.isPipFeatureSupported
import dev.anilbeesetti.nextplayer.core.model.Font
import dev.anilbeesetti.nextplayer.core.model.PlayerControlBackground
import dev.anilbeesetti.nextplayer.core.model.VideoContentScale
import dev.anilbeesetti.nextplayer.feature.player.PlayerContentFrame
import dev.anilbeesetti.nextplayer.feature.player.state.rememberCuesState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberPictureInPictureState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberSubtitlePositionState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberVideoZoomAndContentScaleState
import dev.anilbeesetti.nextplayer.feature.player.ui.SubtitleConfiguration
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(UnstableApi::class)
@RunWith(AndroidJUnit4::class)
class PictureInPictureFrameTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun pipFitsTheVideoAndRestoresOriginalSizeOnExit() {
        val activity = composeRule.activity
        assumeTrue(activity.isPipFeatureSupported)
        val videoWidth = 1280
        val player = object : SimpleBasePlayer(Looper.getMainLooper()) {
            private val state = State.Builder().setVideoSize(
                VideoSize(
                    videoWidth,
                    720,
                ),
            ).build()

            override fun getState(): State = state
        }
        var viewportWidth = 0
        composeRule.setContent {
            viewportWidth = with(LocalDensity.current) { 160.dp.roundToPx() }
            PlayerContentFrame(
                modifier = Modifier.requiredSize(
                    width = 160.dp,
                    height = 90.dp,
                ),
                player = player,
                pictureInPictureState = rememberPictureInPictureState(
                    player = player,
                    autoEnter = false,
                ),
                videoZoomAndContentScaleState = rememberVideoZoomAndContentScaleState(
                    player = player,
                    initialContentScale = VideoContentScale.HUNDRED_PERCENT,
                    enableZoomGesture = false,
                    enablePanGesture = false,
                ),
                subtitleConfiguration = SubtitleConfiguration(
                    useSystemCaptionStyle = false,
                    showBackground = false,
                    font = Font.DEFAULT,
                    textSize = 16,
                    textBold = false,
                    applyEmbeddedStyles = false,
                    controlBackground = PlayerControlBackground.TRANSLUCENT_BLACK,
                    controlsVisible = false,
                ),
                cuesState = rememberCuesState(player = null),
                subtitlePositionState = rememberSubtitlePositionState(
                    savedOffsetY = 0f,
                    onPositionSaved = {},
                ),
            )
        }

        fun surfaceWidth() = activity.window.decorView.allViews
            .filterIsInstance<SurfaceView>()
            .single()
            .width

        fun setPipMode(isInPip: Boolean) {
            activity.onPictureInPictureModeChanged(
                isInPip,
                Configuration(activity.resources.configuration),
            )
        }

        composeRule.runOnIdle {
            assertEquals(
                videoWidth,
                surfaceWidth(),
            )
            setPipMode(isInPip = true)
        }
        composeRule.runOnIdle {
            assertEquals(
                viewportWidth,
                surfaceWidth(),
            )
            setPipMode(isInPip = false)
        }
        composeRule.runOnIdle {
            assertEquals(
                videoWidth,
                surfaceWidth(),
            )
        }
    }
}
