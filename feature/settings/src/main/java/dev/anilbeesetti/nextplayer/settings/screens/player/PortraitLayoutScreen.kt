package dev.anilbeesetti.nextplayer.settings.screens.player

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.anilbeesetti.nextplayer.core.model.BottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBar
import dev.anilbeesetti.nextplayer.core.ui.components.playbackScreenInsets
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.CustomizeControlsScreen
import dev.anilbeesetti.nextplayer.settings.PreferenceScreenBottomPadding

@Composable
fun PortraitLayoutScreen(viewModel: PlayerPreferencesViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val orientation = BottomControlsOrientation.PORTRAIT
    CustomizeControlsScreen(
        preferences = state.preferences,
        onSave = { layout ->
            viewModel.saveControlLayout(
                layout,
                orientation,
            )
        },
        onDelete = viewModel::deleteControlLayout,
        onNavigateUp = viewModel::exitControlLayouts,
        layoutOrientation = orientation,
        pickerScaffold = { content ->
            Scaffold(
                contentWindowInsets = playbackScreenInsets(),
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                topBar = {
                    NextTopAppBar(
                        title = stringResource(R.string.portrait_player_layout),
                        navigationIcon = {
                            FilledTonalIconButton(onClick = viewModel::exitControlLayouts) {
                                Icon(
                                    imageVector = NextIcons.ArrowBack,
                                    contentDescription = stringResource(R.string.navigate_up),
                                )
                            }
                        },
                    )
                },
            ) { padding ->
                content(
                    Modifier.fillMaxSize()
                        .padding(padding)
                        .consumeWindowInsets(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(
                            top = 16.dp,
                            bottom = PreferenceScreenBottomPadding,
                        ),
                )
            }
        },
    )
}
