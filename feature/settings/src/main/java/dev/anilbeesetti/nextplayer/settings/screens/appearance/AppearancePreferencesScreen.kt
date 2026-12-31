package dev.anilbeesetti.nextplayer.settings.screens.appearance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.anilbeesetti.nextplayer.core.model.ThemeConfig
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionFirstTopSpacing
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionTitle
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionTopSpacing
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBar
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceSwitch
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceSwitchWithDivider
import dev.anilbeesetti.nextplayer.core.ui.components.playbackScreenInsets
import dev.anilbeesetti.nextplayer.core.ui.components.rememberTvListFocusRequester
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusDown
import dev.anilbeesetti.nextplayer.core.ui.components.tvListFocus
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.core.ui.theme.supportsDynamicTheming
import dev.anilbeesetti.nextplayer.settings.composables.PreferenceScreenColumn
import dev.anilbeesetti.nextplayer.settings.composables.SingleChoicePreference
import dev.anilbeesetti.nextplayer.settings.extensions.name

@Composable
fun AppearancePreferencesScreen(viewModel: AppearancePreferencesViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onAction(AppearancePreferencesEvent.RefreshAppLanguage)
    }

    AppearancePreferencesScreenContent(
        state = state,
        onAction = viewModel::onAction,
    )
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
private fun AppearancePreferencesScreenContent(
    state: AppearancePreferencesUiState,
    onAction: (AppearancePreferencesEvent) -> Unit,
) {
    val listFocusRequester = rememberTvListFocusRequester()
    val showDynamicColors = supportsDynamicTheming()
    Scaffold(
        contentWindowInsets = playbackScreenInsets(),
        topBar = {
            NextTopAppBar(
                title = stringResource(id = R.string.appearance_name),
                navigationIcon = {
                    FilledTonalIconButton(
                        onClick = {
                            onAction(AppearancePreferencesEvent.NavigateUp)
                        },
                        modifier = Modifier.tvFocusDown(target = listFocusRequester),
                    ) {
                        Icon(
                            imageVector = NextIcons.ArrowBack,
                            contentDescription = stringResource(id = R.string.navigate_up),
                        )
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) { innerPadding ->
        PreferenceScreenColumn(
            innerPadding = innerPadding,
            focusModifier = Modifier.tvListFocus(focusRequester = listFocusRequester),
        ) {
            ListSectionTitle(
                modifier = Modifier.padding(top = ListSectionFirstTopSpacing),
                text = stringResource(id = R.string.appearance_name),
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                SingleChoicePreference(
                    title = stringResource(R.string.dark_theme),
                    description = stringResource(R.string.dark_theme_description),
                    icon = NextIcons.DarkMode,
                    isFirstItem = true,
                    options = listOf(
                        ThemeConfig.ON,
                        ThemeConfig.OFF,
                        ThemeConfig.SYSTEM,
                    ),
                    selectedOption = state.preferences.themeConfig,
                    onSelect = { onAction(AppearancePreferencesEvent.UpdateThemeConfig(it)) },
                    label = { it.name() },
                )
                SingleChoicePreference(
                    title = stringResource(R.string.app_language),
                    description = stringResource(R.string.app_language_description),
                    icon = NextIcons.Language,
                    options = listOf(null) + state.supportedAppLanguages,
                    selectedOption = state.appLanguage,
                    onSelect = { onAction(AppearancePreferencesEvent.UpdateAppLanguage(it)) },
                    label = { it?.label ?: stringResource(R.string.system_default) },
                    searchLabel = stringResource(R.string.search_languages),
                    selectAfterDismiss = true,
                )
                PreferenceSwitch(
                    title = stringResource(R.string.high_contrast_dark_theme),
                    description = stringResource(R.string.high_contrast_dark_theme_desc),
                    icon = NextIcons.Contrast,
                    isChecked = state.preferences.useHighContrastDarkTheme,
                    onClick = {
                        onAction(AppearancePreferencesEvent.ToggleUseHighContrastDarkTheme)
                    },
                    isLastItem = !showDynamicColors,
                )
                if (showDynamicColors) {
                    PreferenceSwitch(
                        title = stringResource(id = R.string.dynamic_theme),
                        description = stringResource(id = R.string.dynamic_theme_description),
                        icon = NextIcons.Appearance,
                        isChecked = state.preferences.useDynamicColors,
                        onClick = { onAction(AppearancePreferencesEvent.ToggleUseDynamicColors) },
                        isLastItem = true,
                    )
                }
            }
            ListSectionTitle(
                modifier = Modifier.padding(top = ListSectionTopSpacing),
                text = stringResource(R.string.typography),
            )
            TypographyPreference(
                selectedStyle = state.preferences.typographyStyle,
                onSelect = { onAction(AppearancePreferencesEvent.UpdateTypographyStyle(it)) },
            )
            ListSectionTitle(
                modifier = Modifier.padding(top = ListSectionTopSpacing),
                text = stringResource(R.string.bottom_bar),
            )
            BottomBarStylePreference(
                selectedStyle = state.preferences.bottomBarStyle,
                onSelect = { onAction(AppearancePreferencesEvent.UpdateBottomBarStyle(it)) },
                useBlur = state.preferences.useBottomBarBlur,
                onToggleBlur = { onAction(AppearancePreferencesEvent.ToggleBottomBarBlur) },
            )
            NowPlayingPreferences(
                preferences = state.preferences,
                onAction = onAction,
            )
            MediaItemPreferences(
                preferences = state.preferences,
                onAction = onAction,
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun AppearancePreferencesScreenPreview() {
    NextPlayerTheme {
        AppearancePreferencesScreenContent(
            state = AppearancePreferencesUiState(),
            onAction = {},
        )
    }
}
