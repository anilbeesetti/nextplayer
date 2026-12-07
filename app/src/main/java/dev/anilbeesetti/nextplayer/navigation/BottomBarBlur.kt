package dev.anilbeesetti.nextplayer.navigation

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeSourceRetention
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.rememberHazeState

@Composable
internal fun rememberBottomBarHazeState(): HazeState? {
    val context = LocalContext.current
    val powerManager = context.getSystemService(PowerManager::class.java)
    val powerSaveMode by produceState(
        initialValue = powerManager.isPowerSaveMode,
        key1 = context,
    ) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                value = powerManager.isPowerSaveMode
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        value = powerManager.isPowerSaveMode
        awaitDispose { context.unregisterReceiver(receiver) }
    }
    return if (powerSaveMode) null else rememberHazeState()
}

internal fun Modifier.bottomBarBlur(state: HazeState, color: Color): Modifier = this
    .background(color.copy(alpha = 0.65f))
    .hazeBlur(
        input = HazeInput.Sources(
            state = state,
            retention = HazeSourceRetention.ClearWhenUnavailable,
        ),
        style = HazeBlurStyle {
            val tintAlpha = if (color.luminance() >= 0.5f) 0.68f else 0.73f
            val tint = HazeColorEffect.tint(color.copy(alpha = tintAlpha))
            backgroundColor(color.copy(alpha = 0.02f))
            colorEffects(listOf(tint))
            fallbackColorEffect(tint)
            blurRadius(24.dp)
        },
    )

internal fun Modifier.floatingBarBackdrop(state: HazeState?, color: Color): Modifier = this
    .then(
        state?.let {
            Modifier.hazeBlur(
                input = HazeInput.Sources(
                    state = it,
                    retention = HazeSourceRetention.ClearWhenUnavailable,
                ),
                style = HazeBlurStyle {
                    progressive(
                        HazeProgressive.verticalGradient(
                            startIntensity = 0f,
                            endIntensity = 1f,
                        ),
                    )
                },
            )
        } ?: Modifier,
    )
    .background(
        Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                color,
            ),
        ),
    )
