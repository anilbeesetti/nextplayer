package dev.anilbeesetti.nextplayer.feature.player

import android.net.Uri
import androidx.compose.runtime.Stable
import androidx.lifecycle.viewModelScope
import dev.anilbeesetti.nextplayer.core.data.repository.MediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.domain.GetSortedPlaylistUseCase
import dev.anilbeesetti.nextplayer.core.model.BottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.model.LoopMode
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.model.SavedPlayerLayout
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.model.VideoContentScale
import dev.anilbeesetti.nextplayer.core.model.applyPlayerLayout
import dev.anilbeesetti.nextplayer.core.model.savePlayerLayout
import dev.anilbeesetti.nextplayer.core.ui.base.MviViewModel
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderMode
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderServiceState
import dev.anilbeesetti.nextplayer.feature.player.model.ResumePrompt
import dev.anilbeesetti.nextplayer.feature.player.state.SubtitleOptionsEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.InjectedParam
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class PlayerViewModel(
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    private val getSortedPlaylistUseCase: GetSortedPlaylistUseCase,
    @InjectedParam internal var output: Output,
) : MviViewModel<PlayerUiState, PlayerAction>() {

    data class Output(
        val navigateUp: () -> Unit,
        val selectSubtitle: () -> Unit,
        val selectAudio: () -> Unit,
        val playInBackground: () -> Unit,
        val setVideoDecoderMode: (DecoderMode) -> Unit,
        val setAudioDecoderMode: (DecoderMode) -> Unit,
        val setHdrEnabled: (Boolean) -> Unit,
        val setDolbyVisionConversion: (Boolean) -> Unit,
        val tryDecoderFallback: () -> Unit,
        val requestRename: () -> Unit,
        val resolveResumePrompt: (id: Long, startOver: Boolean) -> Unit = { _, _ -> },
    )

    private val stateInternal = MutableStateFlow(
        value = PlayerUiState(
            playerPreferences = preferencesRepository.playerPreferences.value,
        ),
    )
    override val state: StateFlow<PlayerUiState> = stateInternal.asStateFlow()

    init {
        viewModelScope.launch {
            preferencesRepository.playerPreferences.collect { prefs ->
                stateInternal.update { it.copy(playerPreferences = prefs) }
            }
        }
    }

    override fun onAction(action: PlayerAction) {
        when (action) {
            is PlayerAction.NavigateUp -> output.navigateUp()

            is PlayerAction.SelectSubtitle -> output.selectSubtitle()

            is PlayerAction.SelectAudio -> output.selectAudio()

            is PlayerAction.RequestRename -> output.requestRename()

            is PlayerAction.PlayInBackground -> output.playInBackground()

            is PlayerAction.SetVideoDecoderMode -> output.setVideoDecoderMode(action.mode)

            is PlayerAction.SetAudioDecoderMode -> output.setAudioDecoderMode(action.mode)

            is PlayerAction.SetHdrEnabled -> output.setHdrEnabled(action.enabled)

            is PlayerAction.SetDolbyVisionConversion -> output.setDolbyVisionConversion(
                action.enabled,
            )

            is PlayerAction.TryDecoderFallback -> output.tryDecoderFallback()

            is PlayerAction.UpdateDecoderServiceState -> stateInternal.update {
                it.copy(decoderServiceState = action.state)
            }

            is PlayerAction.UpdateResumePrompt -> stateInternal.update {
                it.copy(resumePrompt = action.prompt)
            }

            is PlayerAction.ResolveResumePrompt -> {
                if (stateInternal.value.resumePrompt?.id == action.id) {
                    output.resolveResumePrompt(
                        action.id,
                        action.startOver,
                    )
                }
            }

            is PlayerAction.UpdatePlayWhenReady -> stateInternal.update {
                it.copy(playWhenReady = action.playWhenReady)
            }

            is PlayerAction.UpdatePlayerBrightness -> updatePlayerBrightness(action.value)

            is PlayerAction.UpdateSubtitleOffset -> updateSubtitleOffset(action.y)

            is PlayerAction.SetLoopMode -> setLoopMode(action.loopMode)

            is PlayerAction.ToggleTimeDisplay -> toggleTimeDisplay(atEnd = action.atEnd)

            is PlayerAction.SavePlayerLayout -> viewModelScope.launch {
                preferencesRepository.updatePlayerPreferences {
                    it.savePlayerLayout(
                        action.layout,
                        action.orientation,
                    )
                }
            }

            is PlayerAction.ApplyPlayerLayout -> viewModelScope.launch {
                preferencesRepository.updatePlayerPreferences {
                    it.applyPlayerLayout(
                        action.layout,
                        action.orientation,
                    )
                }
            }

            is PlayerAction.UpdateVideoContentScale -> updateVideoContentScale(action.contentScale)

            is PlayerAction.OnSubtitleOptionEvent -> onSubtitleOptionEvent(action.event)
        }
    }

    suspend fun getPlaylistFromUri(uri: Uri): List<Video> = getSortedPlaylistUseCase.invoke(uri)

    internal fun onVideoRenamed(uri: Uri, title: String) {
        stateInternal.update {
            it.copy(renamedVideoTitles = it.renamedVideoTitles + (uri to title))
        }
    }

    private fun updatePlayerBrightness(value: Float) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences { it.copy(playerBrightness = value) }
        }
    }

    private fun updateSubtitleOffset(y: Float) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences { it.copy(subtitleOffsetY = y) }
        }
    }

    private fun updateVideoContentScale(contentScale: VideoContentScale) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(playerVideoZoom = contentScale)
            }
        }
    }

    private fun setLoopMode(loopMode: LoopMode) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences { it.copy(loopMode = loopMode) }
        }
    }

    private fun toggleTimeDisplay(atEnd: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updatePlayerPreferences {
                it.copy(
                    showRemainingTime = !atEnd && !it.showRemainingTime,
                    showRemainingTimeAtEnd = atEnd && !it.showRemainingTimeAtEnd,
                )
            }
        }
    }

    private fun onSubtitleOptionEvent(event: SubtitleOptionsEvent) {
        when (event) {
            is SubtitleOptionsEvent.DelayChanged -> {
                updateSubtitleDelay(
                    event.mediaItem.mediaId,
                    event.delay,
                )
            }

            is SubtitleOptionsEvent.SpeedChanged -> {
                updateSubtitleSpeed(
                    event.mediaItem.mediaId,
                    event.speed,
                )
            }
        }
    }

    private fun updateSubtitleDelay(uri: String, delay: Long) {
        viewModelScope.launch {
            mediaRepository.updateSubtitleDelay(
                uri = uri,
                delay = delay,
            )
        }
    }

    private fun updateSubtitleSpeed(uri: String, speed: Float) {
        viewModelScope.launch {
            mediaRepository.updateSubtitleSpeed(
                uri = uri,
                speed = speed,
            )
        }
    }
}

