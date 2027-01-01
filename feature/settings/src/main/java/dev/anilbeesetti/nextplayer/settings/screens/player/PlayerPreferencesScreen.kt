package dev.anilbeesetti.nextplayer.settings.screens.player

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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.anilbeesetti.nextplayer.core.common.extensions.isPipFeatureSupported
import dev.anilbeesetti.nextplayer.core.common.extensions.supportsScreenRotation
import dev.anilbeesetti.nextplayer.core.common.extensions.toString
import dev.anilbeesetti.nextplayer.core.model.BottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.model.ControlButtonsPosition
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.model.Resume
import dev.anilbeesetti.nextplayer.core.model.ScreenOrientation
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.ClickablePreferenceItem
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionFirstTopSpacing
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionTitle
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionTopSpacing
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBar
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceSlider
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceSwitch
import dev.anilbeesetti.nextplayer.core.ui.components.playbackScreenInsets
import dev.anilbeesetti.nextplayer.core.ui.components.rememberTvListFocusRequester
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusDown
import dev.anilbeesetti.nextplayer.core.ui.components.tvListFocus
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.preview.DayNightPreview
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.settings.composables.PreferenceOptionsSheet
import dev.anilbeesetti.nextplayer.settings.composables.PreferenceScreenColumn
import dev.anilbeesetti.nextplayer.settings.extensions.name
import dev.anilbeesetti.nextplayer.settings.screens.player.PlayerPreferencesUiEvent.UpdatePreferredControlButtonsPosition

