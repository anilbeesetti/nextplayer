package dev.anilbeesetti.nextplayer.settings.screens.gesture

import androidx.compose.runtime.Stable
import androidx.lifecycle.viewModelScope
import dev.anilbeesetti.nextplayer.core.common.extensions.round
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.model.DoubleTapGesture
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.ui.base.MviViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.InjectedParam
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class GesturePreferencesViewModel(
    private val preferencesRepository: PreferencesRepository,
    @InjectedParam internal var output: Output,
) : MviViewModel<GesturePreferencesUiState, GesturePreferencesUiEvent>() {

    data class Output(val navigateUp: () -> Unit)

    private val stateInternal = MutableStateFlow(
        value = GesturePreferencesUiState(
            preferences = preferencesRepository.playerPreferences.value,
        ),
    )
    override val state: StateFlow<GesturePreferencesUiState> = stateInternal.asStateFlow()

    init {
        viewModelScope.launch {
            preferencesRepository.playerPreferences.collect { preferences ->
                stateInternal.update { it.copy(preferences = preferences) }
            }
        }
    }

    override fun onAction(action: GesturePreferencesUiEvent) {
        when (action) {
            is GesturePreferencesUiEvent.NavigateUp -> output.navigateUp()

            is GesturePreferencesUiEvent.ShowDialog -> showDialog(action.value)

            is GesturePreferencesUiEvent.UpdateDoubleTapGesture -> updateDoubleTapGesture(
                action.gesture,
            )

            is GesturePreferencesUiEvent.ToggleDoubleTapGesture -> toggleDoubleTapGesture()

            is GesturePreferencesUiEvent.ToggleEnableBrightnessSwipeGesture ->
                toggleEnableBrightnessSwipeGesture()

            is GesturePreferencesUiEvent.ToggleEnableVolumeSwipeGesture ->
                toggleEnableVolumeSwipeGesture()

            is GesturePreferencesUiEvent.ToggleUseSeekControls -> toggleUseSeekControls()

            is GesturePreferencesUiEvent.ToggleUseZoomControls -> toggleUseZoomControls()

            is GesturePreferencesUiEvent.ToggleEnablePanGesture -> toggleEnablePanGesture()

            is GesturePreferencesUiEvent.UpdateLongPressControlsSpeed ->
                updateLongPressControlsSpeed(
                    action.value,
                )

            is GesturePreferencesUiEvent.ToggleLongPressSpeedAdjustment ->
                toggleLongPressSpeedAdjustment()

            is GesturePreferencesUiEvent.UpdateSeekIncrement -> updateSeekIncrement(action.value)

            is GesturePreferencesUiEvent.UpdateSeekSensitivity -> updateSeekSensitivity(
                action.value,
            )

            is GesturePreferencesUiEvent.UpdateVolumeGestureSensitivity ->
                updateVolumeGestureSensitivity(
                    action.value,
                )

            is GesturePreferencesUiEvent.UpdateBrightnessGestureSensitivity ->
                updateBrightnessGestureSensitivity(
                    action.value,
                )
        }
    }

    private fun showDialog(value: GesturePreferenceDialog?) {
        stateInternal.update { it.copy(showDialog = value) }
    }

    private fun updateDoubleTapGesture(gesture: DoubleTapGesture) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences { it.copy(doubleTapGesture = gesture) }
        }
    }

    private fun toggleDoubleTapGesture() {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(
                    doubleTapGesture = if (it.doubleTapGesture == DoubleTapGesture.NONE) {
                        DoubleTapGesture.FAST_FORWARD_AND_REWIND
                    } else {
                        DoubleTapGesture.NONE
                    },
                )
            }
        }
    }

    private fun toggleEnableBrightnessSwipeGesture() {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(enableBrightnessSwipeGesture = !it.enableBrightnessSwipeGesture)
            }
        }
    }

    private fun toggleEnableVolumeSwipeGesture() {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(enableVolumeSwipeGesture = !it.enableVolumeSwipeGesture)
            }
        }
    }

    private fun toggleUseSeekControls() {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(useSeekControls = !it.useSeekControls)
            }
        }
    }

    private fun toggleUseZoomControls() {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(useZoomControls = !it.useZoomControls)
            }
        }
    }

    private fun toggleEnablePanGesture() {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(enablePanGesture = !it.enablePanGesture)
            }
        }
    }

    private fun updateLongPressControlsSpeed(value: Float) {
        viewModelScope.launch {
            val speed = value.round(decimalPlaces = 1)
            preferencesRepository.updatePlayerPreferences {
                if (speed == 0f) {
                    it.copy(useLongPressControls = false)
                } else {
                    it.copy(
                        useLongPressControls = true,
                        longPressControlsSpeed = speed,
                    )
                }
            }
        }
    }

    private fun toggleLongPressSpeedAdjustment() {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(enableLongPressSpeedAdjustment = !it.enableLongPressSpeedAdjustment)
            }
        }
    }

    private fun updateSeekIncrement(value: Int) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences { it.copy(seekIncrement = value) }
        }
    }

    private fun updateSeekSensitivity(value: Float) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(seekSensitivity = value.round(decimalPlaces = 2))
            }
        }
    }

    private fun updateVolumeGestureSensitivity(value: Float) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(volumeGestureSensitivity = value.round(decimalPlaces = 2))
            }
        }
    }

    private fun updateBrightnessGestureSensitivity(value: Float) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(brightnessGestureSensitivity = value.round(decimalPlaces = 2))
            }
        }
    }
}

@Stable
data class GesturePreferencesUiState(
    val showDialog: GesturePreferenceDialog? = null,
    val preferences: PlayerPreferences = PlayerPreferences(),
)

sealed interface GesturePreferenceDialog {
    data object DoubleTapDialog : GesturePreferenceDialog
}

sealed interface GesturePreferencesUiEvent {
    data object NavigateUp : GesturePreferencesUiEvent

    data class ShowDialog(val value: GesturePreferenceDialog?) : GesturePreferencesUiEvent
    data class UpdateDoubleTapGesture(val gesture: DoubleTapGesture) : GesturePreferencesUiEvent
    data object ToggleDoubleTapGesture : GesturePreferencesUiEvent
    data object ToggleEnableBrightnessSwipeGesture : GesturePreferencesUiEvent
    data object ToggleEnableVolumeSwipeGesture : GesturePreferencesUiEvent
    data object ToggleUseSeekControls : GesturePreferencesUiEvent
    data object ToggleUseZoomControls : GesturePreferencesUiEvent
    data object ToggleEnablePanGesture : GesturePreferencesUiEvent
    data class UpdateLongPressControlsSpeed(val value: Float) : GesturePreferencesUiEvent
    data object ToggleLongPressSpeedAdjustment : GesturePreferencesUiEvent
    data class UpdateSeekIncrement(val value: Int) : GesturePreferencesUiEvent
    data class UpdateSeekSensitivity(val value: Float) : GesturePreferencesUiEvent
    data class UpdateVolumeGestureSensitivity(val value: Float) : GesturePreferencesUiEvent
    data class UpdateBrightnessGestureSensitivity(val value: Float) : GesturePreferencesUiEvent
}
