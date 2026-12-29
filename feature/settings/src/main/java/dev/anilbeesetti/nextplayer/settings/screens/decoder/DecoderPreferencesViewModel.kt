package dev.anilbeesetti.nextplayer.settings.screens.decoder

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.model.VideoDecoderPreference
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
internal class DecoderPreferencesViewModel(
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    val preferences = preferencesRepository.playerPreferences

    fun setLocalDecoder(decoder: VideoDecoderPreference) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences { it.copy(localVideoDecoder = decoder) }
        }
    }

    fun setNetworkDecoder(decoder: VideoDecoderPreference) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences { it.copy(networkVideoDecoder = decoder) }
        }
    }
}
