package dev.anilbeesetti.nextplayer.settings.screens.appearance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.anilbeesetti.nextplayer.core.model.MiniPlayerProgressStyle
import dev.anilbeesetti.nextplayer.core.model.ThemeConfig
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.ConnectedSingleChoiceButtonGroup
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
import dev.anilbeesetti.nextplayer.settings.composables.ConnectedOptionPreference
import dev.anilbeesetti.nextplayer.settings.extensions.name

@Composable
fun AppearancePreferencesScreen(viewModel: AppearancePreferencesViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()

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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(state = rememberScrollState())
                .tvListFocus(focusRequester = listFocusRequester)
                .padding(paddingValues = innerPadding)
                .padding(horizontal = 16.dp),
        ) {
            ListSectionTitle(
                modifier = Modifier.padding(top = ListSectionTopSpacing),
                text = stringResource(id = R.string.appearance_name),
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                ConnectedOptionPreference(
                    title = stringResource(R.string.dark_theme),
                    description = stringResource(R.string.dark_theme_description),
                    icon = NextIcons.DarkMode,
                    index = 0,
                    count = if (showDynamicColors) 3 else 2,
                ) {
                    ConnectedSingleChoiceButtonGroup(
                        options = listOf(
                            ThemeConfig.ON,
                            ThemeConfig.OFF,
                            ThemeConfig.SYSTEM,
                        ),
                        selectedOption = state.preferences.themeConfig,
                        onSelect = { onAction(AppearancePreferencesEvent.UpdateThemeConfig(it)) },
                        label = { it.name() },
                    )
                }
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
            ListSectionTitle(
                modifier = Modifier.padding(top = ListSectionTopSpacing),
                text = stringResource(R.string.now_playing),
            )
            ConnectedOptionPreference(
                title = stringResource(R.string.mini_player_progress),
                description = stringResource(R.string.mini_player_progress_description),
                icon = NextIcons.Timer,
                index = 0,
                count = 1,
            ) {
                ConnectedSingleChoiceButtonGroup(
                    options = MiniPlayerProgressStyle.entries,
                    selectedOption = state.preferences.miniPlayerProgressStyle,
                    onSelect = {
                        onAction(AppearancePreferencesEvent.UpdateMiniPlayerProgressStyle(it))
                    },
                    label = {
                        stringResource(
                            when (it) {
                                MiniPlayerProgressStyle.RING -> R.string.mini_player_progress_ring
                                MiniPlayerProgressStyle.FILL -> R.string.mini_player_progress_fill
                                MiniPlayerProgressStyle.LINE -> R.string.mini_player_progress_line
                                MiniPlayerProgressStyle.OFF -> R.string.off
                            },
                        )
                    },
                )
            }
            MediaItemPreferences(
                preferences = state.preferences,
                onAction = onAction,
            )
            Spacer(Modifier.height(16.dp))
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
