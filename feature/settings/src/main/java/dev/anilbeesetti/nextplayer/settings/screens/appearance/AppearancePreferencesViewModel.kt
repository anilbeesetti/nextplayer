package dev.anilbeesetti.nextplayer.settings.screens.appearance

import androidx.compose.runtime.Stable
import androidx.lifecycle.viewModelScope
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.BottomBarStyle
import dev.anilbeesetti.nextplayer.core.model.MiniPlayerProgressStyle
import dev.anilbeesetti.nextplayer.core.model.SeekbarStyle
import dev.anilbeesetti.nextplayer.core.model.ThemeConfig
import dev.anilbeesetti.nextplayer.core.model.TypographyStyle
import dev.anilbeesetti.nextplayer.core.model.VideoTitleEllipsis
import dev.anilbeesetti.nextplayer.core.model.VideoTitleLineLimit
import dev.anilbeesetti.nextplayer.core.ui.base.MviViewModel
import dev.anilbeesetti.nextplayer.settings.utils.AppLanguage
import dev.anilbeesetti.nextplayer.settings.utils.AppLanguageManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.InjectedParam
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class AppearancePreferencesViewModel(
    private val preferencesRepository: PreferencesRepository,
    private val appLanguageManager: AppLanguageManager,
    @InjectedParam internal var output: Output,
) : MviViewModel<AppearancePreferencesUiState, AppearancePreferencesEvent>() {

    data class Output(val navigateUp: () -> Unit)

    private val stateInternal = MutableStateFlow(
        value = AppearancePreferencesUiState(
            preferences = preferencesRepository.applicationPreferences.value,
            appLanguage = appLanguageManager.selectedLanguage(),
            supportedAppLanguages = appLanguageManager.supportedLanguages,
        ),
    )
    override val state: StateFlow<AppearancePreferencesUiState> = stateInternal.asStateFlow()

    init {
        viewModelScope.launch {
            preferencesRepository.applicationPreferences.collect { preferences ->
                stateInternal.update { it.copy(preferences = preferences) }
            }
        }
    }

    override fun onAction(action: AppearancePreferencesEvent) {
        when (action) {
            is AppearancePreferencesEvent.NavigateUp -> output.navigateUp()

            AppearancePreferencesEvent.RefreshAppLanguage -> refreshAppLanguage()

            is AppearancePreferencesEvent.UpdateAppLanguage -> {
                appLanguageManager.selectLanguage(action.language)
                refreshAppLanguage()
            }

            is AppearancePreferencesEvent.UpdateThemeConfig -> updateThemeConfig(action.themeConfig)

            is AppearancePreferencesEvent.UpdateTypographyStyle -> viewModelScope.launch {
                preferencesRepository.updateApplicationPreferences {
                    it.copy(typographyStyle = action.style)
                }
            }

            is AppearancePreferencesEvent.UpdateBottomBarStyle -> viewModelScope.launch {
                preferencesRepository.updateApplicationPreferences {
                    it.copy(bottomBarStyle = action.style)
                }
            }

            is AppearancePreferencesEvent.UpdateVideoTitleLineLimit -> viewModelScope.launch {
                preferencesRepository.updateApplicationPreferences {
                    it.copy(videoTitleLineLimit = action.limit)
                }
            }

            is AppearancePreferencesEvent.UpdateMiniPlayerProgressStyle -> viewModelScope.launch {
                preferencesRepository.updateApplicationPreferences {
                    it.copy(miniPlayerProgressStyle = action.style)
                }
            }

            is AppearancePreferencesEvent.UpdateNowPlayingSeekbarStyle -> viewModelScope.launch {
                preferencesRepository.updateApplicationPreferences {
                    it.copy(nowPlayingSeekbarStyle = action.style)
                }
            }

            is AppearancePreferencesEvent.UpdateVideoTitleEllipsis -> viewModelScope.launch {
                preferencesRepository.updateApplicationPreferences {
                    it.copy(videoTitleEllipsis = action.ellipsis)
                }
            }

            is AppearancePreferencesEvent.ToggleBottomBarBlur -> viewModelScope.launch {
                preferencesRepository.updateApplicationPreferences {
                    it.copy(useBottomBarBlur = !it.useBottomBarBlur)
                }
            }

            is AppearancePreferencesEvent.ToggleUseDynamicColors -> toggleUseDynamicColors()

            is AppearancePreferencesEvent.ToggleUseHighContrastDarkTheme ->
                toggleUseHighContrastDarkTheme()
        }
    }

    private fun refreshAppLanguage() {
        stateInternal.update { it.copy(appLanguage = appLanguageManager.selectedLanguage()) }
    }

    private fun updateThemeConfig(themeConfig: ThemeConfig) {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(themeConfig = themeConfig)
            }
        }
    }

    private fun toggleUseDynamicColors() {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(useDynamicColors = !it.useDynamicColors)
            }
        }
    }

    private fun toggleUseHighContrastDarkTheme() {
        viewModelScope.launch {
            preferencesRepository.updateApplicationPreferences {
                it.copy(useHighContrastDarkTheme = !it.useHighContrastDarkTheme)
            }
        }
    }
}

@Stable
data class AppearancePreferencesUiState(
    val preferences: ApplicationPreferences = ApplicationPreferences(),
    val appLanguage: AppLanguage? = null,
    val supportedAppLanguages: List<AppLanguage> = emptyList(),
)

sealed interface AppearancePreferencesEvent {
    data object NavigateUp : AppearancePreferencesEvent
    data object RefreshAppLanguage : AppearancePreferencesEvent
    data class UpdateAppLanguage(val language: AppLanguage?) : AppearancePreferencesEvent

    data object ToggleBottomBarBlur : AppearancePreferencesEvent
    data class UpdateBottomBarStyle(val style: BottomBarStyle) : AppearancePreferencesEvent
    data class UpdateMiniPlayerProgressStyle(val style: MiniPlayerProgressStyle) :
        AppearancePreferencesEvent
    data class UpdateNowPlayingSeekbarStyle(val style: SeekbarStyle) :
        AppearancePreferencesEvent
    data class UpdateThemeConfig(val themeConfig: ThemeConfig) : AppearancePreferencesEvent
    data class UpdateTypographyStyle(val style: TypographyStyle) : AppearancePreferencesEvent
    data class UpdateVideoTitleLineLimit(val limit: VideoTitleLineLimit) :
        AppearancePreferencesEvent
    data class UpdateVideoTitleEllipsis(val ellipsis: VideoTitleEllipsis) :
        AppearancePreferencesEvent
    data object ToggleUseDynamicColors : AppearancePreferencesEvent
    data object ToggleUseHighContrastDarkTheme : AppearancePreferencesEvent
}
