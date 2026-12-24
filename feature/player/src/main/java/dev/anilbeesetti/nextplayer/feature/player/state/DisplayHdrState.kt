package dev.anilbeesetti.nextplayer.feature.player.state

import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView

@Composable
internal fun rememberDisplayHdrTypes(): IntArray = rememberPlaybackDisplay().hdrTypes.toIntArray()

internal data class PlaybackDisplay(val id: Int, val hdrTypes: List<Int>)

@Composable
internal fun rememberPlaybackDisplay(): PlaybackDisplay {
    val view = LocalView.current
    return produceState(
        initialValue = view.playbackDisplay(),
        key1 = view,
        key2 = LocalConfiguration.current,
        key3 = view.display?.displayId,
    ) {
        val displayManager = view.context.getSystemService(DisplayManager::class.java)
            ?: return@produceState
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) {
                value = view.playbackDisplay()
            }

            override fun onDisplayRemoved(displayId: Int) {
                value = view.playbackDisplay()
            }

            override fun onDisplayChanged(displayId: Int) {
                value = view.playbackDisplay()
            }
        }
        displayManager.registerDisplayListener(
            listener,
            Handler(Looper.getMainLooper()),
        )
        value = view.playbackDisplay()
        awaitDispose { displayManager.unregisterDisplayListener(listener) }
    }.value
}

@Suppress("DEPRECATION")
private fun View.playbackDisplay(): PlaybackDisplay = PlaybackDisplay(
    id = display?.displayId ?: Display.DEFAULT_DISPLAY,
    hdrTypes = display?.hdrCapabilities?.supportedHdrTypes?.toList().orEmpty(),
)
