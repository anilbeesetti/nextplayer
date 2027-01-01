package dev.anilbeesetti.nextplayer.settings.screens.medialibrary

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.anilbeesetti.nextplayer.core.media.services.MediaOperationsService
import dev.anilbeesetti.nextplayer.core.model.ThumbnailGenerationStrategy
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.ClickablePreferenceItem
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionTitle
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBar
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceSlider
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceSwitch
import dev.anilbeesetti.nextplayer.core.ui.components.WatchHistoryConfirmationDialog
import dev.anilbeesetti.nextplayer.core.ui.components.playbackScreenInsets
import dev.anilbeesetti.nextplayer.core.ui.components.rememberRestorableFocusState
import dev.anilbeesetti.nextplayer.core.ui.components.restorableFocusGroup
import dev.anilbeesetti.nextplayer.core.ui.components.restorableFocusItem
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusDown
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.settings.composables.ManageMediaPreference
import kotlin.math.roundToInt

@Composable
fun MediaLibraryPreferencesScreen(viewModel: MediaLibraryPreferencesViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    MediaLibraryPreferencesScreenContent(
        state = state,
        onAction = viewModel::onAction,
    )
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
private fun MediaLibraryPreferencesScreenContent(
    state: MediaLibraryPreferencesUiState,
    onAction: (MediaLibraryPreferencesUiEvent) -> Unit,
) {
    val preferences = state.preferences
    var enableHistoryConfirmation by rememberSaveable { mutableStateOf<Boolean?>(value = null) }

    val focusState = rememberRestorableFocusState()

    Scaffold(
        contentWindowInsets = playbackScreenInsets(),
        topBar = {
            NextTopAppBar(
                title = stringResource(id = R.string.media_library),
                navigationIcon = {
                    FilledTonalIconButton(
                        onClick = {
                            onAction(MediaLibraryPreferencesUiEvent.NavigateUp)
                        },
                        modifier = Modifier.tvFocusDown(focusState.requester),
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
                .restorableFocusGroup(state = focusState)
                .padding(paddingValues = innerPadding)
                .padding(horizontal = 16.dp),
        ) {
            ListSectionTitle(text = stringResource(id = R.string.media_library))
            Column(
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                PreferenceSwitch(
                    modifier = Modifier.restorableFocusItem(
                        state = focusState,
                        key = "mark_last_played",
                    ),
                    title = stringResource(id = R.string.mark_last_played_media),
                    description = stringResource(
                        id = R.string.mark_last_played_media_desc,
                    ),
                    icon = NextIcons.Check,
                    isChecked = preferences.markLastPlayedMedia,
                    onClick = {
                        onAction(MediaLibraryPreferencesUiEvent.ToggleMarkLastPlayedMedia)
                    },
                    isFirstItem = true,
                    isLastItem = false,
                )
                if (MediaOperationsService.supportsTrash()) {
                    PreferenceSwitch(
                        modifier = Modifier.restorableFocusItem(
                            state = focusState,
                            key = "delete_permanently_by_default",
                        ),
                        title = stringResource(id = R.string.delete_permanently_by_default),
                        description = stringResource(
                            id = R.string.delete_permanently_by_default_description,
                        ),
                        icon = NextIcons.Delete,
                        isChecked = preferences.deletePermanentlyByDefault,
                        onClick = {
                            onAction(
                                MediaLibraryPreferencesUiEvent.ToggleDeletePermanentlyByDefault,
                            )
                        },
                    )
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    ManageMediaPreference(
                        modifier = Modifier.restorableFocusItem(
                            state = focusState,
                            key = "manage_media",
                        ),
                    )
                }
                PreferenceSlider(
                    modifier = Modifier.restorableFocusItem(
                        state = focusState,
                        key = "mark_new_media",
                    ),
                    title = stringResource(id = R.string.mark_new_media),
                    description = if (preferences.newVideoThresholdDays == 0) {
                        stringResource(id = R.string.off)
                    } else {
                        pluralStringResource(
                            id = R.plurals.days_count,
                            preferences.newVideoThresholdDays,
                            preferences.newVideoThresholdDays,
                        )
                    },
                    icon = NextIcons.Update,
                    value = preferences.newVideoThresholdDays.toFloat(),
                    valueRange = 0f..30f,
                    steps = 29,
                    onValueChange = {
                        onAction(
                            MediaLibraryPreferencesUiEvent.UpdateNewVideoThreshold(it.roundToInt()),
                        )
                    },
                    isLastItem = true,
                )
            }

            ListSectionTitle(text = stringResource(id = R.string.scan))
            Column(
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                ClickablePreferenceItem(
                    modifier = Modifier.restorableFocusItem(
                        state = focusState,
                        key = "manage_folders",
                    ),
                    title = stringResource(id = R.string.manage_folders),
                    description = stringResource(id = R.string.manage_folders_desc),
                    icon = NextIcons.FolderOff,
                    onClick = { onAction(MediaLibraryPreferencesUiEvent.OpenFolders) },
                    isFirstItem = true,
                    isLastItem = true,
                )
            }

            ListSectionTitle(text = stringResource(id = R.string.history))
            Column(
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                PreferenceSwitch(
                    modifier = Modifier.restorableFocusItem(
                        state = focusState,
                        key = "watch_history",
                    ),
                    title = stringResource(id = R.string.watch_history),
                    description = stringResource(id = R.string.watch_history_desc),
                    icon = NextIcons.History,
                    isChecked = !preferences.isHistoryPaused,
                    onClick = { enableHistoryConfirmation = preferences.isHistoryPaused },
                    isFirstItem = true,
                )
                PreferenceSwitch(
                    modifier = Modifier.restorableFocusItem(
                        state = focusState,
                        key = "network_watch_history",
                    ),
                    title = stringResource(id = R.string.network_watch_history),
                    description = stringResource(id = R.string.network_watch_history_desc),
                    icon = NextIcons.Network,
                    enabled = !preferences.isHistoryPaused,
                    isChecked = preferences.includeNetworkWatchHistory,
                    onClick = {
                        onAction(MediaLibraryPreferencesUiEvent.ToggleIncludeNetworkWatchHistory)
                    },
                    isLastItem = true,
                )
            }

            ListSectionTitle(text = stringResource(id = R.string.thumbnail))
            Column(
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                ClickablePreferenceItem(
                    modifier = Modifier.restorableFocusItem(
                        state = focusState,
                        key = "thumbnail",
                    ),
                    title = stringResource(id = R.string.thumbnail_generation),
                    description = when (preferences.thumbnailGenerationStrategy) {
                        ThumbnailGenerationStrategy.FIRST_FRAME -> stringResource(
                            id = R.string.first_frame,
                        )

                        ThumbnailGenerationStrategy.FRAME_AT_PERCENTAGE -> stringResource(
                            R.string.frame_at_position,
                        )

                        ThumbnailGenerationStrategy.HYBRID -> stringResource(id = R.string.hybrid)
                    },
                    icon = NextIcons.Image,
                    onClick = { onAction(MediaLibraryPreferencesUiEvent.OpenThumbnails) },
                    isFirstItem = true,
                    isLastItem = true,
                )
            }
        }
    }

    enableHistoryConfirmation?.let { enableHistory ->
        WatchHistoryConfirmationDialog(
            enableHistory = enableHistory,
            onConfirm = {
                onAction(
                    MediaLibraryPreferencesUiEvent.SetWatchHistoryEnabled(enabled = enableHistory),
                )
                enableHistoryConfirmation = null
            },
            onDismiss = { enableHistoryConfirmation = null },
        )
    }
}

@PreviewLightDark
@Composable
private fun MediaLibraryPreferencesScreenPreview() {
    NextPlayerTheme {
        MediaLibraryPreferencesScreenContent(
            state = MediaLibraryPreferencesUiState(),
            onAction = {},
        )
    }
}
