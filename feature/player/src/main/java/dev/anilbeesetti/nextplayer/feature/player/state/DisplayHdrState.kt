package dev.anilbeesetti.nextplayer.feature.player.state

import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalView

@Composable
internal fun rememberDisplayHdrTypes(): IntArray {
    val view = LocalView.current
    return produceState(
        initialValue = view.hdrTypes(),
        key1 = view,
    ) {
        val displayManager = view.context.getSystemService(DisplayManager::class.java)
            ?: return@produceState
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit

            override fun onDisplayRemoved(displayId: Int) = Unit

            override fun onDisplayChanged(displayId: Int) {
                value = view.hdrTypes()
            }
        }
        displayManager.registerDisplayListener(
            listener,
            Handler(Looper.getMainLooper()),
        )
        value = view.hdrTypes()
        awaitDispose { displayManager.unregisterDisplayListener(listener) }
    }.value
}

@Suppress("DEPRECATION")
private fun View.hdrTypes(): IntArray = display?.hdrCapabilities?.supportedHdrTypes ?: intArrayOf()
