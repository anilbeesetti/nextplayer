package dev.anilbeesetti.nextplayer.settings.screens.developer

import androidx.lifecycle.viewModelScope
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.model.ArtworkStyle
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.ui.base.MviViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.core.annotation.InjectedParam
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class DeveloperPreferencesViewModel(
    private val preferencesRepository: PreferencesRepository,
    @InjectedParam internal var output: Output,
) : MviViewModel<DeveloperPreferencesUiState, DeveloperPreferencesEvent>() {
    data class Output(val navigateUp: () -> Unit)

    override val state = combine(
        preferencesRepository.playerPreferences,
        preferencesRepository.applicationPreferences,
    ) { player, application ->
        DeveloperPreferencesUiState(
            playerPreferences = player,
            showVideoListItemBackgrounds = application.showVideoListItemBackgrounds,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DeveloperPreferencesUiState(
            playerPreferences = preferencesRepository.playerPreferences.value,
            showVideoListItemBackgrounds = preferencesRepository.applicationPreferences.value
                .showVideoListItemBackgrounds,
        ),
    )

    override fun onAction(action: DeveloperPreferencesEvent) {
        when (action) {
            DeveloperPreferencesEvent.NavigateUp -> output.navigateUp()

            is DeveloperPreferencesEvent.ControlsArtwork -> viewModelScope.launch {
                preferencesRepository.updatePlayerPreferences {
                    it.copy(controlsArtworkStyle = action.style)
                }
            }

            is DeveloperPreferencesEvent.QueueArtwork -> viewModelScope.launch {
                preferencesRepository.updatePlayerPreferences {
                    it.copy(queueArtworkStyle = action.style)
                }
            }

            DeveloperPreferencesEvent.ToggleVideoListItemBackgrounds -> viewModelScope.launch {
                preferencesRepository.updateApplicationPreferences {
                    it.copy(showVideoListItemBackgrounds = !it.showVideoListItemBackgrounds)
                }
            }
        }
    }
}

data class DeveloperPreferencesUiState(
    val playerPreferences: PlayerPreferences,
    val showVideoListItemBackgrounds: Boolean,
)

sealed interface DeveloperPreferencesEvent {
    data object NavigateUp : DeveloperPreferencesEvent
    data class ControlsArtwork(val style: ArtworkStyle) : DeveloperPreferencesEvent
    data class QueueArtwork(val style: ArtworkStyle) : DeveloperPreferencesEvent
    data object ToggleVideoListItemBackgrounds : DeveloperPreferencesEvent
}