@Composable
fun PlayerPreferencesScreen(
    viewModel: PlayerPreferencesViewModel,
    onCustomizeControls: (BottomControlsOrientation?) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    PlayerPreferencesScreenContent(
        state = state,
        onAction = viewModel::onAction,
        onCustomizeControls = onCustomizeControls,
        supportsRotation = remember(context) { context.supportsScreenRotation },
    )
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
private fun PlayerPreferencesScreenContent(
    state: PlayerPreferencesUiState,
    onAction: (PlayerPreferencesUiEvent) -> Unit,
    onCustomizeControls: (BottomControlsOrientation?) -> Unit,
    supportsRotation: Boolean = true,
) {
    val listFocusRequester = rememberTvListFocusRequester()
    Scaffold(
        contentWindowInsets = playbackScreenInsets(),
        topBar = {
            NextTopAppBar(
                title = stringResource(id = R.string.player_name),
                navigationIcon = {
                    FilledTonalIconButton(
                        onClick = {
                            onAction(PlayerPreferencesUiEvent.NavigateUp)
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
                text = stringResource(id = R.string.interface_name),
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                val layoutOrientations = if (supportsRotation) {
                    BottomControlsOrientation.entries
                } else {
                    listOf(null)
                }
                layoutOrientations.forEachIndexed { index, orientation ->
                    val title = when (orientation) {
                        BottomControlsOrientation.PORTRAIT -> R.string.portrait_player_layout
                        BottomControlsOrientation.LANDSCAPE -> R.string.landscape_player_layout
                        null -> R.string.customize_controls
                    }
                    ClickablePreferenceItem(
                        title = stringResource(title),
                        description = stringResource(R.string.customize_controls_description),
                        icon = NextIcons.PlayerLayout,
                        onClick = { onCustomizeControls(orientation) },
                        isFirstItem = index == 0,
                    )
                }
                PreferenceSlider(
                    title = stringResource(R.string.controller_timeout),
                    description = stringResource(R.string.controller_timeout_description),
                    titleValue = if (state.preferences.controllerAutoHideTimeout == 0) {
                        stringResource(R.string.off)
                    } else {
                        stringResource(
                            R.string.seconds,
                            state.preferences.controllerAutoHideTimeout,
                        )
                    },
                    icon = NextIcons.Timer,
                    value = state.preferences.controllerAutoHideTimeout.toFloat(),
                    valueRange = 0.0f..600.0f,
                    onValueChange = {
                        onAction(PlayerPreferencesUiEvent.UpdateControlAutoHideTimeout(it.toInt()))
                    },
                    onReset = {
                        onAction(
                            PlayerPreferencesUiEvent.UpdateControlAutoHideTimeout(
                                PlayerPreferences.DEFAULT_CONTROLLER_AUTO_HIDE_TIMEOUT,
                            ),
                        )
                    },
                    resetButtonLabel = stringResource(R.string.reset_controller_timeout),
                )
                PreferenceSwitch(
                    title = stringResource(R.string.avoid_overlay_display_cutout),
                    description = stringResource(R.string.avoid_overlay_display_cutout_description),
                    icon = NextIcons.Rotation,
                    isChecked = state.preferences.avoidOverlayDisplayCutout,
                    onClick = {
                        onAction(PlayerPreferencesUiEvent.ToggleAvoidOverlayDisplayCutout)
                    },
                    isLastItem = true,
                )
            }

            ListSectionTitle(
                modifier = Modifier.padding(top = ListSectionTopSpacing),
                text = stringResource(id = R.string.playback),
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                ClickablePreferenceItem(
                    title = stringResource(id = R.string.resume),
                    description = stringResource(id = R.string.resume_description),
                    valueLabel = state.preferences.resume.name(),
                    icon = NextIcons.Resume,
                    onClick = {
                        onAction(
                            PlayerPreferencesUiEvent.ShowDialog(
                                value = PlayerPreferenceDialog.ResumeDialog,
                            ),
                        )
                    },
                    isFirstItem = true,
                )
                PreferenceSlider(
                    title = stringResource(id = R.string.default_playback_speed),
                    description = stringResource(R.string.default_playback_speed_description),
                    titleValue = stringResource(
                        R.string.playback_speed_multiplier,
                        state.preferences.defaultPlaybackSpeed.toString(decimalPlaces = 1),
                    ),
                    icon = NextIcons.Speed,
                    value = state.preferences.defaultPlaybackSpeed,
                    valueRange = 0.2f..4.0f,
                    onValueChange = {
                        onAction(PlayerPreferencesUiEvent.UpdateDefaultPlaybackSpeed(value = it))
                    },
                    onReset = {
                        onAction(
                            PlayerPreferencesUiEvent.UpdateDefaultPlaybackSpeed(
                                value = PlayerPreferences.DEFAULT_PLAYBACK_SPEED,
                            ),
                        )
                    },
                    resetButtonLabel = stringResource(R.string.reset_default_playback_speed),
                )
                PreferenceSwitch(
                    title = stringResource(id = R.string.autoplay_settings),
                    description = stringResource(
                        id = R.string.autoplay_settings_description,
                    ),
                    icon = NextIcons.Player,
                    isChecked = state.preferences.autoplay,
                    onClick = { onAction(PlayerPreferencesUiEvent.ToggleAutoplay) },
                )
                PreferenceSwitch(
                    title = stringResource(id = R.string.fast_seek),
                    description = stringResource(id = R.string.fast_seek_description),
                    icon = NextIcons.Fast,
                    isChecked = state.preferences.enableFastSeeking,
                    onClick = { onAction(PlayerPreferencesUiEvent.ToggleFastSeeking) },
                )
                PreferenceSwitch(
                    title = stringResource(id = R.string.tunneled_playback),
                    description = stringResource(id = R.string.tunneled_playback_description),
                    icon = NextIcons.Decoder,
                    isChecked = state.preferences.enableTunneledPlayback,
                    onClick = { onAction(PlayerPreferencesUiEvent.ToggleTunneledPlayback) },
                )
                if (LocalContext.current.isPipFeatureSupported) {
                    PreferenceSwitch(
                        title = stringResource(id = R.string.pip_settings),
                        description = stringResource(
                            id = R.string.pip_settings_description,
                        ),
                        icon = NextIcons.Pip,
                        isChecked = state.preferences.autoPip,
                        onClick = { onAction(PlayerPreferencesUiEvent.ToggleAutoPip) },
                    )
                }
                PreferenceSwitch(
                    title = stringResource(id = R.string.background_play),
                    description = stringResource(
                        id = R.string.background_play_description,
                    ),
                    icon = NextIcons.Headset,
                    isChecked = state.preferences.autoBackgroundPlay,
                    onClick = { onAction(PlayerPreferencesUiEvent.ToggleAutoBackgroundPlay) },
                )
                PreferenceSwitch(
                    title = stringResource(id = R.string.remember_brightness_level),
                    description = stringResource(
                        id = R.string.remember_brightness_level_description,
                    ),
                    icon = NextIcons.Brightness,
                    isChecked = state.preferences.rememberPlayerBrightness,
                    onClick = { onAction(PlayerPreferencesUiEvent.ToggleRememberBrightnessLevel) },
                )
                PreferenceSwitch(
                    title = stringResource(id = R.string.remember_selections),
                    description = stringResource(id = R.string.remember_selections_description),
                    icon = NextIcons.Selection,
                    isChecked = state.preferences.rememberSelections,
                    onClick = { onAction(PlayerPreferencesUiEvent.ToggleRememberSelections) },
                )
                ClickablePreferenceItem(
                    title = stringResource(id = R.string.player_screen_orientation),
                    description = stringResource(R.string.player_screen_orientation_description),
                    valueLabel = state.preferences.playerScreenOrientation.name(),
                    icon = NextIcons.Rotation,
                    onClick = {
                        onAction(
                            PlayerPreferencesUiEvent.ShowDialog(
                                value = PlayerPreferenceDialog.PlayerScreenOrientationDialog,
                            ),
                        )
                    },
                    isLastItem = true,
                )
            }
        }

        state.showDialog?.let { showDialog ->
            when (showDialog) {
                PlayerPreferenceDialog.ResumeDialog -> {
                    PreferenceOptionsSheet(
                        title = stringResource(id = R.string.resume),
                        options = Resume.entries.map { it.name() to it },
                        selectedValue = state.preferences.resume,
                        onDismiss = {
                            onAction(PlayerPreferencesUiEvent.ShowDialog(value = null))
                        },
                        onSelect = {
                            onAction(PlayerPreferencesUiEvent.UpdatePlaybackResume(resume = it))
                        },
                    )
                }

                PlayerPreferenceDialog.PlayerScreenOrientationDialog -> {
                    PreferenceOptionsSheet(
                        title = stringResource(id = R.string.player_screen_orientation),
                        options = ScreenOrientation.entries.map { it.name() to it },
                        selectedValue = state.preferences.playerScreenOrientation,
                        onDismiss = {
                            onAction(PlayerPreferencesUiEvent.ShowDialog(value = null))
                        },
                        onSelect = {
                            onAction(
                                PlayerPreferencesUiEvent.UpdatePreferredPlayerOrientation(
                                    value = it,
                                ),
                            )
                        },
                    )
                }

                PlayerPreferenceDialog.ControlButtonsDialog -> {
                    PreferenceOptionsSheet(
                        title = stringResource(id = R.string.control_buttons_alignment),
                        options = ControlButtonsPosition.entries.map { it.name() to it },
                        selectedValue = state.preferences.controlButtonsPosition,
                        onDismiss = {
                            onAction(PlayerPreferencesUiEvent.ShowDialog(value = null))
                        },
                        onSelect = {
                            onAction(UpdatePreferredControlButtonsPosition(value = it))
                        },
                    )
                }
            }
        }
    }
}

@DayNightPreview
@Composable
private fun PlayerPreferencesScreenPreview() {
    NextPlayerTheme {
        PlayerPreferencesScreenContent(
            state = PlayerPreferencesUiState(),
            onAction = {},
            onCustomizeControls = {},
        )
    }
}
