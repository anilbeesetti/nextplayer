package dev.anilbeesetti.nextplayer.feature.player

import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal enum class ExpandedTransportButton(val restWeight: Float) {
    PREVIOUS(1f),
    PLAY_PAUSE(1.25f),
    NEXT(1f),
}

@Stable
internal class ExpandedTransportPress(private val scope: CoroutineScope) {
    private var highlighted by mutableStateOf<ExpandedTransportButton?>(null)
    private var activePress: PressInteraction.Press? = null
    private var hold: Job? = null

    fun weightFor(button: ExpandedTransportButton): Float = button.restWeight * when (highlighted) {
        null -> 1f
        button -> 1.1f
        else -> 0.65f
    }

    suspend fun observe(source: InteractionSource, button: ExpandedTransportButton) {
        source.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    activePress = interaction
                    highlight(button)
                }

                is PressInteraction.Release -> finish(interaction.press)

                is PressInteraction.Cancel -> finish(interaction.press)
            }
        }
    }

    fun click(button: ExpandedTransportButton) {
        if (activePress == null || highlighted != button) highlight(button)
    }

    private fun finish(press: PressInteraction.Press) {
        if (activePress !== press) return
        activePress = null
        if (hold?.isActive != true) highlighted = null
    }

    private fun highlight(button: ExpandedTransportButton) {
        highlighted = button
        hold?.cancel()
        hold = scope.launch {
            delay(150L)
            if (activePress == null) highlighted = null
        }
    }
}