@Stable
data class PlayerUiState(
    val playerPreferences: PlayerPreferences = PlayerPreferences(),
    val playWhenReady: Boolean = true,
    val decoderServiceState: DecoderServiceState = DecoderServiceState(),
    val resumePrompt: ResumePrompt? = null,
    // shortcut: titles update only in the player UI until the session supports metadata-only edits.
    val renamedVideoTitles: Map<Uri, String> = emptyMap(),
)

sealed interface PlayerAction {
    data object NavigateUp : PlayerAction
    data object SelectSubtitle : PlayerAction
    data object SelectAudio : PlayerAction
    data object RequestRename : PlayerAction
    data object PlayInBackground : PlayerAction
    data class SetVideoDecoderMode(val mode: DecoderMode) : PlayerAction
    data class SetAudioDecoderMode(val mode: DecoderMode) : PlayerAction
    data class SetHdrEnabled(val enabled: Boolean) : PlayerAction
    data class SetDolbyVisionConversion(val enabled: Boolean) : PlayerAction
    data object TryDecoderFallback : PlayerAction
    data class UpdateDecoderServiceState(val state: DecoderServiceState) : PlayerAction
    data class UpdateResumePrompt(val prompt: ResumePrompt?) : PlayerAction
    data class ResolveResumePrompt(val id: Long, val startOver: Boolean) : PlayerAction
    data class UpdatePlayWhenReady(val playWhenReady: Boolean) : PlayerAction
    data class UpdatePlayerBrightness(val value: Float) : PlayerAction
    data class UpdateSubtitleOffset(val y: Float) : PlayerAction
    data class SetLoopMode(val loopMode: LoopMode) : PlayerAction
    data class SavePlayerLayout(
        val layout: SavedPlayerLayout,
        val orientation: BottomControlsOrientation? = null,
    ) : PlayerAction
    data class ApplyPlayerLayout(
        val layout: SavedPlayerLayout,
        val orientation: BottomControlsOrientation? = null,
    ) : PlayerAction
    data class ToggleTimeDisplay(val atEnd: Boolean = false) : PlayerAction
    data class UpdateVideoContentScale(val contentScale: VideoContentScale) : PlayerAction
    data class OnSubtitleOptionEvent(val event: SubtitleOptionsEvent) : PlayerAction
}
