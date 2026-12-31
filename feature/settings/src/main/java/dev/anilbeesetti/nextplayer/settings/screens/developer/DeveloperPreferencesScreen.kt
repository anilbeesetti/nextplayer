package dev.anilbeesetti.nextplayer.settings.screens.developer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.anilbeesetti.nextplayer.core.model.ArtworkStyle
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionFirstTopSpacing
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionTitle
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionTopSpacing
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBar
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceSwitch
import dev.anilbeesetti.nextplayer.core.ui.components.SingleSelectablePreference
import dev.anilbeesetti.nextplayer.core.ui.components.playbackScreenInsets
import dev.anilbeesetti.nextplayer.core.ui.components.rememberTvListFocusRequester
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusDown
import dev.anilbeesetti.nextplayer.core.ui.components.tvListFocus
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.settings.composables.PreferenceScreenColumn

@Composable
fun DeveloperPreferencesScreen(viewModel: DeveloperPreferencesViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    DeveloperPreferencesScreenContent(
        state,
        viewModel::onAction,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DeveloperPreferencesScreenContent(
    state: DeveloperPreferencesUiState,
    onAction: (DeveloperPreferencesEvent) -> Unit,
) {
    val focusRequester = rememberTvListFocusRequester()
    Scaffold(
        modifier = Modifier.testTag("developer_settings"),
        contentWindowInsets = playbackScreenInsets(),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        topBar = {
            NextTopAppBar(
                title = stringResource(R.string.developer_settings),
                navigationIcon = {
                    FilledTonalIconButton(
                        onClick = { onAction(DeveloperPreferencesEvent.NavigateUp) },
                        modifier = Modifier.tvFocusDown(focusRequester),
                    ) {
                        Icon(
                            NextIcons.ArrowBack,
                            stringResource(R.string.navigate_up),
                        )
                    }
                },
            )
        },
    ) { padding ->
        PreferenceScreenColumn(
            innerPadding = padding,
            focusModifier = Modifier.tvListFocus(focusRequester),
        ) {
            ArtworkStylePreference(
                title = stringResource(R.string.controls_artwork_style),
                tag = "controls_artwork_style",
                topPadding = ListSectionFirstTopSpacing,
                selected = state.playerPreferences.controlsArtworkStyle,
                onSelect = { onAction(DeveloperPreferencesEvent.ControlsArtwork(it)) },
            )
            ArtworkStylePreference(
                title = stringResource(R.string.queue_artwork_style),
                tag = "queue_artwork_style",
                topPadding = ListSectionTopSpacing + 16.dp,
                selected = state.playerPreferences.queueArtworkStyle,
                onSelect = { onAction(DeveloperPreferencesEvent.QueueArtwork(it)) },
            )
            ListSectionTitle(
                modifier = Modifier.padding(top = ListSectionTopSpacing + 16.dp),
                text = stringResource(R.string.videos),
            )
            PreferenceSwitch(
                title = stringResource(R.string.video_list_item_backgrounds),
                description = stringResource(R.string.video_list_item_backgrounds_description),
                icon = NextIcons.Background,
                isChecked = state.showVideoListItemBackgrounds,
                isFirstItem = true,
                isLastItem = true,
                onClick = { onAction(DeveloperPreferencesEvent.ToggleVideoListItemBackgrounds) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ArtworkStylePreference(
    title: String,
    tag: String,
    selected: ArtworkStyle,
    onSelect: (ArtworkStyle) -> Unit,
    topPadding: Dp,
) {
    ListSectionTitle(
        modifier = Modifier.padding(top = topPadding),
        text = title,
    )
    Column(
        Modifier.selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        ArtworkStyle.entries.forEachIndexed { index, style ->
            val titleRes = when (style) {
                ArtworkStyle.AUDIO -> R.string.artwork_audio_style
                ArtworkStyle.VIDEO -> R.string.artwork_video_style
            }
            SingleSelectablePreference(
                title = stringResource(titleRes),
                modifier = Modifier.testTag("${tag}_${style.name}").semantics {
                    this.selected = selected == style
                    role = Role.RadioButton
                },
                selected = selected == style,
                onClick = { onSelect(style) },
                isFirstItem = index == 0,
                isLastItem = index == ArtworkStyle.entries.lastIndex,
            )
        }
    }
}
