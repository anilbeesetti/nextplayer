package dev.anilbeesetti.nextplayer.settings.screens.player

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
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
import dev.anilbeesetti.nextplayer.core.ui.extensions.plus
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.CustomizeControlsScreen
import dev.anilbeesetti.nextplayer.settings.PreferenceScreenBottomPadding

@Composable
fun PlayerLayoutPreferencesScreen(
    viewModel: PlayerPreferencesViewModel,
    orientation: BottomControlsOrientation,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val title = when (orientation) {
        BottomControlsOrientation.PORTRAIT -> R.string.portrait_player_layout
        BottomControlsOrientation.LANDSCAPE -> R.string.landscape_player_layout
    }
    CustomizeControlsScreen(
        preferences = state.preferences,
        onSave = { layout ->
            viewModel.saveControlLayout(
                layout,
                orientation,
            )
        },
        onApply = { layout ->
            viewModel.applyControlLayoutFromGrid(
                layout,
                orientation,
            )
        },
        onDelete = viewModel::deleteControlLayout,
        onNavigateUp = viewModel::exitControlLayouts,
        layoutOrientation = orientation,
        gridScaffold = { topBarModifier, content ->
            Scaffold(
                contentWindowInsets = playbackScreenInsets(),
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                topBar = {
                    NextTopAppBar(
                        modifier = topBarModifier,
                        title = stringResource(title),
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
                    Modifier.fillMaxSize().consumeWindowInsets(padding),
                    padding + PaddingValues(
                        top = 16.dp,
                        bottom = PreferenceScreenBottomPadding,
                    ),
                )
            }
        },
    )
}
